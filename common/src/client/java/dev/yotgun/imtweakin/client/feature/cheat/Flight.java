package dev.yotgun.imtweakin.client.feature.cheat;

import dev.yotgun.imtweakin.client.config.Modules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

/** Only speed is a local preference. Vanilla ability packets own mayfly and flying. */
public final class Flight {
	private static LocalPlayer applied;
	private static float baseline, written;

	private Flight() {}

	public static void serverUpdate(LocalPlayer player) {
		if (applied == player) {
			applied = null; // Vanilla just replaced the speed, even if it equals the previous override.
		}
	}

	public static void tick(Minecraft minecraft) {
		LocalPlayer player = minecraft.player;
		boolean want = player != null && Modules.FLIGHT.enabled() && player.getAbilities().mayfly
			&& !player.isCreative() && !player.isSpectator();
		if (applied != null && (applied != player || !want)) {
			reset();
		}
		if (want) {
			var abilities = player.getAbilities();
			if (applied == null || abilities.getFlyingSpeed() != written) {
				baseline = abilities.getFlyingSpeed();
			}
			applied = player;
			written = 0.05F * (float) Modules.FLIGHT_SPEED.get();
			abilities.setFlyingSpeed(written);
		}
	}

	public static void reset() {
		if (applied != null && applied.getAbilities().getFlyingSpeed() == written) {
			applied.getAbilities().setFlyingSpeed(baseline);
		}
		applied = null;
	}
}
