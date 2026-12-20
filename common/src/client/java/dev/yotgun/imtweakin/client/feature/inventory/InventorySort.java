package dev.yotgun.imtweakin.client.feature.inventory;

import dev.yotgun.imtweakin.client.config.Modules;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.core.component.DataComponents;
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
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BundleItem;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import org.jspecify.annotations.Nullable;

/**
 * #51 Inventory sorting: merges stacks and sorts either the opened container or the player's main inventory
 * (the hotbar is left alone), using normal slot clicks. Locked slots (#53) are skipped.
 *
 * <p>In Server Compatibility mode, clicks are paced one at a time via {@link ClickPacer} instead of bursting all
 * packets in a single tick. Also detects server plugin GUIs and validates {@code mayPickup}/{@code mayPlace}.
 */
public final class InventorySort {
	/** Safety limit so a server that rejects clicks can never make this loop forever. */
	private static final int MAX_CLICKS = 1000;
	private static final Object2IntMap<Item> CREATIVE_ORDER = new Object2IntOpenHashMap<>();

	private InventorySort() {
	}

	/** Whether the container part of this menu is plain storage that can be sorted (skipping plugin menus). */
	public static boolean sortableContainer(final AbstractContainerMenu menu) {
		if (!(menu instanceof ChestMenu || menu instanceof ShulkerBoxMenu || menu instanceof DispenserMenu || menu instanceof HopperMenu)) {
			return false;
		}

		// Heuristic: custom server plugin GUIs typically pad borders with unnamed/custom stained glass panes or barriers
		// in a ChestMenu. If at least a third of non-empty container slots are stained glass panes / barriers with custom names,
		// avoid scrambling a server menu.
		if (menu instanceof ChestMenu) {
			int nonEmpty = 0;
			int uiDecor = 0;
			for (Slot slot : menu.slots) {
				if (Slots.isContainerStorage(slot) && slot.getSection() == Slot.Section.CONTAINER && slot.hasItem()) {
					nonEmpty++;
					ItemStack stack = slot.getItem();
					if (isLikelyGuiDecor(stack)) {
						uiDecor++;
					}
				}
			}
			if (nonEmpty >= 4 && uiDecor * 3 >= nonEmpty) {
				return false;
			}
		}

		return true;
	}

	private static boolean isLikelyGuiDecor(final ItemStack stack) {
		Item item = stack.getItem();
		if (item == Items.BARRIER || item == Items.STRUCTURE_VOID) {
			return true;
		}

		String path = BuiltInRegistries.ITEM.getKey(item).getPath();
		if (path.endsWith("_stained_glass_pane") || path.equals("glass_pane")) {
			String name = stack.getHoverName().getString().trim();
			return name.isEmpty() || !stack.getHoverName().equals(item.getName(stack));
		}

		return false;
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
		if (!Modules.INVENTORY_SORT.enabled() || minecraft.player == null || !menu.getCarried().isEmpty()) {
			return;
		}

		if (container && !sortableContainer(menu)) {
			return;
		}

		// Bundles move through hotbar swaps, which the creative inventory doesn't support, so they stay put there.
		boolean moveContainers = Modules.INVENTORY_SORT_CONTAINERS.get() && !(minecraft.gui.screen() instanceof CreativeModeInventoryScreen);
		List<Slot> region = new ArrayList<>();
		for (Slot slot : menu.slots) {
			boolean inRegion = container
				? Slots.isContainerStorage(slot) && slot.getSection() == Slot.Section.CONTAINER
				: Slots.isPlayerSlot(slot) && slot.getSection() == Slot.Section.INVENTORY;
			if (inRegion && sortable(slot.getItem(), moveContainers) && slot.isActive() && !SlotLocks.isLocked(slot)) {
				region.add(slot);
			}
		}

		if (region.size() < 2) {
			return;
		}

		SortSession session = new SortSession(minecraft, menu, region, comparator(minecraft));
		ClickPacer.start(minecraft, menu, Modules.INVENTORY_SORT, session);
	}

