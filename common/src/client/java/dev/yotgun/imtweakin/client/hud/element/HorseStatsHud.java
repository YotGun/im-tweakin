package dev.yotgun.imtweakin.client.hud.element;

import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.feature.survival.HorseStats;
import dev.yotgun.imtweakin.client.hud.HudModule;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.EntityHitResult;
import org.jspecify.annotations.Nullable;

/**
 * In-world Horse &amp; Mount Stats HUD card: shown when looking at a horse, donkey, mule, llama or camel.
 * Managed by {@link dev.yotgun.imtweakin.client.hud.HudManager} so it never clashes with WAILA or Target Info.
 */
public final class HorseStatsHud extends HudModule {
	private static final HorseStats.Stats SAMPLE = new HorseStats.Stats(
		Component.literal("Horse"), 13.0, 12.85, 4.42, 0, true, true
	);
	private static final int CARD_W = 108;

	private HorseStats.@Nullable Stats current;

	public HorseStatsHud() {
		super(Modules.HORSE_STATS);
	}

	@Override
	public boolean shown() {
		return Modules.HORSE_STATS.enabled() && Modules.HORSE_STATS_WORLD.get();
	}

	/** The card is one of the module's settings: hiding it keeps the stats in the mount's inventory screen. */
	@Override
	public void setShown(final boolean shown) {
		Modules.HORSE_STATS_WORLD.set(shown);
		if (shown) {
			Modules.HORSE_STATS.setEnabled(true);
		}
	}

	@Override
	protected boolean endsWithText() {
		return false;
	}

	@Override
	protected boolean prepare(final boolean preview) {
		if (preview) {
			this.current = SAMPLE;
		} else {
			this.current = pickLookedAt();
			if (this.current == null) {
				return false;
			}
		}

		int rows = 2 + (this.current.hasJump() ? 1 : 0) + (this.current.chestSlots() > 0 ? 1 : 0);
		this.width = CARD_W;
		this.height = 11 + rows * 14;
		return true;
	}

	private HorseStats.@Nullable Stats pickLookedAt() {
		if (this.minecraft.player == null || !(this.minecraft.hitResult instanceof EntityHitResult hit)) {
			return null;
		}
		if (!(hit.getEntity() instanceof LivingEntity living) || living.distanceToSqr(this.minecraft.player) > 100.0) {
			return null;
		}
		return HorseStats.measure(living);
	}

	@Override
	protected void draw(final GuiGraphicsExtractor graphics) {
		HorseStats.Stats stats = this.current;
		if (stats == null) {
			return;
		}

		line(graphics, stats.name(), 0, VALUE);
		int y = 11;
		HorseStats.drawStatRow(graphics, font(), 0, y, CARD_W,
			Component.translatable("imtweakin.horse_stats.health"),
			String.format(Locale.ROOT, "%.1f \u2665", stats.hearts()),
			stats.healthRatio(), LABEL, shadow());
		y += 14;

		HorseStats.drawStatRow(graphics, font(), 0, y, CARD_W,
			Component.translatable("imtweakin.horse_stats.speed"),
			String.format(Locale.ROOT, "%.2f b/s", stats.speedBps()),
			stats.speedRatio(), LABEL, shadow());
		y += 14;

		if (stats.hasJump()) {
			HorseStats.drawStatRow(graphics, font(), 0, y, CARD_W,
				Component.translatable("imtweakin.horse_stats.jump"),
				String.format(Locale.ROOT, "%.2f m", stats.jumpBlocks()),
				stats.jumpRatio(), LABEL, shadow());
			y += 14;
		}

		if (stats.chestSlots() > 0) {
			HorseStats.drawStatRow(graphics, font(), 0, y, CARD_W,
				Component.translatable("imtweakin.horse_stats.slots"),
				String.valueOf(stats.chestSlots()),
				Math.clamp(stats.chestSlots() / 15.0F, 0.0F, 1.0F), LABEL, shadow());
		}
	}
}
