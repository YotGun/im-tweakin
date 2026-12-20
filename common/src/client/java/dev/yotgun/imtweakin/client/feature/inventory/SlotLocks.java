package dev.yotgun.imtweakin.client.feature.inventory;

import dev.yotgun.imtweakin.client.config.DataStore;
import dev.yotgun.imtweakin.client.config.Modules;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.AbstractCraftingMenu;
import net.minecraft.world.inventory.BeaconMenu;
import net.minecraft.world.inventory.CartographyTableMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.inventory.ItemCombinerMenu;
import net.minecraft.world.inventory.LoomMenu;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.StonecutterMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * #53 Item lock: an item in the player's inventory can be locked with a key while hovering it. A locked item
 * can't be dropped (Q in the world, Q in a screen, or clicked out of the inventory) and, optionally, can't be
 * moved at all.
 *
 * <p>The lock belongs to the item, not the slot: it follows the item when it is moved to another slot or carried
 * on the cursor. When the item leaves the inventory (you die, it is stored in a chest, the server takes it) the
 * lock is remembered and comes back when that same item is picked up again.
 *
 * <p>Everything is client-side: the server only ever sees the normal clicks that are let through.
 */
public final class SlotLocks {
	/** The cartography table's lock icon, so resource packs restyle it too. */
	private static final Identifier LOCK_SPRITE = Identifier.withDefaultNamespace("container/cartography_table/locked");
	private static final int SLOTS = 41;
	private static final int OFFHAND = 40;
	/** Items that left the inventory are remembered this long at most, so the list can't grow forever. */
	private static final int MAX_LOST = 64;

	/** The item each locked inventory slot holds, so the lock can follow it. {@code null} until the slot has loaded. */
	private static final Map<Integer, @Nullable Print> PRINTS = new HashMap<>();
	/**
	 * Locked items sitting in the open screen's own slots (a crafting grid, a chest, a furnace input), so the lock
	 * stays on while they are there and comes back with them.
	 */
	private static final Map<Slot, Print> FOREIGN = new HashMap<>();
	private static final Map<Slot, ItemStack> FOREIGN_PREVIOUS = new HashMap<>();
	/** Locked items that left the inventory; picking one of them up again locks it again. */
	private static final List<Lost> LOST = new ArrayList<>();
	private static final ItemStack[] PREVIOUS = new ItemStack[SLOTS];
	/** How long a stack that is on its way back (a closed crafting grid, the cursor when a screen closes) is waited for. */
	private static final int RETURN_TICKS = 100;
	/** The locked item on the cursor in a screen, if any. */
	private static @Nullable Print carried;
	private static ItemStack previousCursor = ItemStack.EMPTY;
	private static @Nullable Inventory watching;
	private static @Nullable AbstractContainerMenu watchingMenu;
	private static @Nullable String watchingWorld;
	private static long ticks;

	static {
		Arrays.fill(PREVIOUS, ItemStack.EMPTY);
	}

	private SlotLocks() {
	}

	/** Which item a lock is on: the item and all its data (name, enchantments, etc.), tolerating durability wear. */
	private record Print(Item item, ItemStack original, ItemStack normalized, boolean stackable) {
		static Print of(final ItemStack stack) {
			return new Print(stack.getItem(), stack.copyWithCount(1), normalize(stack), stack.isStackable());
		}

		private static ItemStack normalize(final ItemStack stack) {
			ItemStack copy = stack.copyWithCount(1);
			copy.remove(DataComponents.DAMAGE);
			return copy;
		}

		boolean exactly(final ItemStack stack) {
			return !stack.isEmpty() && ItemStack.isSameItemSameComponents(this.original, stack);
		}

		boolean sameItem(final ItemStack stack) {
			if (stack.isEmpty() || stack.getItem() != this.item) {
				return false;
			}
			return ItemStack.isSameItemSameComponents(this.normalized, normalize(stack));
		}
	}

	/** A locked item that left; it locks again when it comes back before {@code expires}. */
	private record Lost(Print print, long expires) {
	}

