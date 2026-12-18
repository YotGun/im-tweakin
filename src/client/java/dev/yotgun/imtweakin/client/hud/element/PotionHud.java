package dev.yotgun.imtweakin.client.hud.element;

import com.google.common.collect.Ordering;
import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.gui.ui.Draw;
import dev.yotgun.imtweakin.client.gui.ui.Theme;
import dev.yotgun.imtweakin.client.hud.HudModule;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffectUtil;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;

/**
 * #21: active potion effects rendered as individual compact pills with remaining-duration progress bars tinted
 * by each effect's colour, single-line infinite durations, and optional Compact Mode (icon + timer only).
 */
public final class PotionHud extends HudModule {
	private static final int ROW_GAP = 2;
	private static final int PAD_X = 4;
	private static final int PAD_Y = 3;
	private static final Set<Holder<MobEffect>> WARNED = new HashSet<>();
	/** Tracks highest seen duration per effect so the bottom progress bar drains accurately. */
	private static final Map<Holder<MobEffect>, Integer> MAX_DURATIONS = new HashMap<>();

	private final List<Entry> entries = new ArrayList<>();

	public PotionHud() {
		super(Modules.POTION_HUD);
	}

	@Override
	protected boolean wantsBackground() {
		// Each effect renders its own tight right-sized pill instead of stretching one giant box over empty space.
		return false;
	}

	@Override
	protected boolean prepare(final boolean preview) {
		this.entries.clear();
		Player player = this.minecraft.player;
		boolean compact = Modules.POTION_HUD_COMPACT.get();
		if (player != null && !player.getActiveEffects().isEmpty()) {
			float tickrate = this.minecraft.level == null ? 20.0F : this.minecraft.level.tickRateManager().tickrate();
			for (MobEffectInstance instance : Ordering.natural().reverse().sortedCopy(player.getActiveEffects())) {
				if (instance.showIcon()) {
					Holder<MobEffect> eff = instance.getEffect();
					int dur = instance.getDuration();
					boolean infinite = instance.isInfiniteDuration();
					float fraction = 1.0F;
					if (!infinite) {
						int max = MAX_DURATIONS.merge(eff, Math.max(1, dur), Math::max);
						fraction = Math.clamp(dur / (float) Math.max(1, max), 0.0F, 1.0F);
					}
					this.entries.add(new Entry(
						eff,
						name(instance),
						MobEffectUtil.formatDuration(instance, 1.0F, tickrate),
						warns(instance),
						infinite,
						fraction,
						eff.value().getColor() | 0xFF000000
					));
				}
			}
		}

		if (this.entries.isEmpty() && preview) {
			this.entries.add(new Entry(MobEffects.SPEED, sampleName(MobEffects.SPEED, 1), Component.literal("1:30"), false, false, 0.72F, MobEffects.SPEED.value().getColor() | 0xFF000000));
			this.entries.add(new Entry(MobEffects.STRENGTH, sampleName(MobEffects.STRENGTH, 1), Component.literal("0:04"), true, false, 0.14F, MobEffects.STRENGTH.value().getColor() | 0xFF000000));
		}

		if (this.entries.isEmpty()) {
			return false;
		}

		int maxW = 0;
		int rowH = rowHeight(compact);
		for (Entry entry : this.entries) {
			maxW = Math.max(maxW, this.pillWidth(entry, compact));
		}

		this.width = maxW;
		this.height = this.entries.size() * (rowH + ROW_GAP) - ROW_GAP;
		return true;
	}

	private static int rowHeight(final boolean compact) {
		boolean bg = Theme.hudBackgrounds();
		int inner = compact ? 16 : 19;
		return inner + (bg ? PAD_Y * 2 + 2 : 2);
	}

	private int pillWidth(final Entry entry, final boolean compact) {
		boolean bg = Theme.hudBackgrounds();
		int pad = bg ? PAD_X * 2 : 0;
		if (compact) {
			return pad + 16 + 3 + this.font().width(entry.duration);
		}
		if (entry.infinite) {
			int w = this.font().width(entry.name) + this.font().width(" · ∞");
			return pad + 18 + 3 + w;
		}
		int textW = Math.max(this.font().width(entry.name), this.font().width(entry.duration));
		return pad + 18 + 3 + textW;
	}

