package dev.yotgun.imtweakin.client.hud.element;

import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.gui.ui.Draw;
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
 * #57 Item pickup notifications: "+5 Cobblestone" with the item's icon for every item picked up. Picking up
 * more of the same item adds to its line. Lines fade out after the chosen duration. Picking up is reported by
 * the server for every player, so this works in multiplayer too.
 */
public final class PickupHud extends HudModule {
	/** A line's height plus the gap below it. */
	private static final int ROW = 20;
	private static final int GAP = 2;
	private static final int PAD = 3;
	private static final long FADE_MS = 500L;
	private static final List<Entry> ENTRIES = new ArrayList<>();
	private final List<Entry> shown = new ArrayList<>();
	private int lines;

	public PickupHud() {
		super(Modules.PICKUP_NOTIFICATIONS);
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
				ENTRIES.add(0, new Entry(entry.stack, entry.count + amount, now));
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
		// Each line gets its own chip, so lines can come and go without a box around empty space.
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
			this.shown.add(new Entry(new ItemStack(Items.COBBLESTONE), 12, now));
			this.shown.add(new Entry(new ItemStack(Items.IRON_INGOT), 3, now));
		}

		if (this.shown.isEmpty()) {
			return false;
		}

		int width = 0;
		for (Entry entry : this.shown) {
			width = Math.max(width, this.rowWidth(entry));
		}

		this.width = width;
		// Room for the most lines there can be, so the list doesn't jump around as lines come and go.
		this.lines = Math.max(max, this.shown.size());
		this.height = this.lines * ROW - GAP;
		return true;
	}

	@Override
	protected boolean usesItems() {
		return true;
	}

	/** The width of one line: icon and text, plus the chip's padding when backgrounds are on. */
	private int rowWidth(final Entry entry) {
		return (chips() ? PAD * 2 : 0) + 18 + this.font().width(text(entry));
	}

	private static boolean chips() {
		return Theme.hudBackgrounds();
	}

	@Override
	protected void draw(final GuiGraphicsExtractor graphics) {
		long now = Util.getMillis();
		long duration = Math.round(Modules.PICKUP_NOTIFICATIONS_DURATION.get() * 1000.0);
		boolean right = this.align() == Align.RIGHT;
		int pad = chips() ? PAD : 0;
		// In the lower half of the screen the lines sit at the bottom of the box, nearer the hotbar.
		int top = this.position().y() >= 0.5 ? (this.lines - this.shown.size()) * ROW : 0;
		for (int i = 0; i < this.shown.size(); i++) {
			Entry entry = this.shown.get(i);
			Component text = text(entry);
			int rowWidth = this.rowWidth(entry);
			int rowX = this.alignX(rowWidth);
			int y = top + i * ROW;
			long left = duration - (now - entry.time);
			float alpha = Math.clamp(left / (float) FADE_MS, 0.0F, 1.0F);
			if (chips()) {
				Draw.round(graphics, rowX, y, rowWidth, ROW - GAP, Theme.fade(Theme.hudBackground(), alpha), 2);
			}

			int iconX = right ? rowX + rowWidth - pad - 16 : rowX + pad;
			int textX = right ? iconX - 2 - this.font().width(text) : iconX + 18;
			int iconY = y + (ROW - GAP - 16) / 2;
			if (alpha > 0.15F) {
				graphics.item(entry.stack, iconX, iconY);
			}

			this.text(graphics, text, textX, iconY + 4, ARGB.color(Math.max(Math.round(alpha * 255.0F), 8), LABEL));
		}
	}

	private static Component text(final Entry entry) {
		return Component.translatable("imtweakin.hud.pickup", value(entry.count), entry.stack.getHoverName());
	}

	private record Entry(ItemStack stack, int count, long time) {
	}
}
