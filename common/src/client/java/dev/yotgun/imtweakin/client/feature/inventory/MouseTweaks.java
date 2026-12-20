package dev.yotgun.imtweakin.client.feature.inventory;

import dev.yotgun.imtweakin.client.config.Modules;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * #52 Mouse tweaks, in the style of the Mouse Tweaks mod:
 * <ul>
 *   <li><b>Drag to Move:</b> click a stack to pick it up, keep the button held and drag over other stacks of the
 *       same item to gather them onto the cursor.</li>
 *   <li><b>Shift-Drag:</b> shift-click a stack and keep the button held: every stack dragged over is shift-clicked.</li>
 *   <li><b>Scroll to Transfer:</b> scroll down over a stack to move one item to the other side of the screen,
 *       scroll up to pull one matching item from the other side.</li>
 * </ul>
 * The split-stack shift-click fix is not here: it is always on and lives in {@code AbstractContainerScreenMixin}.
 */
public final class MouseTweaks {
	private static final Set<Slot> VISITED = new HashSet<>();
	private static boolean leftPress;
	private static boolean pressedWithEmptyCursor;
	private static boolean pressedWithShift;

	private MouseTweaks() {
	}

	/** Called before vanilla handles a click. */
	public static void clear() {
		VISITED.clear();
		leftPress = false;
	}

	public static void pressed(final AbstractContainerScreen<?> screen, final MouseButtonEvent event) {
		clear();
		ClickPacer.manualInput();
		if (!Modules.MOUSE_TWEAKS.enabled()) {
			return;
		}
		leftPress = event.isLeftMouse();
		pressedWithEmptyCursor = screen.getMenu().getCarried().isEmpty();
		pressedWithShift = event.hasShiftDown();
		Slot origin = Slots.hovered(screen);
		if (origin != null) {
			VISITED.add(origin);
		}
	}

	/** Called before vanilla handles a drag. Returns true if the drag was used. */
	public static boolean dragged(final AbstractContainerScreen<?> screen, final MouseButtonEvent event) {
		if (!Modules.MOUSE_TWEAKS.enabled() || !leftPress || !event.isLeftMouse() || !pressedWithEmptyCursor || !Slots.supported(screen)) {
			return false;
		}

		Slot slot = Slots.hovered(screen);
		if (slot == null || VISITED.contains(slot) || !slot.hasItem() || SlotLocks.blocksMove(slot)) {
			return false;
		}

		Minecraft minecraft = Minecraft.getInstance();
		AbstractContainerMenu menu = screen.getMenu();
		ItemStack carried = menu.getCarried();
		if (pressedWithShift && event.hasShiftDown()) {
			if (Modules.MOUSE_TWEAKS_SHIFT_DRAG.get() && carried.isEmpty() && slot.mayPickup(minecraft.player)) {
				if (!ClickPacer.isBusy()) {
					VISITED.add(slot);
					ClickPacer.batch(minecraft, menu, Modules.MOUSE_TWEAKS,
						List.of(new ClickPacer.Click(Slots.menuIndex(menu, slot), 0, ContainerInput.QUICK_MOVE)));
				}
				return true;
			}
		} else if (!pressedWithShift && !event.hasShiftDown() && Modules.MOUSE_TWEAKS_DRAG.get() && !carried.isEmpty()) {
			ItemStack stack = slot.getItem();
			int maxStack = Math.min(carried.getMaxStackSize(), slot.getMaxStackSize(carried));
			if (ItemStack.isSameItemSameComponents(stack, carried)
				&& stack.getCount() + carried.getCount() <= maxStack
				&& slot.mayPickup(minecraft.player)
				&& slot.mayPlace(carried)) {
				// Drop the cursor stack onto this one, then pick the combined stack back up.
				// User-owned cursor gestures must never run later.
				if (ClickPacer.isServerCompat() || ClickPacer.isBusy() || !Slots.ordinary(stack) || !Slots.ordinary(carried)) {
					return false;
				}
				VISITED.add(slot);
				Slots.click(minecraft, menu, Slots.menuIndex(menu, slot), 0, ContainerInput.PICKUP);
				if (menu.getCarried().isEmpty() && minecraft.player.containerMenu == menu) {
					Slots.click(minecraft, menu, Slots.menuIndex(menu, slot), 0, ContainerInput.PICKUP);
				}
				return true;
			}
		}

		return false;
	}

	/** Called before vanilla handles scrolling. Returns true if the scroll was used. */
	public static boolean scrolled(final AbstractContainerScreen<?> screen, final double amount) {
		if (!Modules.MOUSE_TWEAKS.enabled() || !Modules.MOUSE_TWEAKS_SCROLL.get() || amount == 0.0 || !Slots.supported(screen)) {
			return false;
		}

		AbstractContainerMenu menu = screen.getMenu();
		Slot slot = Slots.hovered(screen);
		if (!menu.getCarried().isEmpty()
			|| slot == null
			|| !slot.hasItem()
			|| slot.getItem().has(DataComponents.BUNDLE_CONTENTS) // vanilla scrolls through bundles
			|| SlotLocks.blocksMove(slot)
			|| !(Slots.isPlayerStorage(slot) || Slots.isContainerStorage(slot))) {
			return false;
		}

		Minecraft minecraft = Minecraft.getInstance();
		ItemStack stack = slot.getItem();
		List<Slot> other = Slots.otherSide(menu, slot);
		if (amount < 0.0) {
			if (!slot.mayPickup(minecraft.player)) {
				return true;
			}

			Slot target = null;
			for (Slot candidate : other) {
				ItemStack there = candidate.getItem();
				if (ItemStack.isSameItemSameComponents(there, stack) && there.getCount() < candidate.getMaxStackSize(there) && candidate.mayPlace(stack)) {
					target = candidate;
					break;
				}
			}

			if (target == null) {
				for (Slot candidate : other) {
					if (!candidate.hasItem() && candidate.mayPlace(stack)) {
						target = candidate;
						break;
					}
				}
			}

			if (target != null) {
				move(minecraft, menu, slot, target);
			}
		} else {
			if (stack.getCount() >= slot.getMaxStackSize(stack)) {
				return true;
			}

			for (Slot candidate : other) {
				if (ItemStack.isSameItemSameComponents(candidate.getItem(), stack) && candidate.mayPickup(minecraft.player)) {
					move(minecraft, menu, candidate, slot);
					break;
				}
			}
		}

		return true;
	}

	/** Moves one item: pick up the source stack, right-click one item into the target, put the rest back. */
	private static void move(final Minecraft minecraft, final AbstractContainerMenu menu, final Slot from, final Slot to) {
		ClickPacer.transfer(minecraft, menu, Modules.MOUSE_TWEAKS, Slots.menuIndex(menu, from), Slots.menuIndex(menu, to), 1);
	}
}
