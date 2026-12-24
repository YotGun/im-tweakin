package dev.yotgun.imtweakin.client.feature.survival;

import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.gui.ui.Draw;
import dev.yotgun.imtweakin.client.gui.ui.Theme;
import dev.yotgun.imtweakin.client.mixin.AbstractContainerScreenAccessor;
import dev.yotgun.imtweakin.client.mixin.AbstractMountInventoryScreenAccessor;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractMountInventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.equine.AbstractChestedHorse;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.animal.equine.Llama;
import org.jspecify.annotations.Nullable;

/**
 * Horse &amp; Mount Stats: exact vanilla calculations for health (hearts), movement speed (blocks/s),
 * jump height (blocks via vanilla tick physics), and chest slots. Draws a clean dark card beside the
 * mount inventory screen and provides shared stat math for {@link dev.yotgun.imtweakin.client.hud.element.HorseStatsHud}.
 */
public final class HorseStats {
	/** Vanilla horse movement attribute to blocks/second conversion constant. */
	private static final double SPEED_TO_BPS = 42.157787584;
	private static final double MIN_HEARTS = 7.5;
	private static final double MAX_HEARTS = 15.0;
	private static final double MIN_SPEED = 4.74;
	private static final double MAX_SPEED = 14.23;
	private static final double MIN_JUMP = 1.09;
	private static final double MAX_JUMP = 5.29;

	private HorseStats() {
	}

	public record Stats(
		Component name,
		double hearts,
		double speedBps,
		double jumpBlocks,
		int chestSlots,
		boolean hasJump,
		boolean tamed
	) {
		public float healthRatio() {
			return (float) Math.clamp((this.hearts - MIN_HEARTS) / (MAX_HEARTS - MIN_HEARTS), 0.0, 1.0);
		}

		public float speedRatio() {
			return (float) Math.clamp((this.speedBps - MIN_SPEED) / (MAX_SPEED - MIN_SPEED), 0.0, 1.0);
		}

		public float jumpRatio() {
			return (float) Math.clamp((this.jumpBlocks - MIN_JUMP) / (MAX_JUMP - MIN_JUMP), 0.0, 1.0);
		}
	}

	/** Standard vanilla horse jump height in blocks from {@code Attributes.JUMP_STRENGTH} (1.09–5.29 m). */
	public static double jumpHeight(final double jumpStrength) {
		if (jumpStrength <= 0.0) {
			return 0.0;
		}
		double x = jumpStrength;
		double h = -0.1817584952 * x * x * x
			+ 3.689713992 * x * x
			+ 2.128599134 * x
			- 0.343930367;
		return Math.max(0.0, h);
	}

	public static double speedBps(final double movementSpeedAttr) {
		return Math.max(0.0, movementSpeedAttr * SPEED_TO_BPS);
	}

	public static @Nullable Stats measure(final @Nullable LivingEntity entity) {
		if (!(entity instanceof AbstractHorse horse)) {
			return null;
		}
		double hearts = horse.getMaxHealth() / 2.0;
		double speed = speedBps(horse.getAttributeValue(Attributes.MOVEMENT_SPEED));
		double jumpStrength = horse.getAttributes().hasAttribute(Attributes.JUMP_STRENGTH)
			? horse.getAttributeValue(Attributes.JUMP_STRENGTH)
			: 0.0;
		boolean hasJump = !(horse instanceof Llama) && jumpStrength > 0.0;
		double jump = hasJump ? jumpHeight(jumpStrength) : 0.0;
		int slots = 0;
		if (horse instanceof Llama llama) {
			slots = llama.getStrength() * 3;
		} else if (horse instanceof AbstractChestedHorse chested) {
			slots = chested.getInventoryColumns() * 3;
		}
		return new Stats(horse.getDisplayName(), hearts, speed, jump, slots, hasJump, horse.isTamed());
	}

	/** Semantic color grade from poor (red) to top 90%+ roll (diamond cyan). */
	public static int gradeColor(final float ratio) {
		if (ratio >= 0.90F) {
			return 0xFF4CE8FF;
		}
		if (ratio >= 0.65F) {
			return Theme.GOOD;
		}
		if (ratio >= 0.35F) {
			return Theme.WARNING;
		}
		return Theme.DANGER;
	}

