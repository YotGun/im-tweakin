package dev.yotgun.imtweakin.client.feature.inventory;

import dev.yotgun.imtweakin.client.config.Modules;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.DispenserMenu;
import net.minecraft.world.inventory.HopperMenu;
import net.minecraft.world.inventory.ShulkerBoxMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * #51 Inventory sorting: merges stacks and sorts either the opened container or the player's main inventory
 * (the hotbar is left alone), using normal slot clicks. Locked slots (#53) are skipped.
 */
public final class InventorySort {
	/** Safety limit so a server that rejects clicks can never make this loop forever. */
	private static final int MAX_CLICKS = 1000;
	private static final Object2IntMap<Item> CREATIVE_ORDER = new Object2IntOpenHashMap<>();

	private InventorySort() {
	}

	/** Whether the container part of this menu is plain storage that can be sorted. */
	public static boolean sortableContainer(final AbstractContainerMenu menu) {
		return menu instanceof ChestMenu || menu instanceof ShulkerBoxMenu || menu instanceof DispenserMenu || menu instanceof HopperMenu;
	}

	/**
	 * Sorts the part of the screen under the mouse: the container, or the player's inventory. With the mouse
	 * over neither, the container is sorted if there is one.
	 */
	public static void sort(final Minecraft minecraft, final AbstractContainerMenu menu, final @Nullable Slot hovered) {
		boolean container;
		if (hovered != null && Slots.isPlayerStorage(hovered)) {
			container = false;
		} else if (hovered != null && Slots.isContainerStorage(hovered)) {
			container = sortableContainer(menu);
			if (!container) {
				return;
			}
		} else {
			container = sortableContainer(menu);
		}

		sort(minecraft, menu, container);
	}

	public static void sort(final Minecraft minecraft, final AbstractContainerMenu menu, final boolean container) {
		if (!Modules.INVENTORY_SORT.enabled() || !menu.getCarried().isEmpty()) {
			return;
		}

		List<Slot> region = new ArrayList<>();
		for (Slot slot : menu.slots) {
			boolean inRegion = container
				? Slots.isContainerStorage(slot) && slot.getSection() == Slot.Section.CONTAINER
				: Slots.isPlayerSlot(slot) && slot.getSection() == Slot.Section.INVENTORY;
			if (inRegion && slot.isActive() && !SlotLocks.isLocked(slot)) {
				region.add(slot);
			}
		}

		if (region.size() < 2) {
			return;
		}

		int[] clicks = {0};
		merge(minecraft, menu, region, clicks);
		arrange(minecraft, menu, region, clicks);
	}

	/** Fills partial stacks from later stacks of the same item, so each item ends with at most one partial stack. */
	private static void merge(final Minecraft minecraft, final AbstractContainerMenu menu, final List<Slot> region, final int[] clicks) {
		for (int i = 0; i < region.size(); i++) {
			Slot target = region.get(i);
			for (int j = i + 1; j < region.size(); j++) {
				ItemStack stack = target.getItem();
				if (stack.isEmpty() || stack.getCount() >= target.getMaxStackSize(stack) || clicks[0] > MAX_CLICKS) {
					break;
				}

				Slot source = region.get(j);
				if (!ItemStack.isSameItemSameComponents(stack, source.getItem()) || !source.mayPickup(minecraft.player)) {
					continue;
				}

				click(minecraft, menu, source, clicks);
				click(minecraft, menu, target, clicks);
				if (!menu.getCarried().isEmpty()) {
					click(minecraft, menu, source, clicks);
				}
			}
		}
	}

	/** Moves stacks into their sorted place by swapping them through the cursor. */
	private static void arrange(final Minecraft minecraft, final AbstractContainerMenu menu, final List<Slot> region, final int[] clicks) {
		List<ItemStack> sorted = new ArrayList<>();
		for (Slot slot : region) {
			if (!slot.getItem().isEmpty()) {
				sorted.add(slot.getItem().copy());
			}
		}

		sorted.sort(comparator(minecraft));
		for (int i = 0; i < sorted.size() && clicks[0] < MAX_CLICKS; i++) {
			ItemStack wanted = sorted.get(i);
			Slot target = region.get(i);
			if (same(target.getItem(), wanted)) {
				continue;
			}

			Slot source = null;
			for (int j = i + 1; j < region.size(); j++) {
				if (same(region.get(j).getItem(), wanted)) {
					source = region.get(j);
					break;
				}
			}

			if (source == null || !source.mayPickup(minecraft.player)) {
				continue;
			}

			// Pick up the wanted stack, swap it with whatever is in the target slot, and put that down where it came from.
			click(minecraft, menu, source, clicks);
			click(minecraft, menu, target, clicks);
			if (!menu.getCarried().isEmpty()) {
				click(minecraft, menu, source, clicks);
			}

			if (!menu.getCarried().isEmpty()) {
				// Something went wrong (e.g. the server refused a click); stop rather than shuffle items around.
				return;
			}
		}
	}

	/** Same item and same count, so two stacks of one item still end up in order (full stack first). */
	private static boolean same(final ItemStack stack, final ItemStack wanted) {
		return !stack.isEmpty() && stack.getCount() == wanted.getCount() && ItemStack.isSameItemSameComponents(stack, wanted);
	}

	private static void click(final Minecraft minecraft, final AbstractContainerMenu menu, final Slot slot, final int[] clicks) {
		Slots.click(minecraft, menu, slot.index, 0, ContainerInput.PICKUP);
		clicks[0]++;
	}

	private static Comparator<ItemStack> comparator(final Minecraft minecraft) {
		Comparator<ItemStack> byName = Comparator.comparing(stack -> stack.getHoverName().getString());
		Comparator<ItemStack> creative = Comparator.<ItemStack>comparingInt(stack -> creativeIndex(minecraft, stack.getItem())).thenComparing(byName);
		Comparator<ItemStack> order = switch (Modules.INVENTORY_SORT_ORDER.get()) {
			case CREATIVE_ORDER -> creative;
			case NAME -> byName.thenComparingInt(stack -> creativeIndex(minecraft, stack.getItem()));
			// Biggest stacks first, so the things you have most of come first.
			case COUNT -> Comparator.<ItemStack>comparingInt(ItemStack::getCount).reversed().thenComparing(creative);
			case ID -> Comparator.<ItemStack, String>comparing(stack -> BuiltInRegistries.ITEM.getKey(stack.getItem()).toString()).thenComparing(byName);
			// Epic first, common last.
			case RARITY -> Comparator.<ItemStack>comparingInt(stack -> -stack.getRarity().ordinal()).thenComparing(creative);
		};
		return order.thenComparing(Comparator.<ItemStack>comparingInt(ItemStack::getCount).reversed());
	}

	/** Position of the item in the creative inventory's search tab, which lists every item in creative order. */
	private static int creativeIndex(final Minecraft minecraft, final Item item) {
		if (CREATIVE_ORDER.isEmpty() && minecraft.player != null) {
			CreativeModeTabs.tryRebuildTabContents(minecraft.player.connection.enabledFeatures(), false, minecraft.player.level().registryAccess());
			int index = 0;
			for (ItemStack stack : CreativeModeTabs.searchTab().getDisplayItems()) {
				if (!CREATIVE_ORDER.containsKey(stack.getItem())) {
					CREATIVE_ORDER.put(stack.getItem(), index++);
				}
			}
		}

		// Items missing from the creative inventory (like command blocks) go after everything else, in registry order.
		return CREATIVE_ORDER.getOrDefault(item, 100_000 + BuiltInRegistries.ITEM.getId(item));
	}

	/** The creative order depends on the world's enabled features, so it is rebuilt for every world. */
	public static void clearCache() {
		CREATIVE_ORDER.clear();
	}
}
