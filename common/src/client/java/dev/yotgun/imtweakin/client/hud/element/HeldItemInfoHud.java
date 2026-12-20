package dev.yotgun.imtweakin.client.hud.element;

import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.hud.HudModule;
import java.util.function.Predicate;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ProjectileWeaponItem;
import org.jspecify.annotations.Nullable;

/**
 * #20: the held item's durability, and how many of it you carry in total. For bows and crossbows the count
 * is the ammo they can shoot.
 */
public final class HeldItemInfoHud extends HudModule {
	private ItemStack stack = ItemStack.EMPTY;
	private @Nullable Component durability;
	private int durabilityColor;
	private @Nullable Component count;

	public HeldItemInfoHud() {
		super(Modules.HELD_ITEM_INFO);
	}

	@Override
	protected boolean usesItems() {
		return true;
	}

	@Override
	protected boolean prepare(final boolean preview) {
		Player player = this.minecraft.player;
		this.stack = player == null ? ItemStack.EMPTY : player.getMainHandItem();
		this.durability = null;
		this.count = null;
		if (!this.stack.isEmpty() && player != null) {
			if (Modules.HELD_ITEM_INFO_DURABILITY.get() && this.stack.isDamageableItem()) {
				this.durability = durabilityText(this.stack);
			}

			if (Modules.HELD_ITEM_INFO_COUNT.get()) {
				this.count = countText(player.getInventory(), this.stack);
			}
		}

		if (this.durability == null && this.count == null) {
			if (!preview) {
				return false;
			}

			this.stack = ArmorHud.sample(new ItemStack(Items.BOW), 0.3F);
			if (Modules.HELD_ITEM_INFO_DURABILITY.get() || !Modules.HELD_ITEM_INFO_COUNT.get()) {
				this.durability = durabilityText(this.stack);
			}
			if (Modules.HELD_ITEM_INFO_COUNT.get()) {
				this.count = Component.translatable("imtweakin.hud.held_item_info.ammo", value(42));
			}
		}

		this.durabilityColor = ArmorHud.color(this.stack);
		int textWidth = Math.max(this.width(this.durability), this.width(this.count));
		boolean twoLines = this.durability != null && this.count != null;
		this.width = 18 + textWidth;
		this.height = twoLines ? 18 : 16;
		return true;
	}

	@Override
	protected void draw(final GuiGraphicsExtractor graphics) {
		boolean right = this.align() == Align.RIGHT;
		// Right-aligned text comes first, so its trailing spacing column is dropped instead of the last one.
		int iconX = right ? this.width - 17 : 0;
		boolean twoLines = this.durability != null && this.count != null;
		graphics.item(this.stack, iconX, twoLines ? 1 : 0);
		int y = twoLines ? 0 : 4;
		if (this.durability != null) {
			this.text(graphics, this.durability, right, iconX, y, this.durabilityColor);
			y += 9;
		}

		if (this.count != null) {
			this.text(graphics, this.count, right, iconX, y, LABEL);
		}
	}

	private void text(final GuiGraphicsExtractor graphics, final Component text, final boolean right, final int iconX, final int y, final int color) {
		int x = right ? iconX - 2 - this.inkWidth(text) : 18;
		this.text(graphics, text, x, y, color);
	}

	private int width(final @Nullable Component text) {
		return text == null ? 0 : this.font().width(text);
	}

	private static Component durabilityText(final ItemStack stack) {
		return Component.literal((stack.getMaxDamage() - stack.getDamageValue()) + "/" + stack.getMaxDamage());
	}

	private static @Nullable Component countText(final Inventory inventory, final ItemStack held) {
		if (held.getItem() instanceof ProjectileWeaponItem weapon) {
			return Component.translatable("imtweakin.hud.held_item_info.ammo", value(count(inventory, weapon.getAllSupportedProjectiles())));
		}

		if (held.getMaxStackSize() > 1) {
			return Component.translatable("imtweakin.hud.held_item_info.total", value(count(inventory, stack -> ItemStack.isSameItem(stack, held))));
		}

		return null;
	}

	private static int count(final Inventory inventory, final Predicate<ItemStack> filter) {
		int total = 0;
		for (int i = 0; i < inventory.getContainerSize(); i++) {
			ItemStack stack = inventory.getItem(i);
			if (!stack.isEmpty() && filter.test(stack)) {
				total += stack.getCount();
			}
		}

		return total;
	}
}
