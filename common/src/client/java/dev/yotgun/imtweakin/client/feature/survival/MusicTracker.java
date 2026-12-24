package dev.yotgun.imtweakin.client.feature.survival;

import dev.yotgun.imtweakin.client.config.ConfigManager;
import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.mixin.MusicManagerAccessor;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.MusicManager;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;

/**
 * Tracks the currently playing background music track or nearby Jukebox disc for {@link dev.yotgun.imtweakin.client.hud.element.MusicHud},
 * and provides quick-mute and skip-track actions.
 */
public final class MusicTracker {
	private static @Nullable String lastMusicKey;
	private static @Nullable Component currentTitle;
	private static boolean isRecord;
	private static long startedAtMs;

	private MusicTracker() {
	}

	public static void clear() {
		lastMusicKey = null;
		currentTitle = null;
		isRecord = false;
		startedAtMs = 0L;
	}

	public static void tick(final Minecraft minecraft) {
		if (!Modules.MUSIC_HUD.enabled()) {
			return;
		}
		String key = minecraft.getMusicManager().getCurrentMusicTranslationKey();
		if (key != null && !key.isEmpty()) {
			if (!key.equals(lastMusicKey)) {
				lastMusicKey = key;
				currentTitle = formatTrack(key);
				isRecord = false;
				startedAtMs = Util.getMillis();
			}
		} else if (!isRecord && lastMusicKey != null) {
			lastMusicKey = null;
			currentTitle = null;
		} else if (isRecord && Util.getMillis() - startedAtMs > 180_000L) {
			currentTitle = null;
			isRecord = false;
		}
	}

	/** Hooked from SoundManagerMixin when a non-blocked sound starts playing. */
	public static void onSoundPlayed(final SoundInstance instance) {
		if (!Modules.MUSIC_HUD.enabled() || !Modules.MUSIC_HUD_SHOW_DISC.get()) {
			return;
		}
		if (instance.getSource() != SoundSource.RECORDS) {
			return;
		}
		String path = instance.getIdentifier().getPath();
		if (path.startsWith("music_disc.")) {
			String disc = path.substring("music_disc.".length());
			String jukeboxKey = "jukebox_song." + instance.getIdentifier().getNamespace() + "." + disc;
			String itemKey = "item." + instance.getIdentifier().getNamespace() + ".music_disc_" + disc + ".desc";
			Language lang = Language.getInstance();
			if (lang.has(jukeboxKey)) {
				currentTitle = Component.translatable(jukeboxKey);
			} else if (lang.has(itemKey)) {
				currentTitle = Component.translatable(itemKey);
			} else {
				currentTitle = Component.literal(prettify(disc));
			}
		} else {
			int cut = Math.max(path.lastIndexOf('.'), path.lastIndexOf('/'));
			currentTitle = Component.literal(prettify(cut >= 0 ? path.substring(cut + 1) : path));
		}
		isRecord = true;
		lastMusicKey = null;
		startedAtMs = Util.getMillis();
	}

	public static @Nullable Component currentTitle() {
		return currentTitle;
	}

	public static boolean isRecord() {
		return isRecord;
	}

	public static long ageMs() {
		return startedAtMs == 0L ? Long.MAX_VALUE : Math.max(0L, Util.getMillis() - startedAtMs);
	}

	/** Toggles vanilla Music volume between muted (0%) and the previously saved level. */
	public static void toggleMute(final Minecraft minecraft) {
		OptionInstance<Double> opt = minecraft.options.getSoundSourceOptionInstance(SoundSource.MUSIC);
		double current = opt.get();
		if (current > 0.001) {
			Modules.MUSIC_HUD_UNMUTED_VOLUME.set(current);
			ConfigManager.save();
			opt.set(0.0);
			minecraft.gui.hud.setOverlayMessage(Component.translatable("imtweakin.music_hud.muted"), false);
		} else {
			double saved = Modules.MUSIC_HUD_UNMUTED_VOLUME.get();
			double restore = saved > 0.001 ? saved : 1.0;
			opt.set(restore);
			minecraft.gui.hud.setOverlayMessage(Component.translatable("imtweakin.music_hud.unmuted", Math.round(restore * 100.0)), false);
		}
		minecraft.options.save();
	}

	/** Stops the current background music track and triggers the next one right away. */
	public static void skipTrack(final Minecraft minecraft) {
		MusicManager manager = minecraft.getMusicManager();
		manager.stopPlaying();
		((MusicManagerAccessor) manager).imtweakin$setNextSongDelay(0);
		lastMusicKey = null;
		if (!isRecord) {
			currentTitle = null;
		}
		minecraft.gui.hud.setOverlayMessage(Component.translatable("imtweakin.music_hud.skipped"), false);
	}

	private static Component formatTrack(final String key) {
		if (Language.getInstance().has(key)) {
			return Component.translatable(key);
		}
		// Keys like "sound.minecraft.music/game/haggstrom": the track name is the last segment.
		int cut = Math.max(key.lastIndexOf('.'), key.lastIndexOf('/'));
		String raw = cut >= 0 ? key.substring(cut + 1) : key;
		return Component.literal(prettify(raw));
	}

	private static String prettify(final String raw) {
		String[] parts = raw.replace('/', '_').replace('.', '_').split("_");
		StringBuilder sb = new StringBuilder();
		for (String part : parts) {
			if (part.isEmpty()) {
				continue;
			}
			if (!sb.isEmpty()) {
				sb.append(' ');
			}
			sb.append(Character.toUpperCase(part.charAt(0)));
			if (part.length() > 1) {
				sb.append(part.substring(1).toLowerCase(Locale.ROOT));
			}
		}
		return sb.isEmpty() ? raw : sb.toString();
	}
}