	public static boolean isLocked(final int inventorySlot) {
		return Modules.ITEM_LOCK.enabled() && DataStore.lockedSlots().contains(inventorySlot);
	}

	public static boolean isLocked(final @Nullable Slot slot) {
		if (slot == null || !Modules.ITEM_LOCK.enabled()) {
			return false;
		}

		return Slots.isPlayerSlot(slot) ? isLocked(Slots.inventoryIndex(slot)) : FOREIGN.containsKey(slot);
	}

	public static boolean blocksMove(final int inventorySlot) {
		return Modules.ITEM_LOCK_MOVE.get() && isLocked(inventorySlot);
	}

	public static boolean blocksMove(final @Nullable Slot slot) {
		return Modules.ITEM_LOCK_MOVE.get() && isLocked(slot);
	}

	/** Swapping mainhand and offhand with F in the world. */
	public static boolean blocksOffhandSwap(final @Nullable LocalPlayer player) {
		if (player == null || !Modules.ITEM_LOCK.enabled() || !Modules.ITEM_LOCK_MOVE.get()) {
			return false;
		}

		sync(player);
		return isLocked(player.getInventory().getSelectedSlot()) || isLocked(OFFHAND);
	}

	public static void clearSession() {
		watching = null;
		watchingMenu = null;
		watchingWorld = null;
		carried = null;
		previousCursor = ItemStack.EMPTY;
		PRINTS.clear();
		LOST.clear();
		FOREIGN.clear();
		FOREIGN_PREVIOUS.clear();
		Arrays.fill(PREVIOUS, ItemStack.EMPTY);
	}

