package dev.yotgun.imtweakin.client.hud.element;

import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.feature.survival.MusicTracker;
import dev.yotgun.imtweakin.client.gui.ui.Theme;
import dev.yotgun.imtweakin.client.hud.HudModule;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import org.jspecify.annotations.Nullable;

/**
 * Music &amp; Jukebox Now-Playing HUD card. Smoothly fades in when a track or jukebox disc starts
 * and optionally fades out after the configured duration.
 */
public final class MusicHud extends HudModule {
	private static final Component SAMPLE = Component.literal("C418 - Sweden");
	private static final float FADE_IN_MS = 300.0F;
	private static final float FADE_OUT_MS = 600.0F;

	private @Nullable Component title;
	private float visibility = 1.0F;

	public MusicHud() {
		super(Modules.MUSIC_HUD);
	}

	@Override
	protected boolean prepare(final boolean preview) {
		if (preview) {
			this.title = SAMPLE;
			this.visibility = 1.0F;
		} else {
			this.title = MusicTracker.currentTitle();
			if (this.title == null) {
				return false;
			}
			if (Modules.MUSIC_HUD_FADE_AFTER.get()) {
				long age = MusicTracker.ageMs();
				long holdMs = Math.round(Modules.MUSIC_HUD_DISPLAY_TIME.get() * 1000.0);
				if (age >= holdMs + (long) FADE_OUT_MS) {
					return false;
				}
				if (!Theme.animations()) {
					this.visibility = age < holdMs ? 1.0F : 0.0F;
					if (this.visibility <= 0.0F) {
						return false;
					}
				} else if (age < FADE_IN_MS) {
					this.visibility = Math.clamp(age / FADE_IN_MS, 0.05F, 1.0F);
				} else if (age > holdMs) {
					this.visibility = Math.clamp(1.0F - (age - holdMs) / FADE_OUT_MS, 0.0F, 1.0F);
					if (this.visibility <= 0.01F) {
						return false;
					}
				} else {
					this.visibility = 1.0F;
				}
			} else {
				this.visibility = 1.0F;
			}
		}

		Component note = Component.literal("\u266B ");
		this.width = font().width(note) + font().width(this.title);
		this.height = textHeight(1);
		return true;
	}

	@Override
	protected void draw(final GuiGraphicsExtractor graphics) {
		if (this.title == null) {
			return;
		}
		int alpha = Math.clamp(Math.round(this.visibility * 255.0F), 0, 255);
		int accent = ARGB.color(alpha, Theme.accent() & 0xFFFFFF);
		int textCol = ARGB.color(alpha, VALUE & 0xFFFFFF);
		Component line = Component.literal("\u266B ").withColor(accent)
			.append(this.title.copy().withColor(textCol));
		line(graphics, line, 0, textCol);
	}
}
