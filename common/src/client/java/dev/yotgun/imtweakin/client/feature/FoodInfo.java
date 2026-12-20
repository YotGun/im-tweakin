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
 */
public final class FoodInfo {
	private static final Identifier FULL = Identifier.withDefaultNamespace("hud/food_full");
	private static final Identifier HALF = Identifier.withDefaultNamespace("hud/food_half");
	private static final Identifier FULL_HUNGER = Identifier.withDefaultNamespace("hud/food_full_hunger");
	private static final Identifier HALF_HUNGER = Identifier.withDefaultNamespace("hud/food_half_hunger");
	private static final Identifier SATURATION_FULL = Identifier.fromNamespaceAndPath("imtweakin", "hud/saturation_full");
	private static final Identifier SATURATION_HALF = Identifier.fromNamespaceAndPath("imtweakin", "hud/saturation_half");
	private static final int SATURATION_TINT = 0xFFE83C;
	private static final int SATURATION_ALPHA = 0xC8;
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
		FoodData data = player.getFoodData();
		int level = data.getFoodLevel();
		float saturation = data.getSaturationLevel();
		@Nullable FoodProperties held = Modules.FOOD_INFO_PREVIEW.get() ? edibleHeldFood(player) : null;
		int newLevel = level;
		float newSaturation = saturation;
		if (held != null) {
			newLevel = Math.clamp(level + held.nutrition(), 0, 20);
			newSaturation = Math.clamp(saturation + held.saturation(), 0.0F, newLevel);
		}

		// Fades in and out once a second, like AppleSkin and the vanilla low-health blink (steady when animations are off).
		float pulse = dev.yotgun.imtweakin.client.gui.ui.Theme.animations()
			? 0.25F + 0.55F * (Mth.sin(Util.getMillis() / 1000.0F * Mth.PI * 2.0F) * 0.5F + 0.5F)
			: 0.65F;
		int pulseAlpha = Math.round(pulse * 255.0F) << 24;

		if (held != null && newLevel > level) {
			drawUnits(graphics, level, newLevel, pulseAlpha | 0xFFFFFF, hunger ? FULL_HUNGER : FULL, hunger ? HALF_HUNGER : HALF, false);
		}

		if (Modules.FOOD_INFO_SATURATION.get()) {
			int curSatUnits = Mth.floor(saturation + 0.001F);
			int newSatUnits = Mth.ceil(newSaturation - 0.001F);
			if (curSatUnits == 0 && saturation > 0.05F) {
				curSatUnits = 1;
			}
			drawUnits(graphics, 0, curSatUnits, SATURATION_ALPHA << 24 | SATURATION_TINT, SATURATION_FULL, SATURATION_HALF, false);
			if (held != null && newSaturation > saturation + 0.01F) {
				int previewTo = Math.min(20, Math.max(newSatUnits, curSatUnits + 1));
				drawUnits(graphics, curSatUnits, previewTo, pulseAlpha | SATURATION_TINT, SATURATION_FULL, SATURATION_HALF, true);
			}
		}
	}

	/**
	 * Draws food units {@code from} (inclusive) to {@code to} (exclusive), two units per icon, right to left.
	 * When {@code clipSecondHalf} is true and starting on an odd unit, clips to the left half of that icon so
	 * semi-transparent overlays don't double-blend over the already-drawn right half.
	 */
	private static void drawUnits(final GuiGraphicsExtractor graphics, final int from, final int to, final int color,
		final Identifier fullSprite, final Identifier halfSprite, final boolean clipSecondHalf) {
		for (int i = from / 2; i < 10 && i * 2 < to; i++) {
			int x = xRight - i * 8 - 9;
			int y = ICON_Y[i];
			boolean full = i * 2 + 1 < to && i * 2 >= from;
			boolean secondHalfOnly = i * 2 < from;
			if (full) {
				graphics.blitSprite(GuiPipeline.TEXTURED, fullSprite, x, y, 9, 9, color);
			} else if (secondHalfOnly) {
				if (clipSecondHalf) {
					graphics.enableScissor(x, y, x + 5, y + 9);
					graphics.blitSprite(GuiPipeline.TEXTURED, fullSprite, x, y, 9, 9, color);
					graphics.disableScissor();
				} else {
					graphics.blitSprite(GuiPipeline.TEXTURED, fullSprite, x, y, 9, 9, color);
				}
			} else {
				graphics.blitSprite(GuiPipeline.TEXTURED, halfSprite, x, y, 9, 9, color);
			}
		}
	}

	/** Checks both hands and falls back to offhand food if the mainhand food cannot currently be eaten. */
	private static @Nullable FoodProperties edibleHeldFood(final Player player) {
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