	@Override
	protected void draw(final GuiGraphicsExtractor graphics) {
		boolean right = this.align() == Align.RIGHT;
		boolean compact = Modules.POTION_HUD_COMPACT.get();
		boolean bg = Theme.hudBackgrounds();
		int padX = bg ? PAD_X : 0;
		int padY = bg ? PAD_Y : 0;
		int rowH = rowHeight(compact);
		float warnPulse = 0.65F + 0.35F * Mth.sin(Util.getMillis() / 180.0F);
		int y = 0;

		for (Entry entry : this.entries) {
			int pw = this.pillWidth(entry, compact);
			int px = this.alignX(pw);
			if (bg) {
				drawChip(graphics, px, y, pw, rowH, 1.0F, this.align());
			}

			int iconSize = compact ? 16 : 18;
			int iconX = right ? px + pw - padX - iconSize : px + padX;
			int iconY = y + padY;
			graphics.blitSprite(GuiPipeline.TEXTURED, Hud.getMobEffectSprite(entry.effect), iconX, iconY, iconSize, iconSize);

			int timeColor = entry.warning ? Theme.fade(DANGER, warnPulse) : LABEL;
			if (compact) {
				int timeW = this.font().width(entry.duration);
				int timeX = right ? iconX - 3 - timeW : iconX + iconSize + 3;
				this.text(graphics, entry.duration, timeX, iconY + 4, entry.warning ? timeColor : VALUE);
			} else if (entry.infinite) {
				Component combined = entry.name.copy().append(Component.literal(" · ∞").withColor(LABEL & 0xFFFFFF));
				int w = this.font().width(combined);
				int tx = right ? iconX - 3 - w : iconX + iconSize + 3;
				this.text(graphics, combined, tx, iconY + 5, VALUE);
			} else {
				int nameW = this.font().width(entry.name);
				int timeW = this.font().width(entry.duration);
				int nameX = right ? iconX - 3 - nameW : iconX + iconSize + 3;
				int timeX = right ? iconX - 3 - timeW : iconX + iconSize + 3;
				this.text(graphics, entry.name, nameX, iconY, VALUE);
				this.text(graphics, entry.duration, timeX, iconY + 9, timeColor);
			}

			// Thin 2px remaining-duration progress bar along the bottom of the pill.
			if (!entry.infinite) {
				int barX = px + (bg ? 3 : 0);
				int barW = Math.max(4, pw - (bg ? 6 : 0));
				int barY = y + rowH - 2;
				int barColor = entry.warning ? Theme.fade(DANGER, warnPulse) : Theme.mix(entry.color, 0xFFFFFFFF, 0.25F);
				Draw.round(graphics, barX, barY, barW, 2, 0x30FFFFFF, 1);
				int filled = Math.round(barW * entry.fraction);
				if (filled > 0) {
					Draw.round(graphics, right ? barX + barW - filled : barX, barY, Math.max(2, filled), 2, barColor, 1);
				}
			}

			y += rowH + ROW_GAP;
		}
	}

	/** Plays the warning sound once per effect as it crosses the warning time, and prunes max-duration cache. */
	public static void tick(final Minecraft minecraft) {
		Player player = minecraft.player;
		if (player == null || !Modules.POTION_HUD.enabled()) {
			WARNED.clear();
			MAX_DURATIONS.clear();
			return;
		}

		MAX_DURATIONS.keySet().removeIf(eff -> player.getEffect(eff) == null);
		if (Modules.POTION_HUD_WARNING_TIME.get() <= 0.0) {
			WARNED.clear();
			return;
		}

		WARNED.removeIf(effect -> {
			MobEffectInstance instance = player.getEffect(effect);
			return instance == null || !warns(instance);
		});
		for (MobEffectInstance instance : player.getActiveEffects()) {
			if (warns(instance) && WARNED.add(instance.getEffect()) && Modules.POTION_HUD_WARNING_SOUND.get()) {
				minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_PLING, 1.0F, 1.0F));
			}
		}
	}

	private static boolean warns(final MobEffectInstance instance) {
		return !instance.isInfiniteDuration() && instance.getDuration() <= Modules.POTION_HUD_WARNING_TIME.get() * 20.0;
	}

	private static Component name(final MobEffectInstance instance) {
		return sampleName(instance.getEffect(), instance.getAmplifier());
	}

	private static Component sampleName(final Holder<MobEffect> effect, final int amplifier) {
		MutableComponent name = effect.value().getDisplayName().copy();
		if (amplifier >= 1 && amplifier <= 9) {
			name.append(" ").append(Component.translatable("enchantment.level." + (amplifier + 1)));
		} else if (amplifier > 9) {
			name.append(" " + (amplifier + 1));
		}

		return name;
	}

	private record Entry(Holder<MobEffect> effect, Component name, Component duration, boolean warning, boolean infinite, float fraction, int color) {
	}
}
