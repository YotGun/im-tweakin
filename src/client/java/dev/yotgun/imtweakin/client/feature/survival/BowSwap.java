package dev.yotgun.imtweakin.client.feature.survival;

import dev.yotgun.imtweakin.client.config.Modules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;

/**
 * #68 Bow/crossbow swap fix. Switching hotbar slots from one bow (or crossbow, trident...) to another while
 * drawing makes the server stop drawing, but the client keeps drawing because it is the same kind of item.
 * Releasing then shoots nothing and the bow looks stuck. Now the client stops too, and if the use button is
 * still held, vanilla starts drawing the new bow right away, in sync with the server.
 */
public final class BowSwap {
	private static int lastSlot = -1;

	private BowSwap() {
	}

	public static void tick(final Minecraft minecraft) {
		LocalPlayer player = minecraft.player;
		if (player == null) {
			lastSlot = -1;
			return;
		}

		int slot = player.getInventory().getSelectedSlot();
		if (slot != lastSlot && lastSlot != -1 && Modules.BOW_SWAP.enabled()
			&& player.isUsingItem() && player.getUsedItemHand() == InteractionHand.MAIN_HAND) {
			player.stopUsingItem();
		}

		lastSlot = slot;
	}
}
