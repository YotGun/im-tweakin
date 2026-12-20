package dev.yotgun.imtweakin.client.feature.inventory;

import dev.yotgun.imtweakin.client.mixin.AbstractContainerScreenAccessor;
import dev.yotgun.imtweakin.client.mixin.CreativeSlotWrapperAccessor;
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
	/** Third-party items can consume an occupied slot on ordinary pickup. Cache per class, never per stack. */
	private static final ClassValue<Boolean> specialClick = new ClassValue<>() {
		@Override
		protected Boolean computeValue(Class<?> type) {
			for (var method : type.getMethods()) {
				if (method.getDeclaringClass() != net.minecraft.world.item.Item.class
					&& (method.getName().equals("overrideOtherStackedOnMe") || method.getName().equals("overrideStackedOnOther"))) {
					return true;
				}
			}
			return false;
		}
	};

	public static boolean ordinary(net.minecraft.world.item.ItemStack stack) {
		return stack.isEmpty() || !stack.has(net.minecraft.core.component.DataComponents.BUNDLE_CONTENTS)
			&& !specialClick.get(stack.getItem().getClass());
	}

	private Slots() {
	}

	/** Container screens the tweaks work in. In the creative menu that is its Inventory tab. */
	public static boolean supported(final @Nullable Object screen) {
		if (screen instanceof CreativeModeInventoryScreen creative) {
			return creative.isInventoryOpen();
		}

		return screen instanceof AbstractContainerScreen<?>;
	}

	/** The real slot behind the creative Inventory tab's wrapper slots; other slots are returned as they are. */
	public static Slot unwrap(final Slot slot) {
		return slot instanceof CreativeSlotWrapperAccessor wrapper ? wrapper.imtweakin$target() : slot;
	}

	/** The index of a player slot in the player's {@link Inventory}: 0–8 hotbar, 9–35 main, 36–39 armour, 40 offhand. */
	public static int inventoryIndex(final Slot slot) {
		return unwrap(slot).getContainerSlot();
	}

	public static @Nullable Slot hovered(final AbstractContainerScreen<?> screen) {
		SlotWidget widget = ((AbstractContainerScreenAccessor) screen).imtweakin$hoveredSlot();
		return widget != null ? widget.slot() : null;
	}

	/** Creative inventory wrappers and the trash slot are appended without assigning Slot.index. */
	public static int menuIndex(AbstractContainerMenu menu, Slot slot) {
		int index = slot.index;
		return index >= 0 && index < menu.slots.size() && menu.getSlot(index) == slot
			? index : menu.slots.indexOf(slot);
	}

	public static void click(final Minecraft minecraft, final AbstractContainerMenu menu, final int slot, final int button, final ContainerInput input) {
		if (menu instanceof CreativeModeInventoryScreen.ItemPickerMenu) {
			// The Inventory tab omits the first five survival slots. Only real wrappers may be sent.
			if (slot < 0 || slot >= menu.slots.size() || !(menu.getSlot(slot) instanceof CreativeSlotWrapperAccessor wrapper)) {
				return;
			}
			Slot target = wrapper.imtweakin$target();
			if (minecraft.player.inventoryMenu.getSlot(target.index) != target) {
				return;
			}
			minecraft.player.inventoryMenu.clicked(target.index, button, input, minecraft.player);
			minecraft.player.inventoryMenu.broadcastChanges();
			return;
		}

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
		boolean hasContainer = !(menu instanceof InventoryMenu) && !(menu instanceof CreativeModeInventoryScreen.ItemPickerMenu)
			&& menu.slots.stream().anyMatch(Slots::isContainerStorage);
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
