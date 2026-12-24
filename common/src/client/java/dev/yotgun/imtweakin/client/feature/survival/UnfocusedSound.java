package dev.yotgun.imtweakin.client.feature.survival;

import dev.yotgun.imtweakin.client.config.Modules;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundSource;

/**
 * #72 Mute when unfocused: every sound is played quieter while the game window is in the background. The factor is
 * applied where Minecraft works out a sound's volume, so it covers all categories, sounds that start later and the
 * volume sliders, and leaves nothing to restore.
 */
public final class UnfocusedSound {
	private static float factor = 1.0F;

	private UnfocusedSound() {
	}

	/** What each sound's volume is multiplied by. */
	public static float factor() {
		return factor;
	}

	public static void tick(final Minecraft minecraft) {
		float wanted = Modules.UNFOCUSED.enabled() && !minecraft.isWindowActive() ? Modules.UNFOCUSED_VOLUME.getFloat() : 1.0F;
		if (wanted != factor) {
			factor = wanted;
			// Master refreshes the sounds of every category that are already playing.
			minecraft.getSoundManager().refreshCategoryVolume(SoundSource.MASTER);
		}
	}
}
