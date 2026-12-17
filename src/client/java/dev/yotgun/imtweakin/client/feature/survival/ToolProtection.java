package dev.yotgun.imtweakin.client.feature.survival;

import dev.yotgun.imtweakin.client.config.Modules;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;

/**
 * #67 Tool break protection: mining and attacking are blocked while the held item has this much durability
 * left or less, so it can't break by accident. The message above the hotbar says why.
 */
public final class ToolProtection {
	private static final long MESSAGE_COOLDOWN_MS = 1500L;
	private static long lastMessage;

	private ToolProtection() {
	}

	/** Whether to stop the player from mining or attacking with what they hold. */
	public static boolean blocks(final Minecraft minecraft, final Player player) {
		if (!Modules.TOOL_PROTECTION.enabled() || player.hasInfiniteMaterials()) {
			return false;
		}

		ItemStack stack = player.getMainHandItem();
		if (!stack.isDamageableItem()) {
			return false;
		}

		int left = stack.getMaxDamage() - stack.getDamageValue();
		// Gold and wooden tools have less durability than the threshold can be set to; only ever protect a
		// tool's last quarter, so a new one stays usable.
		int threshold = Math.min(Modules.TOOL_PROTECTION_THRESHOLD.getInt(), Math.max(1, stack.getMaxDamage() / 4));
		if (left > threshold) {
			return false;
		}

		long now = Util.getMillis();
		if (now - lastMessage > MESSAGE_COOLDOWN_MS) {
			lastMessage = now;
			minecraft.gui.hud.setOverlayMessage(
				Component.translatable("imtweakin.tool_protection.blocked", stack.getHoverName(), left).withStyle(ChatFormatting.RED), false
			);
		}

		return true;
	}
}
