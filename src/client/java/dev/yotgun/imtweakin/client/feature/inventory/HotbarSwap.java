package dev.yotgun.imtweakin.client.feature.inventory;

import dev.yotgun.imtweakin.client.config.Modules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;

/**
 * #60 Hotbar swap: a key swaps the hotbar with a row of the inventory, while playing or with any container open.
 * "Cycle" moves every row down by one (the bottom row becomes the hotbar and the hotbar becomes the top row), so
 * pressing it four times gets back to the start. Uses the same swap clicks as the number keys in the inventory,
 * so it works in multiplayer.
 */
public final class HotbarSwap {
	/** Inventory index of the first slot of each inventory row (top to bottom). */
	private static final int[] ROW_START = {9, 18, 27};

	private HotbarSwap() {
	}

	/** The key while playing: swaps through the player's own inventory menu. */
	public static void swap(final Minecraft minecraft) {
		LocalPlayer player = minecraft.player;
		if (!Modules.HOTBAR_SWAP.enabled() || player == null || minecraft.gui.screen() != null) {
			return;
		}

		swap(minecraft, player.containerMenu);
	}

	/** Swaps in {@code menu}, which can be any open container screen's menu that shows the player's inventory. */
	public static void swap(final Minecraft minecraft, final AbstractContainerMenu menu) {
		if (!Modules.HOTBAR_SWAP.enabled() || minecraft.player == null || !menu.getCarried().isEmpty()) {
			return;
		}

		// Where each inventory slot is in this menu (container screens put the player's slots after their own).
		int[] menuSlot = new int[36];
		java.util.Arrays.fill(menuSlot, -1);
		for (Slot slot : menu.slots) {
			if (Slots.isPlayerSlot(slot)) {
				int index = Slots.inventoryIndex(slot);
				if (index >= 0 && index < menuSlot.length && menuSlot[index] < 0) {
					menuSlot[index] = slot.index;
				}
			}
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

			// Swapping the hotbar slot with the top, then the middle, then the bottom row slot moves each row down one.
			for (int row : rows) {
				int slot = menuSlot[ROW_START[row] + column];
				if (slot >= 0) {
					Slots.click(minecraft, menu, slot, column, ContainerInput.SWAP);
				}
			}
		}
	}

	/** Locked items (with "Prevent Moving") keep their column out of the swap, so the rows stay in order. */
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