	/** Bundles and shulker boxes only take part when Sort Bundles & Shulker Boxes is on; other special items never do. */
	private static boolean sortable(final ItemStack stack, final boolean moveContainers) {
		if (isBundle(stack) || isShulkerBox(stack)) {
			return moveContainers;
		}
		return Slots.ordinary(stack);
	}

	private static boolean isBundle(final ItemStack stack) {
		return !stack.isEmpty() && (stack.getItem() instanceof BundleItem || stack.has(DataComponents.BUNDLE_CONTENTS));
	}

	private static boolean isShulkerBox(final ItemStack stack) {
		return stack.getItem() instanceof BlockItem block && block.getBlock() instanceof ShulkerBoxBlock;
	}

	/**
	 * Stateful 1-click-per-step sorting session. Runs synchronously when Server Compatibility is off, or one
	 * predicted click per cadence interval when Server Compatibility is on.
	 */
	private static final class SortSession implements BooleanSupplier {
		private final Minecraft minecraft;
		private final AbstractContainerMenu menu;
		private final List<Slot> region;
		private final Comparator<ItemStack> comparator;
		private int clicks;
		private boolean merging = true;
		private int mergeI;
		private int mergeJ = 1;
		private @Nullable List<ItemStack> sorted;
		private int arrangeI;

		// Multi-click atomic swap micro-state (0 = idle, 1 = clicked source, 2 = clicked target, need put-back)
		private int swapStage;
		private @Nullable Slot pendingSource;
		private @Nullable Slot pendingTarget;
		/** The hotbar slot a bundle swap goes through, or -1 for an ordinary cursor swap. */
		private int swapButton = -1;

		SortSession(final Minecraft minecraft, final AbstractContainerMenu menu, final List<Slot> region, final Comparator<ItemStack> comparator) {
			this.minecraft = minecraft;
			this.menu = menu;
			this.region = region;
			this.comparator = comparator;
		}

		@Override
		public boolean getAsBoolean() {
			// The click limit only applies between swaps: stopping halfway would leave an item on the cursor.
			if (this.minecraft.player == null || this.minecraft.player.containerMenu != this.menu
				|| this.swapStage == 0 && this.region.getFirst().getSection() == Slot.Section.CONTAINER && !sortableContainer(this.menu)
				|| this.swapStage == 0 && this.clicks >= MAX_CLICKS) {
				return false;
			}

			// A bundle swap goes source -> hotbar, target -> hotbar, source -> hotbar, so no bundle ever meets the cursor.
			if (this.swapButton >= 0 && this.swapStage != 0) {
				int button = this.swapButton;
				Slot next = this.swapStage == 1 ? this.pendingTarget : this.pendingSource;
				if (this.swapStage == 1) {
					this.swapStage = 2;
				} else {
					this.swapStage = 0;
					this.swapButton = -1;
					this.pendingSource = null;
					this.pendingTarget = null;
				}
				return next != null && this.swap(next, button);
			}

			// Continue an in-progress 2- or 3-click swap first so the cursor never gets left holding an item.
			if (this.swapStage == 1 && this.pendingTarget != null && this.pendingSource != null) {
				this.doClick(this.pendingTarget);
				this.swapStage = 2;
				return true;
			}

			if (this.swapStage == 2 && this.pendingSource != null) {
				this.swapStage = 0;
				Slot source = this.pendingSource;
				this.pendingSource = null;
				this.pendingTarget = null;
				if (!this.menu.getCarried().isEmpty()) {
					this.doClick(source);
					// If the server refused the put-back, stop rather than scramble items.
					return this.menu.getCarried().isEmpty();
				}
				// Carried is already empty; fall through to advance to the next click.
			}

			if (!this.menu.getCarried().isEmpty()) {
				return false;
			}

			if (this.merging) {
				if (this.stepMerge()) {
					return true;
				}
				this.merging = false;
				this.buildSortedTarget();
			}

			return this.stepArrange();
		}

