package dev.yotgun.imtweakin.client.feature.survival;

import dev.yotgun.imtweakin.client.config.Modules;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundSource;

/**
 * #72 Mute when unfocused: the master volume is lowered while the game window is in the background. Periodically
 * re-applies while unfocused so resource-pack or audio engine reloads cannot silently restore full volume.
 */
public final class UnfocusedSound {
	private static float applied = -1.0F;
	private static int reapplyTicks;

	private UnfocusedSound() {
	}

	public static void tick(final Minecraft minecraft) {
		float master = minecraft.options.getSoundSourceVolume(SoundSource.MASTER);
		boolean lowered = Modules.UNFOCUSED.enabled() && !minecraft.isWindowActive();
		float wanted = lowered ? master * Modules.UNFOCUSED_VOLUME.getFloat() : -1.0F;
		boolean periodic = lowered && ++reapplyTicks >= 40;
		if (wanted != applied || periodic) {
			reapplyTicks = 0;
			// -1 means "not changed by us": give the master volume back to the vanilla setting.
			minecraft.getSoundManager().updateCategoryVolume(SoundSource.MASTER, lowered ? wanted : master);
			applied = wanted;
		}
	}
}
