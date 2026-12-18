package dev.yotgun.imtweakin.client.feature.inventory;

import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.mixin.AbstractContainerScreenAccessor;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalInt;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.SpriteIconButton;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;

/**
 * Hooks the inventory tweaks into every container screen: sort buttons and keys (#51), the lock key (#53), hotbar swap (#60),
 * scrolling (#52), the search box (#59) and remembering the ender chest (#49).
 */
public final class InventoryScreens {
	/** The friends list's sort icon, so resource packs restyle the button too. */
	private static final Identifier SORT_SPRITE = Identifier.withDefaultNamespace("friends/sort_alphabetical");
	private static final List<SortButton> BUTTONS = new ArrayList<>();
	private static KeyMapping sortKey;
	private static KeyMapping lockKey;
	private static KeyMapping hotbarSwapKey;

	private InventoryScreens() {
	}

	public static void init(final KeyMapping sort, final KeyMapping lock, final KeyMapping hotbarSwap) {
		sortKey = sort;
		lockKey = lock;
		hotbarSwapKey = hotbarSwap;
		ScreenEvents.AFTER_INIT.register((minecraft, screen, width, height) -> {
			if (!(screen instanceof AbstractContainerScreen<?> container)) {
				return;
			}

			// The creative menu can switch to and from its Inventory tab without being set up again, so the keys
			// and scrolling check every time; the buttons and search box are only for survival-style screens.
			if (!(screen instanceof CreativeModeInventoryScreen)) {
				addSortButtons(minecraft, container);
				ContainerSearch.add(container, minecraft);
				dev.yotgun.imtweakin.client.feature.inventory.recipes.RecipeLookup.add(container, minecraft);
				if (EnderChestCache.isEnderChest(container)) {
					EnderChestCache.opened();
				}
			}

			ScreenKeyboardEvents.allowKeyPress(screen).register((s, event) -> !(Slots.supported(s) && keyPressed(minecraft, container, event)));
			ScreenMouseEvents.allowMouseScroll(screen).register((s, x, y, horizontal, vertical) -> !MouseTweaks.scrolled(container, vertical));
			ScreenEvents.beforeExtract(screen).register((s, graphics) -> reposition(container));
			ScreenEvents.remove(screen).register(s -> {
				if (EnderChestCache.isEnderChest(container)) {
					EnderChestCache.closed(minecraft, container);
				}

				ContainerSearch.closed();
				dev.yotgun.imtweakin.client.feature.inventory.recipes.RecipeLookup.closed();
				BUTTONS.clear();
			});
		});
	}

	private static boolean keyPressed(final Minecraft minecraft, final AbstractContainerScreen<?> screen, final KeyEvent event) {
		if (event.hasControlDown() && event.key() == com.mojang.blaze3d.platform.InputConstants.KEY_F && ContainerSearch.focus()) {
			return true;
		}

		if (screen.isInputCaptured()) {
			return false; // typing in the search box
		}

		if (Modules.INVENTORY_SORT.enabled() && sortKey.matches(event)) {
			InventorySort.sort(minecraft, screen.getMenu(), Slots.hovered(screen));
			return true;
		}

		if (Modules.HOTBAR_SWAP.enabled() && hotbarSwapKey.matches(event)) {
			HotbarSwap.swap(minecraft, screen.getMenu());
			return true;
		}

		if (Modules.ITEM_LOCK.enabled() && lockKey.matches(event)) {
			Slot slot = Slots.hovered(screen);
			if (slot != null) {
				SlotLocks.toggle(minecraft, slot);
				return true;
			}
		}

		return false;
	}

	/** Whether the open screen has sort buttons beside it (things placed to the right leave room for them). */
	public static boolean sortButtonsShown() {
		return !BUTTONS.isEmpty();
	}

	/** One button beside the container and one beside the player's inventory, lined up with their top row. */
	private static void addSortButtons(final Minecraft minecraft, final AbstractContainerScreen<?> screen) {
		BUTTONS.clear();
		if (!Modules.INVENTORY_SORT.enabled() || !Modules.INVENTORY_SORT_BUTTON.get()) {
			return;
		}

		AbstractContainerMenu menu = screen.getMenu();
		if (InventorySort.sortableContainer(menu)) {
			addSortButton(minecraft, screen, true);
		}

		addSortButton(minecraft, screen, false);
	}

	private static void addSortButton(final Minecraft minecraft, final AbstractContainerScreen<?> screen, final boolean container) {
		AbstractContainerMenu menu = screen.getMenu();
		OptionalInt top = menu.slots.stream()
			.filter(slot -> container ? Slots.isContainerStorage(slot) && slot.getSection() == Slot.Section.CONTAINER : Slots.isPlayerSlot(slot) && slot.getSection() == Slot.Section.INVENTORY)
			.mapToInt(slot -> slot.y)
			.min();
		if (top.isEmpty()) {
			return;
		}

		Component name = Component.translatable(container ? "imtweakin.inventory.sort_container" : "imtweakin.inventory.sort_inventory");
		SpriteIconButton button = SpriteIconButton.builder(name, b -> InventorySort.sort(minecraft, menu, container), true)
			.sprite(SORT_SPRITE, 16, 16)
			.size(20, 20)
			.withTootip()
			.build();
		BUTTONS.add(new SortButton(button, top.getAsInt() - 2));
		Screens.getWidgets(screen).add(button);
		reposition(screen);
	}

	/** The recipe book moves the player inventory screen, so widgets follow the screen every frame. */
	private static void reposition(final AbstractContainerScreen<?> screen) {
		AbstractContainerScreenAccessor access = (AbstractContainerScreenAccessor) screen;
		for (SortButton button : BUTTONS) {
			button.button.setPosition(access.imtweakin$leftPos() + access.imtweakin$imageWidth() + 2, access.imtweakin$topPos() + button.y);
		}

		ContainerSearch.position(access);
		dev.yotgun.imtweakin.client.feature.inventory.recipes.RecipeLookup.position(screen);
	}

	private record SortButton(SpriteIconButton button, int y) {
	}
}
