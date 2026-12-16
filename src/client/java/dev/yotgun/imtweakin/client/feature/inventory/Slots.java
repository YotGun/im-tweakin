package dev.yotgun.imtweakin.client.feature.inventory;

import dev.yotgun.imtweakin.client.mixin.AbstractContainerScreenAccessor;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import org.jspecify.annotations.Nullable;

/**
 * Shared helpers for the inventory tweaks. Every change is made with normal slot clicks (the same packets a
 * player's own clicks send), so the tweaks work the same in singleplayer and multiplayer.
 */
public final class Slots {
	private Slots() {
	}

	/** Container screens the tweaks work in. The creative inventory has its own slot rules, so it is left alone. */
	public static boolean supported(final @Nullable Object screen) {
		return screen instanceof AbstractContainerScreen<?> && !(screen instanceof CreativeModeInventoryScreen);
	}

	public static @Nullable Slot hovered(final AbstractContainerScreen<?> screen) {
		SlotWidget widget = ((AbstractContainerScreenAccessor) screen).imtweakin$hoveredSlot();
		return widget != null ? widget.slot() : null;
	}

	public static void click(final Minecraft minecraft, final AbstractContainerMenu menu, final int slot, final int button, final ContainerInput input) {
		minecraft.gameMode.handleContainerInput(menu.containerId, slot, button, input, minecraft.player);
	}

	public static boolean isPlayerSlot(final Slot slot) {
		return slot.container instanceof Inventory;
	}

	/** Slots that hold the player's own items: main inventory and hotbar (not armour, offhand or crafting). */
	public static boolean isPlayerStorage(final Slot slot) {
		return isPlayerSlot(slot) && (slot.getSection() == Slot.Section.INVENTORY || slot.getSection() == Slot.Section.HOTBAR);
	}

	/** Slots of the opened block or entity that hold items (not results). */
	public static boolean isContainerStorage(final Slot slot) {
		return !isPlayerSlot(slot) && switch (slot.getSection()) {
			case CONTAINER, INPUT, SECOND_INPUT, FUEL -> true;
			default -> false;
		};
	}

	/**
	 * Where items move to from {@code from}: the other side of the screen (container ↔ player). Screens with
	 * no container slots, like the player inventory, move between the main inventory and the hotbar.
	 */
	public static List<Slot> otherSide(final AbstractContainerMenu menu, final Slot from) {
		// The player inventory's 2x2 crafting grid doesn't count as a container to move into.
		boolean hasContainer = !(menu instanceof InventoryMenu) && menu.slots.stream().anyMatch(Slots::isContainerStorage);
		List<Slot> result = new ArrayList<>();
		for (Slot slot : menu.slots) {
			if (slot == from || !slot.isActive()) {
				continue;
			}

			boolean other;
			if (hasContainer) {
				other = isContainerStorage(from) ? isPlayerStorage(slot) : isPlayerStorage(from) && isContainerStorage(slot);
			} else {
				other = isPlayerStorage(from) && isPlayerStorage(slot) && slot.getSection() != from.getSection();
			}

			if (other && !SlotLocks.blocksMove(slot)) {
				result.add(slot);
			}
		}

		return result;
	}
}
