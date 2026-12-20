package dev.yotgun.imtweakin.client.feature.inventory;

import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.mixin.AbstractContainerScreenAccessor;
import java.util.ArrayList;
import java.util.List;
import dev.yotgun.imtweakin.client.platform.ClientPlatform;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Container Quick Actions: compact Deposit Matching, Loot All, and Restock buttons placed beside
 * container storage screens. Every action routes through {@link ClickPacer}, respects {@link SlotLocks},
 * protects bundles/special-click items, and works cleanly in Server Compatibility Mode.
 */
public final class ContainerActions {
	private static final List<ActionButton> BUTTONS = new ArrayList<>();

	private ContainerActions() {
	}

	public static boolean buttonsShown() {
		return !BUTTONS.isEmpty();
	}

	public static void clear() {
		BUTTONS.clear();
	}

	public static void add(final Minecraft minecraft, final AbstractContainerScreen<?> screen) {
		BUTTONS.clear();
		if (!Modules.CONTAINER_ACTIONS.enabled()) {
			return;
		}
		AbstractContainerMenu menu = screen.getMenu();
		if (!InventorySort.sortableContainer(menu)) {
			return;
		}

		// Place compact action buttons horizontally above the container's top-left edge so they never
		// clash with Inventory Sorting on the right edge, Container Search on top-right, or Recipe Lookup.
		int xOffset = 0;
		if (Modules.CONTAINER_ACTIONS_DEPOSIT.get()) {
			addButton(screen, xOffset, "\u2191", "imtweakin.container_actions.deposit", () -> depositMatching(minecraft, menu));
			xOffset += 20;
		}
		if (Modules.CONTAINER_ACTIONS_LOOT.get()) {
			addButton(screen, xOffset, "\u2193", "imtweakin.container_actions.loot", () -> lootAll(minecraft, menu));
			xOffset += 20;
		}
		if (Modules.CONTAINER_ACTIONS_RESTOCK.get()) {
			addButton(screen, xOffset, "\u21C4", "imtweakin.container_actions.restock", () -> restock(minecraft, menu));
		}
		reposition(screen);
	}

	private static void addButton(
		final AbstractContainerScreen<?> screen, final int xOffset,
		final String glyph, final String tooltipKey, final Runnable action
	) {
		Button button = Button.builder(Component.literal(glyph), b -> action.run())
			.size(18, 14)
			.tooltip(Tooltip.create(Component.translatable(tooltipKey)))
			.build();
		BUTTONS.add(new ActionButton(button, xOffset));
		ClientPlatform.INSTANCE.widgets(screen).add(button);
	}

	public static void reposition(final AbstractContainerScreen<?> screen) {
		if (BUTTONS.isEmpty()) {
			return;
		}
		AbstractContainerScreenAccessor access = (AbstractContainerScreenAccessor) screen;
		int baseX = access.imtweakin$leftPos();
		int y = access.imtweakin$topPos() >= 16 ? access.imtweakin$topPos() - 16 : Math.max(2, access.imtweakin$topPos() - 14);
		for (ActionButton entry : BUTTONS) {
			entry.button().setPosition(baseX + entry.xOffset(), y);
		}
	}

	/** Moves unlocked player stacks that match an item already present in the container. */
	public static void depositMatching(final Minecraft minecraft, final AbstractContainerMenu menu) {
		if (minecraft.player == null || !menu.getCarried().isEmpty()) {
			return;
		}
		List<ItemStack> templates = new ArrayList<>();
		for (Slot slot : menu.slots) {
			if (Slots.isContainerStorage(slot) && slot.hasItem()) {
				templates.add(slot.getItem());
			}
		}
		if (templates.isEmpty()) {
			return;
		}

		boolean includeHotbar = !Modules.CONTAINER_ACTIONS_SKIP_HOTBAR.get();
		List<ClickPacer.Click> clicks = new ArrayList<>();
		for (Slot slot : menu.slots) {
			if (!Slots.isPlayerStorage(slot) || !slot.hasItem() || SlotLocks.blocksMove(slot) || !slot.mayPickup(minecraft.player)) {
				continue;
			}
			int invIndex = Slots.inventoryIndex(slot);
			if (!includeHotbar && invIndex >= 0 && invIndex < 9) {
				continue;
			}
			ItemStack stack = slot.getItem();
			if (!Slots.ordinary(stack)) {
				continue;
			}
			boolean matches = false;
			for (ItemStack template : templates) {
				if (ItemStack.isSameItemSameComponents(stack, template)) {
					matches = true;
					break;
				}
			}
			if (matches) {
				clicks.add(new ClickPacer.Click(Slots.menuIndex(menu, slot), 0, ContainerInput.QUICK_MOVE));
			}
		}

		if (!clicks.isEmpty()) {
			ClickPacer.batch(minecraft, menu, Modules.CONTAINER_ACTIONS, clicks);
		}
	}

