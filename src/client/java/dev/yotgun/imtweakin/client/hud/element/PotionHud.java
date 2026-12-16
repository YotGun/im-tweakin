package dev.yotgun.imtweakin.client.hud.element;

import com.google.common.collect.Ordering;
import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.hud.HudModule;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffectUtil;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;

/** #21: active effects with their level and time left. Turns red and pings when one is about to run out. */
public final class PotionHud extends HudModule {
	private static final int ROW = 20;
	private static final Set<Holder<MobEffect>> WARNED = new HashSet<>();

	private final List<Entry> entries = new ArrayList<>();

	public PotionHud() {
		super(Modules.POTION_HUD);
	}

	@Override
	protected boolean prepare(final boolean preview) {
		this.entries.clear();
		Player player = this.minecraft.player;
		if (player != null && !player.getActiveEffects().isEmpty()) {
			float tickrate = this.minecraft.level == null ? 20.0F : this.minecraft.level.tickRateManager().tickrate();
			for (MobEffectInstance instance : Ordering.natural().reverse().sortedCopy(player.getActiveEffects())) {
				if (instance.showIcon()) {
					this.entries.add(new Entry(instance.getEffect(), name(instance), MobEffectUtil.formatDuration(instance, 1.0F, tickrate), warns(instance)));
				}
			}
		}

		if (this.entries.isEmpty() && preview) {
			this.entries.add(new Entry(MobEffects.SPEED, sampleName(MobEffects.SPEED, 1), Component.literal("1:30"), false));
			this.entries.add(new Entry(MobEffects.STRENGTH, sampleName(MobEffects.STRENGTH, 1), Component.literal("0:04"), true));
		}

		if (this.entries.isEmpty()) {
			return false;
		}

		int textWidth = 0;
		for (Entry entry : this.entries) {
			textWidth = Math.max(textWidth, Math.max(this.font().width(entry.name), this.font().width(entry.duration)));
		}

		this.width = 20 + textWidth;
		this.height = this.entries.size() * ROW - 2;
		return true;
	}

	@Override
	protected void draw(final GuiGraphicsExtractor graphics) {
		boolean right = this.align() == Align.RIGHT;
		int y = 0;
		for (Entry entry : this.entries) {
			int iconX = right ? this.width - 18 : 0;
			graphics.blitSprite(GuiPipeline.TEXTURED, Hud.getMobEffectSprite(entry.effect), iconX, y, 18, 18);
			int nameX = right ? iconX - 2 - this.font().width(entry.name) : 20;
			int timeX = right ? iconX - 2 - this.font().width(entry.duration) : 20;
			graphics.text(this.font(), entry.name, nameX, y, WHITE, true);
			graphics.text(this.font(), entry.duration, timeX, y + 9, entry.warning ? RED : GRAY, true);
			y += ROW;
		}
	}

	/** Plays the warning sound once per effect as it crosses the warning time. */
	public static void tick(final Minecraft minecraft) {
		Player player = minecraft.player;
		if (player == null || !Modules.POTION_HUD.enabled() || Modules.POTION_HUD_WARNING_TIME.get() <= 0.0) {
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

	private record Entry(Holder<MobEffect> effect, Component name, Component duration, boolean warning) {
	}
}
