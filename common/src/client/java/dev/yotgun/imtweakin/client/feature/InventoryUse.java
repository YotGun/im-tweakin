package dev.yotgun.imtweakin.client.feature;

import dev.yotgun.imtweakin.client.feature.inventory.ClickPacer;
import dev.yotgun.imtweakin.client.feature.inventory.SlotLocks;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;

/**
 * Uses an item from anywhere in the inventory the same way a player would: from a hand if it is already held,
 * otherwise by switching hotbar slot, otherwise by swapping it into the hotbar for a moment. Everything goes
 * through the normal client actions, so it also works in multiplayer.
 */
public final class InventoryUse {
	private static final int HOTBAR_SIZE = 9;
	private static final int MAIN_INVENTORY_END = 36;

	private InventoryUse() {
	}

	public static boolean canAct(Minecraft minecraft) {
		LocalPlayer player = minecraft.player;
		return player != null && player.isAlive() && !player.isSpectator() && player.level() == minecraft.level
			&& minecraft.gameMode != null && minecraft.gui.screen() == null && !CameraControl.freecam()
			&& !player.isUsingItem() && !minecraft.options.keyUse.isDown() && !ClickPacer.isBusy();
	}

	public static boolean has(final LocalPlayer player, final Predicate<ItemStack> wanted) {
		Inventory inventory = player.getInventory();
		if (wanted.test(player.getOffhandItem())) {
			return true;
		}

		for (int slot = 0; slot < MAIN_INVENTORY_END; slot++) {
			if (wanted.test(inventory.getItem(slot))) {
				return true;
			}
		}

		return false;
	}

	/**
	 * Runs {@code action} with a matching item in the given hand and puts everything back afterwards.
	 * Returns {@code false} if there is no matching item (or it is in the main inventory while a screen is open).
	 */
	public static boolean with(final Minecraft minecraft, final Predicate<ItemStack> wanted, final Function<InteractionHand, Boolean> action) {
		LocalPlayer player = minecraft.player;
		if (player == null || minecraft.gameMode == null || minecraft.gui.screen() != null
			|| !player.isAlive() || player.isSpectator() || CameraControl.freecam() || ClickPacer.isBusy()) {
			return false;
		}

		if (wanted.test(player.getMainHandItem())) {
			return action.apply(InteractionHand.MAIN_HAND);
		}

		if (wanted.test(player.getOffhandItem())) {
			return action.apply(InteractionHand.OFF_HAND);
		}

		Inventory inventory = player.getInventory();
		int selected = inventory.getSelectedSlot();
		for (int slot = 0; slot < HOTBAR_SIZE; slot++) {
			if (wanted.test(inventory.getItem(slot))) {
				inventory.setSelectedSlot(slot);
				try {
					return action.apply(InteractionHand.MAIN_HAND);
				} finally {
					if (inventory.getSelectedSlot() == slot) {
						inventory.setSelectedSlot(selected);
					}
				}
			}
		}

		if (player.containerMenu != player.inventoryMenu || SlotLocks.blocksMove(selected)
			|| !ClickPacer.canBackgroundInventoryClick(player)) {
			return false;
		}

		// In Server Compatibility mode, avoid silent main-inventory SWAP packets while moving/sprinting.
		if (ClickPacer.isServerCompat()) {
			return false;
		}

		// Inventory menu slots 9-35 are the main inventory, in the same order as the inventory itself.
		int containerId = player.inventoryMenu.containerId;
		for (int slot = HOTBAR_SIZE; slot < MAIN_INVENTORY_END; slot++) {
			if (!SlotLocks.blocksMove(slot) && wanted.test(inventory.getItem(slot))) {
				minecraft.gameMode.handleContainerInput(containerId, slot, selected, ContainerInput.SWAP, player);
				ItemStack original = inventory.getItem(slot).copy();
				try {
					return wanted.test(player.getMainHandItem()) && action.apply(InteractionHand.MAIN_HAND);
				} finally {
					if (minecraft.player == player && player.containerMenu == player.inventoryMenu
						&& player.inventoryMenu.getCarried().isEmpty() && ItemStack.matches(original, inventory.getItem(slot))
						&& (inventory.getItem(selected).isEmpty() || wanted.test(inventory.getItem(selected)))) {
						minecraft.gameMode.handleContainerInput(containerId, slot, selected, ContainerInput.SWAP, player);
					}
				}
			}
		}

		return false;
	}

	/** Selects a hotbar slot holding a matching item, if there is one. Returns whether the held item now matches. */
	public static boolean select(final LocalPlayer player, final Predicate<ItemStack> wanted) {
		if (wanted.test(player.getMainHandItem())) {
			return true;
		}

		Inventory inventory = player.getInventory();
		for (int slot = 0; slot < HOTBAR_SIZE; slot++) {
			if (wanted.test(inventory.getItem(slot))) {
				inventory.setSelectedSlot(slot);
				return true;
			}
		}

		return false;
	}
}