	/** Renders the mount stats card neatly to the left of the mount inventory screen (or above if narrow). */
	public static void drawInInventory(final AbstractMountInventoryScreen<?> screen, final GuiGraphicsExtractor graphics) {
		if (!Modules.HORSE_STATS.enabled() || !Modules.HORSE_STATS_INVENTORY.get()) {
			return;
		}
		LivingEntity mount = ((AbstractMountInventoryScreenAccessor) screen).imtweakin$mount();
		Stats stats = measure(mount);
		if (stats == null) {
			return;
		}

		AbstractContainerScreenAccessor pos = (AbstractContainerScreenAccessor) screen;
		Font font = Minecraft.getInstance().font;
		int cardW = 114;
		int rows = 2 + (stats.hasJump() ? 1 : 0) + (stats.chestSlots() > 0 ? 1 : 0);
		int cardH = 22 + rows * 17 + 4;

		int x = pos.imtweakin$leftPos() - cardW - 6;
		int y = pos.imtweakin$topPos();
		if (x < 4) {
			// Narrow viewport: dock above the container header instead of clipping off-screen.
			x = Math.max(4, pos.imtweakin$leftPos());
			y = Math.max(4, pos.imtweakin$topPos() - cardH - 4);
		}
		if (y + cardH > graphics.guiHeight() - 4) {
			y = Math.max(4, graphics.guiHeight() - cardH - 4);
		}

		Draw.round(graphics, x, y, cardW, cardH, 0xE614161A, 5);
		Draw.outline(graphics, x, y, cardW, cardH, Theme.HAIRLINE, 5);

		Component title = Component.translatable("imtweakin.horse_stats.title");
		Draw.clipped(graphics, font, title, x + 7, y + 6, cardW - 14, Theme.TEXT);
		graphics.fill(x + 6, y + 17, x + cardW - 6, y + 18, Theme.HAIRLINE);

		int cy = y + 22;
		drawStatRow(graphics, font, x + 7, cy, cardW - 14,
			Component.translatable("imtweakin.horse_stats.health"),
			String.format(Locale.ROOT, "%.1f \u2665", stats.hearts()),
			stats.healthRatio());
		cy += 17;

		drawStatRow(graphics, font, x + 7, cy, cardW - 14,
			Component.translatable("imtweakin.horse_stats.speed"),
			String.format(Locale.ROOT, "%.2f b/s", stats.speedBps()),
			stats.speedRatio());
		cy += 17;

		if (stats.hasJump()) {
			drawStatRow(graphics, font, x + 7, cy, cardW - 14,
				Component.translatable("imtweakin.horse_stats.jump"),
				String.format(Locale.ROOT, "%.2f m", stats.jumpBlocks()),
				stats.jumpRatio());
			cy += 17;
		}

		if (stats.chestSlots() > 0) {
			drawStatRow(graphics, font, x + 7, cy, cardW - 14,
				Component.translatable("imtweakin.horse_stats.slots"),
				String.valueOf(stats.chestSlots()),
				Math.clamp(stats.chestSlots() / 15.0F, 0.0F, 1.0F));
		}
	}

	private static void drawStatRow(
		final GuiGraphicsExtractor graphics, final Font font,
		final int x, final int y, final int w,
		final Component label, final String value, final float ratio
	) {
		drawStatRow(graphics, font, x, y, w, label, value, ratio, Theme.TEXT_MUTED, false);
	}

	public static void drawStatRow(
		final GuiGraphicsExtractor graphics, final Font font,
		final int x, final int y, final int w,
		final Component label, final String value, final float ratio, final int labelColor, final boolean shadow
	) {
		int color = gradeColor(ratio);
		int vw = font.width(value);
		graphics.text(font, Draw.ellipsize(font, label, Math.max(12, w - vw - 4)), x, y, labelColor, shadow);
		graphics.text(font, value, x + w - vw, y, color, shadow);
		int barY = y + 10;
		Draw.round(graphics, x, barY, w, 3, 0xFF262A32, 1);
		int fill = Math.max(2, Math.round(w * Math.clamp(ratio, 0.0F, 1.0F)));
		Draw.round(graphics, x, barY, fill, 3, color, 1);
	}
}