	public static void toggle(final Minecraft minecraft, final Slot slot) {
		if (!Modules.ITEM_LOCK.enabled()) {
			return;
		}

		if (!Slots.isPlayerSlot(slot)) {
			// Only a locked item that was put here can be unlocked here; new locks start in the inventory.
			if (FOREIGN.remove(slot) == null) {
				return;
			}
		} else {
			int index = Slots.inventoryIndex(slot);
			if (DataStore.lockedSlots().remove(index)) {
				PRINTS.remove(index);
			} else if (slot.hasItem()) {
				lock(index, slot.getItem());
			} else {
				return; // nothing to lock
			}

			DataStore.save();
		}

		minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F, 1.0F));
	}

	private static void lock(final int index, final ItemStack stack) {
		DataStore.lockedSlots().add(index);
		PRINTS.put(index, Print.of(stack));
	}

	/** Dropping the selected hotbar item in the world (Q). */
	public static boolean blocksWorldDrop(final Inventory inventory) {
		if (!Modules.ITEM_LOCK_DROP.get() || !Modules.ITEM_LOCK.enabled()) {
			return false;
		}

		// The server may have just moved the item here (swap hands, a hotbar change) since the last tick.
		sync(Minecraft.getInstance().player);
		return isLocked(inventory.getSelectedSlot());
	}

	/** Whether a click in a container screen must be cancelled because it touches a locked item. */
	public static boolean blocksClick(final AbstractContainerMenu menu, final int slotId, final int button, final ContainerInput input) {
		if (!Modules.ITEM_LOCK.enabled()) {
			return false;
		}

		// Catch up first, so a lock that just moved (or an item the server just moved) is where it is now.
		sync(Minecraft.getInstance().player);

		Slot slot = slotId >= 0 && slotId < menu.slots.size() ? menu.getSlot(slotId) : null;
		boolean carriedLocked = carried != null && carried.sameItem(menu.getCarried());
		if (Modules.ITEM_LOCK_DROP.get()) {
			// Creative inventory trash slot: blocks destroying a locked carried item, or shift-clearing the inventory when anything is locked.
			if (slot != null && slot.getSection() == Slot.Section.DESTROY_ITEM) {
				if (carriedLocked || (input == ContainerInput.QUICK_MOVE && !DataStore.lockedSlots().isEmpty())) {
					return true;
				}
			}

			// Q over a locked slot, or clicking (or Q-ing) the carried locked item outside the window.
			if (input == ContainerInput.THROW && (slotId == -999 ? carriedLocked : isLocked(slot))) {
				return true;
			}

			// Only a plain click outside drops. A press and release that moved a little is a vanilla drag, whose
			// start and end are also sent as slot -999; it never drops anything, so it must go through.
			if (slotId == -999 && carriedLocked && input == ContainerInput.PICKUP) {
				return true;
			}
		}

		if (Modules.ITEM_LOCK_MOVE.get()) {
			switch (input) {
				case PICKUP, QUICK_MOVE, QUICK_CRAFT -> {
					if (isLocked(slot)) {
						return true;
					}
				}
				case PICKUP_ALL -> {
					if (isLocked(slot)) {
						return true;
					}
					ItemStack cursor = menu.getCarried();
					if (!cursor.isEmpty()) {
						for (Slot candidate : menu.slots) {
							if (isLocked(candidate) && ItemStack.isSameItemSameComponents(candidate.getItem(), cursor)) {
								return true;
							}
						}
					}
				}
				case SWAP -> {
					// The button is the hotbar slot (0–8) or 40 for the offhand.
					if (isLocked(slot) || isLocked(button)) {
						return true;
					}
				}
				default -> {
				}
			}
		}

		// Picking a locked stack (or half of it) up: the lock is on the cursor right away.
		if (input == ContainerInput.PICKUP && menu.getCarried().isEmpty() && isLocked(slot) && slot.hasItem()) {
			carried = Print.of(slot.getItem());
		}

		return false;
	}

	/**
	 * Closing the screen hands the cursor and crafting grid back to the inventory, and the server drops whatever
	 * doesn't fit. When a locked item wouldn't fit, the screen stays open instead.
	 */
	public static boolean blocksClose(final AbstractContainerMenu menu, final @Nullable LocalPlayer player) {
		if (player == null || !Modules.ITEM_LOCK.enabled() || !Modules.ITEM_LOCK_DROP.get() || player.isCreative()) {
			return false;
		}

		sync(player);

		// What comes back, in the order the server gives it back: the cursor, then the crafting grid.
		List<ItemStack> returning = new ArrayList<>();
		List<Boolean> lockedReturning = new ArrayList<>();
		ItemStack cursor = menu.getCarried();
		if (!cursor.isEmpty()) {
			returning.add(cursor);
			lockedReturning.add(carried != null && carried.sameItem(cursor));
		}

		if (returnsInputsOnClose(menu)) {
			for (Slot slot : foreignSlots(menu)) {
				if ((slot.getSection() == Slot.Section.INPUT || slot.getSection() == Slot.Section.SECOND_INPUT) && slot.hasItem()) {
					returning.add(slot.getItem());
					lockedReturning.add(FOREIGN.containsKey(slot));
				}
			}
		}

		if (!lockedReturning.contains(true)) {
			return false;
		}

		// Fill a copy of the main inventory the way the server does: top up matching stacks, then empty slots.
		Inventory inventory = player.getInventory();
		ItemStack[] space = new ItemStack[Inventory.INVENTORY_SIZE];
		for (int i = 0; i < space.length; i++) {
			space[i] = inventory.getItem(i).copy();
		}

		for (int k = 0; k < returning.size(); k++) {
			ItemStack stack = returning.get(k).copy();
			for (int i = 0; i < space.length && !stack.isEmpty(); i++) {
				if (ItemStack.isSameItemSameComponents(space[i], stack)) {
					int room = Math.max(0, space[i].getMaxStackSize() - space[i].getCount());
					int moved = Math.min(room, stack.getCount());
					space[i].grow(moved);
					stack.shrink(moved);
				}
			}

			for (int i = 0; i < space.length && !stack.isEmpty(); i++) {
				if (space[i].isEmpty()) {
					space[i] = stack.copy();
					stack = ItemStack.EMPTY;
				}
			}

			if (!stack.isEmpty() && lockedReturning.get(k)) {
				player.sendOverlayMessage(Component.translatable("imtweakin.item_lock.no_room").withStyle(ChatFormatting.RED));
				Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 0.6F, 0.5F));
				return true;
			}
		}

		return false;
	}

	private static boolean returnsInputsOnClose(final AbstractContainerMenu menu) {
		return menu instanceof AbstractCraftingMenu
			|| menu instanceof ItemCombinerMenu
			|| menu instanceof EnchantmentMenu
			|| menu instanceof LoomMenu
			|| menu instanceof StonecutterMenu
			|| menu instanceof CartographyTableMenu
			|| menu instanceof MerchantMenu
			|| menu instanceof BeaconMenu;
	}

	/** After a click was applied: the lock follows the item at once, so it can't be dropped from its new place. */
	public static void afterClick(final @Nullable Player player) {
		if (player instanceof LocalPlayer local) {
			sync(local);
		}
	}

	public static void tick(final Minecraft minecraft) {
		ticks++;
		sync(minecraft.player);
	}

	/**
	 * Follows locked items around, after every click and once a tick: a locked item that left its slot is
	 * looked for in the slots that gained it (in the inventory or in the open screen), then on the cursor; if
	 * it is nowhere it is remembered as lost. Splitting a locked stack keeps every part locked.
	 */
	private static void sync(final @Nullable LocalPlayer player) {
		if (player == null || !Modules.ITEM_LOCK.enabled()) {
			clearSession();
			return;
		}

		String currentWorld = DataStore.worldKey(Minecraft.getInstance());
		if (!Objects.equals(watchingWorld, currentWorld)) {
			clearSession();
			watchingWorld = currentWorld;
		}

		Inventory inventory = player.getInventory();
		AbstractContainerMenu menu = player.containerMenu;
		if (watching != inventory) {
			// A new world or a respawn: nothing has moved yet, just start watching.
			watching = inventory;
			watchingMenu = menu;
			carried = null;
			FOREIGN.clear();
			FOREIGN_PREVIOUS.clear();
			for (int i = 0; i < SLOTS; i++) {
				PREVIOUS[i] = inventory.getItem(i).copy();
				if (DataStore.lockedSlots().contains(i) && !PREVIOUS[i].isEmpty() && !PRINTS.containsKey(i)) {
					PRINTS.put(i, Print.of(PREVIOUS[i]));
				}
			}

			for (Slot slot : foreignSlots(menu)) {
				FOREIGN_PREVIOUS.put(slot, slot.getItem().copy());
			}

			previousCursor = menu.getCarried().copy();
			return;
		}

		if (menu != watchingMenu) {
			// The screen closed or another opened: what was locked in it comes back to the inventory soon.
			for (Print print : FOREIGN.values()) {
				lose(print, player, true);
			}

			FOREIGN.clear();
			FOREIGN_PREVIOUS.clear();
			watchingMenu = menu;
			for (Slot slot : foreignSlots(menu)) {
				FOREIGN_PREVIOUS.put(slot, slot.getItem().copy());
			}
		}

		// Every place an item can be: the inventory, then the open screen's own slots.
		List<Slot> foreign = foreignSlots(menu);
		int count = SLOTS + foreign.size();
		ItemStack[] now = new ItemStack[count];
		ItemStack[] before = new ItemStack[count];
		@Nullable Print[] locks = new Print[count];
		boolean[] locked = new boolean[count];
		for (int i = 0; i < SLOTS; i++) {
			now[i] = inventory.getItem(i);
			before[i] = PREVIOUS[i];
			locked[i] = DataStore.lockedSlots().contains(i);
			locks[i] = PRINTS.get(i);
		}

		for (int j = 0; j < foreign.size(); j++) {
			Slot slot = foreign.get(j);
			int i = SLOTS + j;
			now[i] = slot.getItem();
			before[i] = FOREIGN_PREVIOUS.getOrDefault(slot, ItemStack.EMPTY);
			locks[i] = FOREIGN.get(slot);
			locked[i] = locks[i] != null;
		}

		ItemStack cursor = menu.getCarried();
		boolean changedAnything = false;
		boolean[] grew = new boolean[count];
		boolean[] shrank = new boolean[count];
		boolean unlearned = false;
		for (int i = 0; i < count; i++) {
			if (locked[i] && locks[i] == null && !now[i].isEmpty()) {
				unlearned = true;
			}
			if (ItemStack.matches(before[i], now[i])) {
				continue;
			}

			changedAnything = true;
			boolean same = ItemStack.isSameItemSameComponents(before[i], now[i]);
			grew[i] = !now[i].isEmpty() && (!same || now[i].getCount() > before[i].getCount());
			shrank[i] = !before[i].isEmpty() && (!same || now[i].getCount() < before[i].getCount());
		}

		if (!changedAnything && !unlearned && ItemStack.matches(previousCursor, cursor) && LOST.isEmpty()) {
			return;
		}

		boolean saveNeeded = false;

		// 1. Locked items that left their place.
		List<Print> moved = new ArrayList<>();
		for (int i = 0; i < count; i++) {
			if (!locked[i]) {
				continue;
			}

			Print print = locks[i];
			if (print == null) {
				// Locked before this session: learn the item once the server has sent the inventory.
				if (!now[i].isEmpty()) {
					locks[i] = Print.of(now[i]);
				}

				continue;
			}

			if (print.sameItem(now[i])) {
				// Still here; it may have been used (damage) or renamed, so keep the print current.
				locks[i] = Print.of(now[i]);
				continue;
			}

			locked[i] = false;
			locks[i] = null;
			moved.add(print);
		}

		// 2. Part of a locked stack was picked up (right click): the part on the cursor is locked too.
		boolean cursorGrew = !cursor.isEmpty() && (previousCursor.isEmpty()
			|| !ItemStack.isSameItemSameComponents(previousCursor, cursor) || cursor.getCount() > previousCursor.getCount());
		if (carried == null && cursorGrew) {
			for (int i = 0; i < count; i++) {
				if (locked[i] && shrank[i] && locks[i] != null && locks[i].sameItem(cursor)) {
					carried = Print.of(cursor);
					break;
				}
			}
		}

		// 3. Where locked items went: every place that gained one of them (a whole stack, a split, a merge).
		List<Print> sources = new ArrayList<>(moved);
		Print held = carried;
		if (held != null) {
			sources.add(held);
		}

		boolean[] used = new boolean[sources.size()];
		for (int i = 0; i < count; i++) {
			if (locked[i] || !grew[i]) {
				continue;
			}

			int source = -1;
			for (int k = 0; k < sources.size(); k++) {
				if (sources.get(k).exactly(now[i])) {
					source = k;
					break;
				}

				if (source < 0 && sources.get(k).sameItem(now[i])) {
					source = k;
				}
			}

			if (source < 0) {
				// 4. A lost locked item came back.
				source = findLost(now[i]);
				if (source < 0) {
					continue;
				}
			} else {
				used[source] = true;
			}

			locked[i] = true;
			locks[i] = Print.of(now[i]);
		}

		// 5. What wasn't put anywhere is on the cursor, or has left.
		Print nextCarried = held != null && held.sameItem(cursor) ? held : null;
		for (int k = 0; k < moved.size(); k++) {
			Print print = moved.get(k);
			if (used[k]) {
				continue;
			}

			if (print.sameItem(cursor)) {
				nextCarried = print;
			} else {
				lose(print, player, false);
			}
		}

		if (held != null && nextCarried != held && !used[sources.size() - 1]) {
			// The cursor emptied without the item landing anywhere: the screen closed and the server is giving
			// it back, or it went where we can't see.
			lose(held, player, true);
		}

		carried = nextCarried;

		// Write everything back.
		for (int i = 0; i < SLOTS; i++) {
			boolean was = DataStore.lockedSlots().contains(i);
			if (locked[i]) {
				saveNeeded |= DataStore.lockedSlots().add(i);
				PRINTS.put(i, locks[i]);
			} else if (was) {
				DataStore.lockedSlots().remove(i);
				PRINTS.remove(i);
				saveNeeded = true;
			}

			if (!ItemStack.matches(PREVIOUS[i], now[i])) {
				PREVIOUS[i] = now[i].copy();
			}
		}

		for (int j = 0; j < foreign.size(); j++) {
			Slot slot = foreign.get(j);
			int i = SLOTS + j;
			if (locked[i] && locks[i] != null) {
				FOREIGN.put(slot, locks[i]);
			} else {
				FOREIGN.remove(slot);
			}

			if (!ItemStack.matches(before[i], now[i])) {
				FOREIGN_PREVIOUS.put(slot, now[i].copy());
			}
		}

		previousCursor = cursor.copy();
		LOST.removeIf(lost -> lost.expires() < ticks);
		if (saveNeeded) {
			DataStore.markDirty();
		}
	}

	/** Index of a lost item that matches {@code stack} (removed from the list), or -1. */
	private static int findLost(final ItemStack stack) {
		for (int j = 0; j < LOST.size(); j++) {
			Lost lost = LOST.get(j);
			if (lost.expires() >= ticks && lost.print().exactly(stack)) {
				LOST.remove(j);
				return j;
			}
		}

		return -1;
	}

	/** The open screen's own item slots that a locked item can be put in (not results, not the creative picker). */
	private static List<Slot> foreignSlots(final AbstractContainerMenu menu) {
		List<Slot> slots = new ArrayList<>();
		if (menu instanceof CreativeModeInventoryScreen.ItemPickerMenu) {
			return slots;
		}

		for (Slot slot : menu.slots) {
			if (!Slots.isPlayerSlot(slot) && switch (slot.getSection()) {
				case CONTAINER, INPUT, SECOND_INPUT, FUEL -> true;
				default -> false;
			}) {
				slots.add(slot);
			}
		}

		return slots;
	}

	/**
	 * Remembers a locked item that left. A stack of blocks or food that ran out was used up, not lost, so
	 * stackable items are only remembered when you died, or for a moment when they are on their way back.
	 */
	private static void lose(final Print print, final LocalPlayer player, final boolean returning) {
		long expires;
		if (!print.stackable() || player.isDeadOrDying()) {
			expires = Long.MAX_VALUE;
		} else if (returning) {
			expires = ticks + RETURN_TICKS;
		} else {
			return;
		}

		LOST.add(new Lost(print, expires));
		if (LOST.size() > MAX_LOST) {
			LOST.removeFirst();
		}
	}

	/** Draws the lock icon in the top left corner of every locked slot. */
	public static void extract(final GuiGraphicsExtractor graphics, final AbstractContainerMenu menu, final int left, final int top) {
		if (!Modules.ITEM_LOCK.enabled() || (DataStore.lockedSlots().isEmpty() && FOREIGN.isEmpty())) {
			return;
		}

		for (Slot slot : menu.slots) {
			if (slot.isActive() && slot.hasItem() && isLocked(slot)) {
				graphics.blitSprite(GuiPipeline.TEXTURED, LOCK_SPRITE, left + slot.x - 1, top + slot.y - 1, 5, 7);
			}
		}
	}

	/** Draws the lock icon on locked hotbar and offhand slots while playing. Positions match vanilla's hotbar. */
	public static void extractHotbar(final GuiGraphicsExtractor graphics, final LocalPlayer player) {
		if (!Modules.ITEM_LOCK.enabled() || DataStore.lockedSlots().isEmpty()) {
			return;
		}

		Inventory inventory = player.getInventory();
		int center = graphics.guiWidth() / 2;
		int y = graphics.guiHeight() - 16 - 3;
		for (int i = 0; i < 9; i++) {
			if (isLocked(i) && !inventory.getItem(i).isEmpty()) {
				graphics.blitSprite(GuiPipeline.TEXTURED, LOCK_SPRITE, center - 90 + i * 20 + 2 - 1, y - 1, 5, 7);
			}
		}

		if (isLocked(OFFHAND) && !player.getOffhandItem().isEmpty()) {
			int x = player.getMainArm().getOpposite() == HumanoidArm.LEFT ? center - 91 - 26 : center + 91 + 10;
			graphics.blitSprite(GuiPipeline.TEXTURED, LOCK_SPRITE, x - 1, y - 1, 5, 7);
		}
	}
}
