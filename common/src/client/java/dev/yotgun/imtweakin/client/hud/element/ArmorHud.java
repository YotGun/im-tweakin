package dev.yotgun.imtweakin.client.hud.element;

import dev.yotgun.imtweakin.client.config.Choices.DurabilityDisplay;
import dev.yotgun.imtweakin.client.config.Choices.HudLayout;
import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.hud.HudModule;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** #19: worn armour with its durability. */
public final class ArmorHud extends HudModule {
	private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
	private static final int ROW = 17;

	private final ItemStack[] stacks = new ItemStack[SLOTS.length];
	private final String[] texts = new String[SLOTS.length];
	private final int[] cellWidths = new int[SLOTS.length];
	private int count;
	private boolean hasText;

	public ArmorHud() {
		super(Modules.ARMOR_HUD);
	}

	@Override
	protected boolean usesItems() {
		return true;
	}

	@Override
	protected boolean endsWithText() {
		return this.hasText && Modules.ARMOR_HUD_LAYOUT.is(HudLayout.VERTICAL);
	}

	@Override
	protected boolean prepare(final boolean preview) {
		this.count = 0;
		Player player = this.minecraft.player;
		if (player != null) {
			for (EquipmentSlot slot : SLOTS) {
				ItemStack stack = player.getItemBySlot(slot);
				if (!stack.isEmpty()) {
					this.stacks[this.count++] = stack;
				}
			}
		}

		if (this.count == 0 && preview) {
			this.stacks[0] = sample(new ItemStack(Items.DIAMOND_HELMET), 0.1F);
			this.stacks[1] = sample(new ItemStack(Items.DIAMOND_CHESTPLATE), 0.45F);
			this.stacks[2] = sample(new ItemStack(Items.DIAMOND_LEGGINGS), 0.7F);
			this.stacks[3] = sample(new ItemStack(Items.DIAMOND_BOOTS), 0.92F);
			this.count = 4;
		}

		if (this.count == 0) {
			return false;
		}

		this.hasText = false;
		int maxText = 0;
		for (int i = 0; i < this.count; i++) {
			this.texts[i] = text(this.stacks[i]);
			int textWidth = this.font().width(this.texts[i]);
			this.hasText |= textWidth > 0;
			maxText = Math.max(maxText, textWidth);
			// Cells centre the glyphs, not the blank spacing column after them.
			this.cellWidths[i] = Math.max(16, textWidth - 1);
		}

		if (Modules.ARMOR_HUD_LAYOUT.is(HudLayout.VERTICAL)) {
			this.width = 16 + (this.hasText ? 2 + maxText : 0);
			this.height = this.count * ROW - 1;
		} else {
			int total = 0;
			for (int i = 0; i < this.count; i++) {
				total += this.cellWidths[i];
			}

			this.width = total + (this.count - 1) * 2;
			this.height = this.hasText ? 17 + textHeight(1) : 16;
		}

		return true;
	}

	@Override
	protected void draw(final GuiGraphicsExtractor graphics) {
		if (Modules.ARMOR_HUD_LAYOUT.is(HudLayout.VERTICAL)) {
			boolean right = this.align() == Align.RIGHT;
			for (int i = 0; i < this.count; i++) {
				int y = i * ROW;
				// Right-aligned text comes first, so its trailing spacing column is dropped instead of the last one.
				int iconX = right ? this.width - (this.hasText ? 17 : 16) : 0;
				this.icon(graphics, this.stacks[i], iconX, y);
				int textX = right ? iconX - 2 - this.inkWidth(Component.literal(this.texts[i])) : 18;
				this.text(graphics, Component.literal(this.texts[i]), textX, y + 4, color(this.stacks[i]));
			}
		} else {
			int x = 0;
			for (int i = 0; i < this.count; i++) {
				int cell = this.cellWidths[i];
				this.icon(graphics, this.stacks[i], x + (cell - 16) / 2, 0);
				int textWidth = this.font().width(this.texts[i]);
				this.text(graphics, Component.literal(this.texts[i]), x + (cell - textWidth + 1) / 2, 17, color(this.stacks[i]));
				x += cell + 2;
			}
		}
	}

	private void icon(final GuiGraphicsExtractor graphics, final ItemStack stack, final int x, final int y) {
		graphics.item(stack, x, y);
		if (Modules.ARMOR_HUD_DISPLAY.is(DurabilityDisplay.BAR)) {
			graphics.itemDecorations(this.font(), stack, x, y);
		}
	}

	private static String text(final ItemStack stack) {
		if (!stack.isDamageableItem() || Modules.ARMOR_HUD_DISPLAY.is(DurabilityDisplay.BAR)) {
			return "";
		}

		int remaining = stack.getMaxDamage() - stack.getDamageValue();
		return Modules.ARMOR_HUD_DISPLAY.is(DurabilityDisplay.PERCENT)
			? Math.round(100.0F * remaining / stack.getMaxDamage()) + "%"
			: Integer.toString(remaining);
	}

	/** Harmonized durability colour matching the HUD palette (or Durability Colors if enabled). */
	static int color(final ItemStack stack) {
		return HudModule.durabilityColor(stack);
	}

	static ItemStack sample(final ItemStack stack, final float damage) {
		stack.setDamageValue(Math.round(stack.getMaxDamage() * damage));
		return stack;
	}
}
