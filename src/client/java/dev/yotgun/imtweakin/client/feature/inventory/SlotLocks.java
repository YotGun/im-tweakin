package dev.yotgun.imtweakin.client.feature.inventory;

import dev.yotgun.imtweakin.client.config.DataStore;
import dev.yotgun.imtweakin.client.config.Modules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import org.jspecify.annotations.Nullable;

/**
 * #53 Item &amp; slot lock: slots of the player's inventory can be locked with a key while hovering them.
 * Locked slots can't be dropped from (Q in the world or in a screen) and, optionally, can't be moved at all.
 * Locks belong to the inventory slot, not the item, and are kept between sessions.
 */
public final class SlotLocks {
	/** The cartography table's lock icon, so resource packs restyle it too. */
	private static final Identifier LOCK_SPRITE = Identifier.withDefaultNamespace("container/cartography_table/locked");

	/** Whether the item on the cursor came out of a locked slot (only possible when moving is allowed). */
	private static boolean carriedFromLocked;

	private SlotLocks() {
	}

	public static boolean isLocked(final int inventorySlot) {
		return Modules.ITEM_LOCK.enabled() && DataStore.lockedSlots().contains(inventorySlot);
	}

	public static boolean isLocked(final @Nullable Slot slot) {
		return slot != null && Slots.isPlayerSlot(slot) && isLocked(slot.getContainerSlot());
	}

	public static boolean blocksMove(final @Nullable Slot slot) {
		return Modules.ITEM_LOCK_MOVE.get() && isLocked(slot);
	}

	public static void toggle(final Minecraft minecraft, final Slot slot) {
		if (!Modules.ITEM_LOCK.enabled() || !Slots.isPlayerSlot(slot)) {
			return;
		}

		int index = slot.getContainerSlot();
		if (!DataStore.lockedSlots().remove(index)) {
			DataStore.lockedSlots().add(index);
		}

		DataStore.save();
		minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F, 1.0F));
	}

	/** Dropping the selected hotbar item in the world (Q). */
	public static boolean blocksWorldDrop(final Inventory inventory) {
		return Modules.ITEM_LOCK_DROP.get() && isLocked(inventory.getSelectedSlot());
	}

	/** Whether a click in a container screen must be cancelled because it touches a locked slot. */
	public static boolean blocksClick(final AbstractContainerMenu menu, final int slotId, final int button, final ContainerInput input) {
		if (!Modules.ITEM_LOCK.enabled()) {
			return false;
		}

		Slot slot = slotId >= 0 && slotId < menu.slots.size() ? menu.getSlot(slotId) : null;
		boolean carriedEmpty = menu.getCarried().isEmpty();
		if (input == ContainerInput.THROW) {
			boolean fromLocked = slotId == -999 ? carriedFromLocked && !carriedEmpty : isLocked(slot);
			if (Modules.ITEM_LOCK_DROP.get() && fromLocked) {
				return true;
			}
		}

		if (Modules.ITEM_LOCK_MOVE.get()) {
			switch (input) {
				case PICKUP, QUICK_MOVE, PICKUP_ALL, QUICK_CRAFT -> {
					if (isLocked(slot)) {
						return true;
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

		if (input == ContainerInput.PICKUP && carriedEmpty && slot != null) {
			carriedFromLocked = isLocked(slot);
		}

		return false;
	}

	/** Draws the lock icon in the top left corner of every locked slot. */
	public static void extract(final GuiGraphicsExtractor graphics, final AbstractContainerMenu menu, final int left, final int top) {
		if (!Modules.ITEM_LOCK.enabled() || DataStore.lockedSlots().isEmpty()) {
			return;
		}

		for (Slot slot : menu.slots) {
			if (slot.isActive() && isLocked(slot)) {
				graphics.blitSprite(GuiPipeline.TEXTURED, LOCK_SPRITE, left + slot.x - 1, top + slot.y - 1, 5, 7);
			}
		}
	}
}
