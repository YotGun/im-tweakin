package dev.yotgun.imtweakin.client.feature;

import dev.yotgun.imtweakin.client.config.Choices.ClickerButton;
import dev.yotgun.imtweakin.client.config.Choices.ClickerMode;
import dev.yotgun.imtweakin.client.config.Modules;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.EntityHitResult;

/**
 * Autoclicker (extra): turned on and off with a key. Clicks go through the vanilla attack and use keys, exactly
 * as if the mouse button was pressed, so everything vanilla does on a click (and nothing more) happens.
 *
 * <ul>
 * <li>When Ready: attacks the entity under the crosshair as soon as the attack is fully charged, or uses the held
 * item as soon as it is off cooldown.</li>
 * <li>Fixed CPS: clicks at a steady speed.</li>
 * </ul>
 */
public final class Autoclicker {
	private static final double TICKS_PER_SECOND = 20.0;

	private static boolean active;
	/** Clicks owed for fixed CPS, so speeds that don't divide 20 still average out. */
	private static double credit;

	private Autoclicker() {
	}

	public static boolean active() {
		return active;
	}

	public static void toggle(final Minecraft minecraft) {
		if (!active && !Modules.AUTOCLICKER.enabled()) {
			minecraft.gui.hud.setOverlayMessage(Component.translatable("imtweakin.autoclicker.disabled").withStyle(ChatFormatting.RED), false);
			return;
		}

		active = !active;
		credit = 0.0;
		minecraft.gui.hud.setOverlayMessage(Component.translatable(active ? "imtweakin.autoclicker.on" : "imtweakin.autoclicker.off"), false);
	}

	public static void tick(final Minecraft minecraft) {
		if (!active) {
			return;
		}

		LocalPlayer player = minecraft.player;
		if (player == null || !Modules.AUTOCLICKER.enabled()) {
			active = false;
			return;
		}

		if (minecraft.gui.screen() != null) {
			credit = 0.0;
			return;
		}

		boolean left = Modules.AUTOCLICKER_BUTTON.is(ClickerButton.LEFT);
		KeyMapping key = left ? minecraft.options.keyAttack : minecraft.options.keyUse;
		if (key.isUnbound()) {
			return;
		}

		if (Modules.AUTOCLICKER_MODE.is(ClickerMode.WHEN_READY)) {
			if (left ? attackReady(minecraft, player) : useReady(player)) {
				KeyMapping.click(KeyMappingHelper.getBoundKeyOf(key));
			}

			return;
		}

		credit += Modules.AUTOCLICKER_CPS.get() / TICKS_PER_SECOND;
		while (credit >= 1.0) {
			KeyMapping.click(KeyMappingHelper.getBoundKeyOf(key));
			credit -= 1.0;
		}
	}

	/** Only attacks entities, so it never starts mining the block behind them. */
	private static boolean attackReady(final Minecraft minecraft, final LocalPlayer player) {
		return minecraft.hitResult instanceof EntityHitResult && player.getAttackStrengthScale(0.5F) >= 1.0F;
	}

	private static boolean useReady(final LocalPlayer player) {
		return !player.isUsingItem() && !player.getCooldowns().isOnCooldown(player.getMainHandItem());
	}
}
