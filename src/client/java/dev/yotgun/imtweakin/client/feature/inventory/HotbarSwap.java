package dev.yotgun.imtweakin.client.feature.inventory;

import dev.yotgun.imtweakin.client.config.Modules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.InventoryMenu;

/**
 * #60 Hotbar swap: a key swaps the hotbar with a row of the inventory. "Cycle" moves every row down by one
 * (the bottom row becomes the hotbar and the hotbar becomes the top row), so pressing it four times gets back
 * to the start. Uses the same swap clicks as the number keys in the inventory, so it works in multiplayer.
 */
public final class HotbarSwap {
	/** InventoryMenu slot of the first slot of each inventory row (top to bottom). */
	private static final int[] ROW_START = {9, 18, 27};

	private HotbarSwap() {
	}

	public static void swap(final Minecraft minecraft) {
		LocalPlayer player = minecraft.player;
		if (!Modules.HOTBAR_SWAP.enabled() || player == null || minecraft.gui.screen() != null || player.containerMenu != player.inventoryMenu) {
			return;
		}

		InventoryMenu menu = player.inventoryMenu;
		if (!menu.getCarried().isEmpty()) {
			return;
		}

		int[] rows = switch (Modules.HOTBAR_SWAP_ROW.get()) {
			case TOP -> new int[] {0};
			case MIDDLE -> new int[] {1};
			case BOTTOM -> new int[] {2};
			case CYCLE -> new int[] {0, 1, 2};
		};

		for (int column = 0; column < 9; column++) {
			if (columnLocked(column, rows)) {
				continue;
			}

			for (int row : rows) {
				Slots.click(minecraft, menu, ROW_START[row] + column, column, ContainerInput.SWAP);
			}
		}
	}

	/** Locked slots (with "Prevent Moving") keep their column out of the swap, so the rows stay in order. */
	private static boolean columnLocked(final int column, final int[] rows) {
		if (!Modules.ITEM_LOCK_MOVE.get()) {
			return false;
		}

		if (SlotLocks.isLocked(column)) {
			return true;
		}

		for (int row : rows) {
			if (SlotLocks.isLocked(ROW_START[row] + column)) {
				return true;
			}
		}

		return false;
	}
}
