package dev.yotgun.imtweakin.client.hud.element;

import dev.yotgun.imtweakin.client.config.Modules;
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
	private static final int ROW = 18;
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
			width = Math.max(width, 18 + this.font().width(text(entry)));
		}

		this.width = width;
		// Room for the most lines there can be, so the list doesn't jump around as lines come and go.
		this.lines = Math.max(max, this.shown.size());
		this.height = this.lines * ROW - 2;
		return true;
	}

	@Override
	protected boolean usesItems() {
		return true;
	}

	@Override
	protected void draw(final GuiGraphicsExtractor graphics) {
		long now = Util.getMillis();
		long duration = Math.round(Modules.PICKUP_NOTIFICATIONS_DURATION.get() * 1000.0);
		boolean right = this.align() == Align.RIGHT;
		// In the lower half of the screen the lines sit at the bottom of the box, nearer the hotbar.
		int top = this.position().y() >= 0.5 ? (this.lines - this.shown.size()) * ROW : 0;
		for (int i = 0; i < this.shown.size(); i++) {
			Entry entry = this.shown.get(i);
			Component text = text(entry);
			int textWidth = this.font().width(text);
			int y = top + i * ROW;
			int iconX = right ? this.width - 16 : 0;
			int textX = right ? this.width - 18 - textWidth : 18;
			long left = duration - (now - entry.time);
			float alpha = Math.clamp(left / (float) FADE_MS, 0.0F, 1.0F);
			graphics.item(entry.stack, iconX, y);
			graphics.text(this.font(), text, textX, y + 4, ARGB.color(Math.max(Math.round(alpha * 255.0F), 8), WHITE), true);
		}
	}

	private static Component text(final Entry entry) {
		return Component.translatable("imtweakin.hud.pickup", entry.count, entry.stack.getHoverName());
	}

	private record Entry(ItemStack stack, int count, long time) {
	}
}
