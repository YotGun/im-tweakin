package dev.yotgun.imtweakin.client.feature;

import dev.yotgun.imtweakin.client.config.Modules;
import java.util.Arrays;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * #37: saturation and a preview of what eating the held food gives back, drawn on top of the vanilla food bar.
 *
 * <p>Uses the vanilla food sprites from the GUI atlas (tinted gold for saturation), so resource packs that
 * change the food icons change these too. The positions come from the vanilla bar itself, including the
 * shaking it does when you are starving.
 */
public final class FoodInfo {
	private static final Identifier FULL = Identifier.withDefaultNamespace("hud/food_full");
	private static final Identifier HALF = Identifier.withDefaultNamespace("hud/food_half");
	private static final Identifier FULL_HUNGER = Identifier.withDefaultNamespace("hud/food_full_hunger");
	private static final Identifier HALF_HUNGER = Identifier.withDefaultNamespace("hud/food_half_hunger");
	private static final int SATURATION_TINT = 0xFFFFD02A;
	private static final int[] ICON_Y = new int[10];
	private static int xRight;
	private static boolean hunger;

	private FoodInfo() {
	}

	public static void begin(final int right, final int yLineBase) {
		xRight = right;
		Arrays.fill(ICON_Y, yLineBase);
	}

	/** Called for each empty food icon vanilla draws, which is drawn under every icon. */
	public static void icon(final int x, final int y) {
		int i = (xRight - x - 9) / 8;
		if (i >= 0 && i < ICON_Y.length) {
			ICON_Y[i] = y;
		}
	}

	public static void end(final GuiGraphicsExtractor graphics, final Player player) {
		if (!Modules.FOOD_INFO.enabled()) {
			return;
		}

		hunger = player.hasEffect(MobEffects.HUNGER);
		FoodData food = player.getFoodData();
		int level = food.getFoodLevel();
		float saturation = food.getSaturationLevel();
		@Nullable FoodProperties held = Modules.FOOD_INFO_PREVIEW.get() ? heldFood(player) : null;
		int newLevel = level;
		float newSaturation = saturation;
		if (held != null) {
			newLevel = Math.clamp(level + held.nutrition(), 0, 20);
			newSaturation = Math.clamp(saturation + held.saturation(), 0.0F, newLevel);
		}

		// Fades in and out once a second, like AppleSkin and the vanilla low-health blink.
		float pulse = 0.25F + 0.55F * (Mth.sin(Util.getMillis() / 1000.0F * Mth.PI * 2.0F) * 0.5F + 0.5F);
		int pulseAlpha = Math.round(pulse * 255.0F) << 24;

		if (held != null && newLevel > level) {
			drawUnits(graphics, level, newLevel, pulseAlpha | 0xFFFFFF, hunger);
		}

		if (Modules.FOOD_INFO_SATURATION.get()) {
			drawUnits(graphics, 0, Mth.ceil(saturation), SATURATION_TINT, false);
			if (held != null && newSaturation > saturation) {
				drawUnits(graphics, Mth.ceil(saturation), Mth.ceil(newSaturation), pulseAlpha | (SATURATION_TINT & 0xFFFFFF), false);
			}
		}
	}

	/** Draws food units {@code from} (inclusive) to {@code to} (exclusive), two units per icon, right to left. */
	private static void drawUnits(final GuiGraphicsExtractor graphics, final int from, final int to, final int color, final boolean hungry) {
		Identifier fullSprite = hungry ? FULL_HUNGER : FULL;
		Identifier halfSprite = hungry ? HALF_HUNGER : HALF;
		for (int i = from / 2; i < 10 && i * 2 < to; i++) {
			int x = xRight - i * 8 - 9;
			int y = ICON_Y[i];
			// The icon is full if both its units are in range; a half icon if only the first one is.
			boolean full = i * 2 + 1 < to && i * 2 >= from;
			boolean secondHalfOnly = i * 2 < from;
			if (full) {
				graphics.blitSprite(GuiPipeline.TEXTURED, fullSprite, x, y, 9, 9, color);
			} else if (secondHalfOnly) {
				// From the middle of an icon: vanilla already drew the half, so add the full icon over it.
				graphics.blitSprite(GuiPipeline.TEXTURED, fullSprite, x, y, 9, 9, color);
			} else {
				graphics.blitSprite(GuiPipeline.TEXTURED, halfSprite, x, y, 9, 9, color);
			}
		}
	}

	private static @Nullable FoodProperties heldFood(final Player player) {
		for (InteractionHand hand : InteractionHand.values()) {
			ItemStack stack = player.getItemInHand(hand);
			FoodProperties food = stack.get(DataComponents.FOOD);
			if (food != null && player.canEat(food.canAlwaysEat())) {
				return food;
			}
		}

		return null;
	}
}
