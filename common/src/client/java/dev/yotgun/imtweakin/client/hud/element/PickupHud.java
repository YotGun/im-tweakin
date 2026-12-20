package dev.yotgun.imtweakin.client.hud.element;

import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.gui.ui.Anim;
import dev.yotgun.imtweakin.client.gui.ui.Theme;
import dev.yotgun.imtweakin.client.hud.HudModule;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.util.Util;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * #57 Item pickup notifications: "+5 Cobblestone" with smooth slide-in from the screen edge, eased fade-out,
 * animated vertical collapse, and disconnect cleanup.
 */
public final class PickupHud extends HudModule {
	/** A line's height plus the gap below it. */
	private static final int ROW = 20;
	private static final int GAP = 2;
	private static final int PAD = 4;
	private static final long INTRO_MS = 180L;
	private static final long FADE_MS = 500L;
	private static final List<Entry> ENTRIES = new ArrayList<>();
	private final List<Entry> shown = new ArrayList<>();
	private int lines;

	public PickupHud() {
		super(Modules.PICKUP_NOTIFICATIONS);
	}

	/** Clears remembered pickups on disconnect so entries don't carry across worlds/servers. */
	public static void clear() {
		ENTRIES.clear();
	}

	/** Called when the server says an entity was picked up, before the entity is removed. */
	public static void pickedUp(final Minecraft minecraft, final Entity entity, final int collector, final int amount) {
		if (!Modules.PICKUP_NOTIFICATIONS.enabled() || minecraft.player == null || collector != minecraft.player.getId()
			|| !(entity instanceof ItemEntity item) || amount <= 0) {
			return;
		}

		ItemStack stack = item.getItem();
		long now = Util.getMillis();
		for (Entry entry : ENTRIES) {
			if (ItemStack.isSameItemSameComponents(entry.stack, stack)) {
				ENTRIES.remove(entry);
				entry.count += amount;
				entry.time = now;
				ENTRIES.add(0, entry);
				return;
			}
		}

		ENTRIES.add(0, new Entry(stack.copyWithCount(1), amount, now));
		while (ENTRIES.size() > 20) {
			ENTRIES.removeLast();
		}
	}

	@Override
	protected boolean wantsBackground() {
		// Each line gets its own styled chip, so lines can come and go without a box around empty space.
		return false;
	}

	@Override
	protected boolean prepare(final boolean preview) {
		long now = Util.getMillis();
		long duration = Math.round(Modules.PICKUP_NOTIFICATIONS_DURATION.get() * 1000.0);
		ENTRIES.removeIf(entry -> now - entry.time > duration);
		this.shown.clear();
		int max = (int) Math.round(Modules.PICKUP_NOTIFICATIONS_LINES.get());
		for (int i = 0; i < ENTRIES.size() && i < max; i++) {
			this.shown.add(ENTRIES.get(i));
		}

		if (this.shown.isEmpty() && preview && this.minecraft.level != null) {
			Entry a = new Entry(new ItemStack(Items.COBBLESTONE), 12, now - INTRO_MS);
			Entry b = new Entry(new ItemStack(Items.IRON_INGOT), 3, now - INTRO_MS);
			a.yAnim.set(0);
			b.yAnim.set(ROW);
			this.shown.add(a);
			this.shown.add(b);
		}

		if (this.shown.isEmpty()) {
			return false;
		}

		int width = 0;
		for (Entry entry : this.shown) {
			width = Math.max(width, this.rowWidth(entry));
		}

		this.width = width;
		this.lines = Math.max(max, this.shown.size());
		this.height = this.lines * ROW - GAP;
		return true;
	}

	@Override
	protected boolean usesItems() {
		return true;
	}

	private int stripeOffset() {
		return Theme.hudStyle() == dev.yotgun.imtweakin.client.config.Choices.HudStyle.MINIMAL ? 2 : 0;
	}

	private int rowWidth(final Entry entry) {
		return (Theme.hudBackgrounds() ? PAD * 2 + this.stripeOffset() : 0) + 18 + this.inkWidth(text(entry));
	}

	@Override
	protected void draw(final GuiGraphicsExtractor graphics) {
		long now = Util.getMillis();
		long duration = Math.round(Modules.PICKUP_NOTIFICATIONS_DURATION.get() * 1000.0);
		boolean right = this.align() == Align.RIGHT;
		int pad = Theme.hudBackgrounds() ? PAD : 0;
		int stripe = Theme.hudBackgrounds() ? this.stripeOffset() : 0;
		int top = this.position().y() >= 0.5 ? (this.lines - this.shown.size()) * ROW : 0;

		for (int i = 0; i < this.shown.size(); i++) {
			Entry entry = this.shown.get(i);
			Component text = text(entry);
			int rowWidth = this.rowWidth(entry);
			int rowX = this.alignX(rowWidth);
			float targetY = top + i * ROW;
			if (!entry.yInitialized) {
				entry.yAnim.set(targetY);
				entry.yInitialized = true;
			} else {
				entry.yAnim.target(targetY);
			}
			float animY = entry.yAnim.get();

			float introT = Theme.animations() ? Anim.easeOutCubic((now - entry.created) / (float) INTRO_MS) : 1.0F;
			long left = duration - (now - entry.time);
			float outroT = Theme.animations() ? Anim.easeOutCubic(Math.clamp(left / (float) FADE_MS, 0.0F, 1.0F)) : 1.0F;
			float alpha = Math.min(introT, outroT);
			float slideX = (1.0F - introT) * (right ? 14.0F : -14.0F);

			graphics.pose().pushMatrix();
			graphics.pose().translate(slideX, animY);

			if (Theme.hudBackgrounds()) {
				drawChip(graphics, rowX, 0, rowWidth, ROW - GAP, alpha, this.align());
			}

			int iconX = right ? rowX + rowWidth - pad - stripe - 16 : rowX + pad + stripe;
			int textX = right ? iconX - 2 - this.inkWidth(text) : iconX + 18;
			int iconY = (ROW - GAP - 16) / 2;
			if (alpha > 0.06F) {
				graphics.item(entry.stack, iconX, iconY);
			}

			int textAlpha = Math.round(alpha * 255.0F);
			if (textAlpha > 0) {
				this.text(graphics, text, textX, iconY + 4, ARGB.color(textAlpha, LABEL));
			}
			graphics.pose().popMatrix();
		}
	}

	private static Component text(final Entry entry) {
		return Component.translatable("imtweakin.hud.pickup", value(entry.count), entry.stack.getHoverName());
	}

	private static final class Entry {
		final ItemStack stack;
		final long created;
		final Anim yAnim = new Anim(16.0F);
		boolean yInitialized;
		int count;
		long time;

		Entry(final ItemStack stack, final int count, final long time) {
			this.stack = stack;
			this.count = count;
			this.time = time;
			this.created = time;
		}
	}
}