	/** Moves all unlocked items from the container into the player's inventory. */
	public static void lootAll(final Minecraft minecraft, final AbstractContainerMenu menu) {
		if (minecraft.player == null || !menu.getCarried().isEmpty()) {
			return;
		}
		List<ClickPacer.Click> clicks = new ArrayList<>();
		for (Slot slot : menu.slots) {
			if (!Slots.isContainerStorage(slot) || !slot.hasItem() || SlotLocks.blocksMove(slot) || !slot.mayPickup(minecraft.player)) {
				continue;
			}
			if (!Slots.ordinary(slot.getItem())) {
				continue;
			}
			clicks.add(new ClickPacer.Click(Slots.menuIndex(menu, slot), 0, ContainerInput.QUICK_MOVE));
		}

		if (!clicks.isEmpty()) {
			ClickPacer.batch(minecraft, menu, Modules.CONTAINER_ACTIONS, clicks);
		}
	}

	/** Tops up partial stacks in the player's inventory/hotbar using matching stacks from the container. */
	public static void restock(final Minecraft minecraft, final AbstractContainerMenu menu) {
		if (minecraft.player == null || !menu.getCarried().isEmpty()) {
			return;
		}
		List<Slot> containerSlots = new ArrayList<>();
		List<Integer> containerCounts = new ArrayList<>();
		for (Slot slot : menu.slots) {
			if (Slots.isContainerStorage(slot) && slot.hasItem() && !SlotLocks.blocksMove(slot)
				&& slot.mayPickup(minecraft.player) && Slots.ordinary(slot.getItem())) {
				containerSlots.add(slot);
				containerCounts.add(slot.getItem().getCount());
			}
		}
		if (containerSlots.isEmpty()) {
			return;
		}

		List<ClickPacer.Click> clicks = new ArrayList<>();
		for (Slot target : menu.slots) {
			if (!Slots.isPlayerStorage(target) || !target.hasItem() || SlotLocks.blocksMove(target)) {
				continue;
			}
			ItemStack wanted = target.getItem();
			int max = Math.min(wanted.getMaxStackSize(), target.getMaxStackSize(wanted));
			int need = max - wanted.getCount();
			if (need <= 0 || !Slots.ordinary(wanted) || !target.mayPlace(wanted)) {
				continue;
			}

			int targetIndex = Slots.menuIndex(menu, target);
			for (int i = 0; i < containerSlots.size() && need > 0; i++) {
				int available = containerCounts.get(i);
				if (available <= 0) {
					continue;
				}
				Slot source = containerSlots.get(i);
				if (!ItemStack.isSameItemSameComponents(source.getItem(), wanted)) {
					continue;
				}
				int sourceIndex = Slots.menuIndex(menu, source);
				// Pick up source stack, merge onto target slot, and put any surplus back in source slot.
				clicks.add(new ClickPacer.Click(sourceIndex, 0, ContainerInput.PICKUP));
				clicks.add(new ClickPacer.Click(targetIndex, 0, ContainerInput.PICKUP));
				if (available > need) {
					clicks.add(new ClickPacer.Click(sourceIndex, 0, ContainerInput.PICKUP));
					containerCounts.set(i, available - need);
					need = 0;
				} else {
					containerCounts.set(i, 0);
					need -= available;
				}
			}
		}

		if (!clicks.isEmpty()) {
			ClickPacer.batch(minecraft, menu, Modules.CONTAINER_ACTIONS, clicks);
		}
	}

	private record ActionButton(Button button, int xOffset) {
	}
}