		private boolean stepMerge() {
			while (this.mergeI < this.region.size()) {
				Slot target = this.region.get(this.mergeI);
				ItemStack stack = target.getItem();
				if (stack.isEmpty() || stack.getCount() >= target.getMaxStackSize(stack)) {
					this.mergeI++;
					this.mergeJ = this.mergeI + 1;
					continue;
				}

				while (this.mergeJ < this.region.size()) {
					Slot source = this.region.get(this.mergeJ++);
					ItemStack sourceStack = source.getItem();
					if (ItemStack.isSameItemSameComponents(stack, sourceStack)
						&& source.mayPickup(this.minecraft.player)
						&& target.mayPlace(sourceStack)
						&& this.startSwap(source, target)) {
						return true;
					}
				}

				this.mergeI++;
				this.mergeJ = this.mergeI + 1;
			}

			return false;
		}

		private void buildSortedTarget() {
			List<ItemStack> items = new ArrayList<>();
			for (Slot slot : this.region) {
				if (!slot.getItem().isEmpty()) {
					items.add(slot.getItem().copy());
				}
			}
			items.sort(this.comparator);
			this.sorted = items;
			this.arrangeI = 0;
		}

		private boolean stepArrange() {
			if (this.sorted == null) {
				return false;
			}

			while (this.arrangeI < this.sorted.size()) {
				int i = this.arrangeI++;
				ItemStack wanted = this.sorted.get(i);
				Slot target = this.region.get(i);
				if (same(target.getItem(), wanted)) {
					continue;
				}

				Slot source = null;
				for (int j = i + 1; j < this.region.size(); j++) {
					if (same(this.region.get(j).getItem(), wanted)) {
						source = this.region.get(j);
						break;
					}
				}

				if (source == null
					|| !source.mayPickup(this.minecraft.player)
					|| !target.mayPlace(source.getItem())
					|| (!target.getItem().isEmpty() && (!target.mayPickup(this.minecraft.player) || !source.mayPlace(target.getItem())))) {
					continue;
				}

				if (this.startSwap(source, target)) {
					return true;
				}
			}

			return false;
		}

		private boolean startSwap(final Slot source, final Slot target) {
			if (isBundle(source.getItem()) || isBundle(target.getItem())) {
				int button = this.hotbarFor(source, target);
				if (button < 0) {
					return false;
				}
				this.pendingSource = source;
				this.pendingTarget = target;
				this.swapButton = button;
				this.swapStage = 1;
				return this.swap(source, button);
			}
			this.pendingSource = source;
			this.pendingTarget = target;
			this.swapStage = 1;
			this.doClick(source);
			return true;
		}

		/** A movable hotbar slot whose item can briefly sit in both slots; an empty one if there is any. */
		private int hotbarFor(final Slot source, final Slot target) {
			int fallback = -1;
			for (int button = 0; button < 9; button++) {
				if (SlotLocks.blocksMove(button)) {
					continue;
				}
				ItemStack parked = this.minecraft.player.getInventory().getItem(button);
				if (parked.isEmpty()) {
					return button;
				}
				if (fallback < 0 && source.mayPlace(parked) && target.mayPlace(parked)
					&& parked.getCount() <= Math.min(source.getMaxStackSize(parked), target.getMaxStackSize(parked))) {
					fallback = button;
				}
			}
			return fallback;
		}

		private boolean swap(final Slot slot, final int button) {
			this.clicks++;
			return ClickPacer.dispatch(Slots.menuIndex(this.menu, slot), button, ContainerInput.SWAP);
		}

		private void doClick(final Slot slot) {
			ClickPacer.dispatch(Slots.menuIndex(this.menu, slot), 0, ContainerInput.PICKUP);
			this.clicks++;
		}
	}

	/** Same item and same count, so two stacks of one item still end up in order (full stack first). */
	private static boolean same(final ItemStack stack, final ItemStack wanted) {
		return !stack.isEmpty() && stack.getCount() == wanted.getCount() && ItemStack.isSameItemSameComponents(stack, wanted);
	}

	private static Comparator<ItemStack> comparator(final Minecraft minecraft) {
		Comparator<ItemStack> byName = Comparator.comparing(stack -> stack.getHoverName().getString().toLowerCase(Locale.ROOT));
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
