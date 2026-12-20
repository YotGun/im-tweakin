package dev.yotgun.imtweakin.client.feature;

import dev.yotgun.imtweakin.client.config.Choices.ClickerButton;
import dev.yotgun.imtweakin.client.config.Choices.ClickerMode;
import dev.yotgun.imtweakin.client.ImTweakinClient;
import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.feature.inventory.ClickPacer;
import java.util.concurrent.ThreadLocalRandom;
import dev.yotgun.imtweakin.client.platform.ClientPlatform;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.HitResult;
import org.jspecify.annotations.Nullable;

/**
 * Autoclicker (extra): turned on and off with a key. Clicks go through the vanilla attack and use keys, exactly
 * as if the mouse button was pressed. Includes natural CPS jitter, a 4-tick vanilla right-click cooldown in
 * When Ready mode, and Server Compatibility throttling to avoid anticheat flags.
 */
public final class Autoclicker {
	private static final double TICKS_PER_SECOND = 20.0;
	/** Safe CPS ceiling when Server Compatibility mode is on. */
	private static final double SERVER_COMPAT_MAX_CPS = 12.0;

	private static boolean active;
	private static @Nullable ClientLevel lastLevel;
	private static @Nullable LocalPlayer lastPlayer;
	/** Clicks owed for fixed CPS, so speeds that don't divide 20 still average out. */
	private static double credit;
	private static int useReadyCooldown;

	private Autoclicker() {
	}

	public static boolean active() {
		return active;
	}

	/** The Autoclicker key: switches the module, and the module being on is what clicks. */
	public static void toggle(final Minecraft minecraft) {
		boolean on = !Modules.AUTOCLICKER.switchedOn();
		if (on && (minecraft.player == null || minecraft.gui.screen() != null)) {
			return; // not in-world: the key does nothing at all
		}

		Modules.AUTOCLICKER.setEnabled(on);
		ImTweakinClient.showToggle(minecraft, Modules.AUTOCLICKER);
	}

	public static void tick(final Minecraft minecraft) {
		boolean on = Modules.AUTOCLICKER.enabled();
		if (on && !active) {
			// Switched on (by the key or in the menu): click for this player in this world only.
			active = true;
			lastLevel = minecraft.level;
			lastPlayer = minecraft.player;
			credit = 0.0;
			useReadyCooldown = 0;
		} else if (!on) {
			active = false;
			lastLevel = null;
			lastPlayer = null;
			return;
		}

		LocalPlayer player = minecraft.player;
		if (player == null || minecraft.level == null || player != lastPlayer || minecraft.level != lastLevel
			|| !player.isAlive() || CameraControl.freecam()) {
			// Leaving the world, dying or entering freecam switches it off; it is a session module and never resumes.
			Modules.AUTOCLICKER.setEnabled(false);
			active = false;
			lastLevel = null;
			lastPlayer = null;
			return;
		}

		if (minecraft.gui.screen() != null) {
			credit = 0.0;
			return;
		}

		if (useReadyCooldown > 0) {
			useReadyCooldown--;
		}

		boolean left = Modules.AUTOCLICKER_BUTTON.is(ClickerButton.LEFT);
		KeyMapping key = left ? minecraft.options.keyAttack : minecraft.options.keyUse;
		if (key.isUnbound()) {
			return;
		}

		if (Modules.AUTOCLICKER_MODE.is(ClickerMode.WHEN_READY)) {
			if (left ? attackReady(minecraft, player) : useReady(player)) {
				KeyMapping.click(ClientPlatform.INSTANCE.boundKey(key));
				if (!left) {
					useReadyCooldown = ClickPacer.isServerCompat() ? 5 : 4;
				}
			}

			return;
		}

		double cps = Modules.AUTOCLICKER_CPS.get();
		if (ClickPacer.isServerCompat()) {
			cps = Math.min(cps, SERVER_COMPAT_MAX_CPS);
			// Natural ±20% randomization so click intervals aren't mechanically constant.
			cps *= ThreadLocalRandom.current().nextDouble(0.8, 1.2);
		} else {
			// Subtle ±10% jitter even in normal mode.
			cps *= ThreadLocalRandom.current().nextDouble(0.9, 1.1);
		}

		credit += cps / TICKS_PER_SECOND;
		int maxPerTick = ClickPacer.isServerCompat() ? 1 : 2;
		int fired = 0;
		while (credit >= 1.0 && fired < maxPerTick) {
			KeyMapping.click(ClientPlatform.INSTANCE.boundKey(key));
			credit -= 1.0;
			fired++;
		}
		if (credit > 1.5) {
			credit = 1.5;
		}
	}

	/**
	 * Swings as soon as the attack is fully charged, at an entity or at the air, but never at a block, so it doesn't
	 * start mining (or, in creative, break) whatever is behind the target.
	 */
	private static boolean attackReady(final Minecraft minecraft, final LocalPlayer player) {
		HitResult hit = minecraft.hitResult;
		if (hit == null || hit.getType() == HitResult.Type.BLOCK) {
			return false;
		}

		// Vanilla counts the charge one tick behind what the next attack will use, so a full bar is ready now.
		return player.getAttackStrengthScale(1.0F) >= 1.0F;
	}

	private static boolean useReady(final LocalPlayer player) {
		return useReadyCooldown <= 0 && !player.isUsingItem() && !player.getCooldowns().isOnCooldown(player.getMainHandItem());
	}
}
