package dev.yotgun.imtweakin.client.feature.survival;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

/**
 * Toggle Sprint: with the vanilla "Sprint: Toggle" option, pressing sprint again turns the toggle off but vanilla
 * keeps you running until you stop moving. This stops the sprint as soon as the toggle goes off.
 */
public final class SprintToggle {
	private static boolean wasOn;

	private SprintToggle() {
	}

	public static void tick(final Minecraft minecraft) {
		LocalPlayer player = minecraft.player;
		boolean toggle = minecraft.options.toggleSprint().get();
		boolean on = toggle && minecraft.options.keySprint.isDown();
		if (player != null && toggle && wasOn && !on && player.isSprinting() && !player.isSwimming()) {
			player.setSprinting(false);
		}

		wasOn = on;
	}
}
