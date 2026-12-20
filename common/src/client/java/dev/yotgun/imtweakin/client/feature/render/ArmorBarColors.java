package dev.yotgun.imtweakin.client.feature.render;

import dev.yotgun.imtweakin.client.config.Modules;
import java.util.Arrays;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.equipment.Equippable;

/**
 * Armor Bar Colors: the vanilla armor bar, with each armor point tinted by the material of the piece giving it
 * (diamond points are cyan, gold ones yellow, ...). Points are handed out helmet first, so a row reads left to right
 * from head to feet. Armor from anything other than worn pieces (effects, attributes) keeps vanilla's colour.
 */
public final class ArmorBarColors {
	private static final Identifier EMPTY = Identifier.withDefaultNamespace("hud/armor_empty");
	private static final Identifier HALF = Identifier.withDefaultNamespace("hud/armor_half");
	private static final Identifier FULL = Identifier.withDefaultNamespace("hud/armor_full");
	private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
	/** Vanilla's colour: the sprite as it is. */
	private static final int PLAIN = 0xFFFFFFFF;
	private static final int LEATHER = 0xFFC48A5C;

	private ArmorBarColors() {
	}

	/** Draws the armor bar like {@code Hud.extractArmor}; returns {@code false} to leave it to vanilla. */
	public static boolean draw(
		final GuiGraphicsExtractor graphics, final Player player, final int yLineBase, final int numHealthRows, final int healthRowHeight, final int xLeft
	) {
		if (!Modules.ARMOR_BAR_COLORS.enabled()) {
			return false;
		}

		int armor = player.getArmorValue();
		if (armor <= 0) {
			return true;
		}

		int[] points = pointColors(player, Math.min(armor, 20));
		int y = yLineBase - (numHealthRows - 1) * healthRowHeight - 10;
		for (int i = 0; i < 10; i++) {
			int x = xLeft + i * 8;
			if (i * 2 + 1 < armor) {
				int left = points[i * 2];
				int right = points[i * 2 + 1];
				if (left == right) {
					graphics.blitSprite(GuiPipeline.TEXTURED, FULL, x, y, 9, 9, left);
				} else {
					graphics.blitSprite(GuiPipeline.TEXTURED, FULL, 9, 9, 0, 0, x, y, 4, 9, left);
					graphics.blitSprite(GuiPipeline.TEXTURED, FULL, 9, 9, 4, 0, x + 4, y, 5, 9, right);
				}
			} else if (i * 2 + 1 == armor) {
				// The filled left half takes the colour; the empty right half stays as it is.
				graphics.blitSprite(GuiPipeline.TEXTURED, HALF, 9, 9, 0, 0, x, y, 4, 9, points[i * 2]);
				graphics.blitSprite(GuiPipeline.TEXTURED, HALF, 9, 9, 4, 0, x + 4, y, 5, 9, PLAIN);
			} else {
				graphics.blitSprite(GuiPipeline.TEXTURED, EMPTY, x, y, 9, 9);
			}
		}

		return true;
	}

	/** The colour of each of the first {@code count} armor points (two per icon). */
	private static int[] pointColors(final Player player, final int count) {
		int[] colors = new int[20];
		Arrays.fill(colors, PLAIN);
		int next = 0;
		for (EquipmentSlot slot : SLOTS) {
			ItemStack stack = player.getItemBySlot(slot);
			if (stack.isEmpty()) {
				continue;
			}

			int points = (int) Math.round(armorPoints(stack, slot));
			int color = color(stack);
			for (int i = 0; i < points && next < count; i++) {
				colors[next++] = color;
			}
		}

		return colors;
	}

	/** The flat armor a piece gives in its slot. */
	private static double armorPoints(final ItemStack stack, final EquipmentSlot slot) {
		double[] total = {0.0};
		stack.forEachModifier(slot, (attribute, modifier) -> {
			if (attribute.value() == Attributes.ARMOR.value() && modifier.operation() == AttributeModifier.Operation.ADD_VALUE) {
				total[0] += modifier.amount();
			}
		});
		return Math.max(0.0, total[0]);
	}

	/** The tint for a piece, from its equipment model (what decides how it looks when worn). */
	private static int color(final ItemStack stack) {
		Equippable equippable = stack.get(DataComponents.EQUIPPABLE);
		if (equippable == null || equippable.assetId().isEmpty()) {
			return PLAIN;
		}

		Identifier asset = equippable.assetId().get().identifier();
		if (!asset.getNamespace().equals(Identifier.DEFAULT_NAMESPACE)) {
			return PLAIN;
		}

		return switch (asset.getPath()) {
			case "leather" -> Modules.ARMOR_BAR_COLORS_LEATHER_DYE.get() ? 0xFF000000 | DyedItemColor.getOrDefault(stack, LEATHER) : LEATHER;
			case "copper" -> 0xFFF0915F;
			case "chainmail" -> 0xFF8E8E96;
			case "gold" -> 0xFFFFE25C;
			case "diamond" -> 0xFF62FFF0;
			case "netherite" -> 0xFF7A6870;
			case "turtle_scute" -> 0xFF72D64A;
			default -> PLAIN; // iron already looks like the vanilla bar
		};
	}
}
