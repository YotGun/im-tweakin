package dev.yotgun.imtweakin.client.feature.inventory;

import dev.yotgun.imtweakin.client.config.Module;
import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.feature.CameraControl;
import java.util.List;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** One exclusive operation. A local prediction is a precondition for the next click, never a server acknowledgement. */
public final class ClickPacer {
	private static ClickPacer active;
	private static int cooldown;
	private static boolean sending;

	private final Minecraft client;
	private final LocalPlayer player;
	private final Object level, screen, connection;
	private final AbstractContainerMenu menu;
	private final Module owner;
	private final BooleanSupplier step;
	private final int delay;
	private final ItemStack[] expected;
	private final boolean[] locked;
	private ItemStack cursor;
	private Slot source;
	private int clicks;
	private boolean diverged;

	private ClickPacer(Minecraft client, AbstractContainerMenu menu, Module owner, BooleanSupplier step) {
		this.client = client;
		this.player = client.player;
		this.connection = player.connection;
		this.level = client.level;
		this.screen = client.gui.screen();
		this.menu = menu;
		this.owner = owner;
		this.step = step;
		this.delay = clickDelayTicks();
		this.expected = new ItemStack[menu.slots.size()];
		this.locked = new boolean[expected.length];
		for (int i = 0; i < expected.length; i++) {
			locked[i] = blocked(menu.getSlot(i));
		}
		snapshot();
	}

	public static boolean isServerCompat() {
		return Modules.INTERFACE_SERVER_COMPAT.get();
	}

	public static int clickDelayTicks() {
		return isServerCompat() ? Math.max(1, Modules.INTERFACE_CLICK_DELAY.getInt()) : 0;
	}

	public static boolean canBackgroundInventoryClick(LocalPlayer player) {
		return !isBusy() && Minecraft.getInstance().gui.screen() == null
			&& player.containerMenu == player.inventoryMenu && player.inventoryMenu.getCarried().isEmpty()
			&& player.isAlive() && !player.isSpectator() && !CameraControl.freecam()
			&& (!isServerCompat() || cooldown == 0 && !player.isUsingItem() && !player.isSprinting()
				&& player.getDeltaMovement().horizontalDistanceSqr() < 0.0025);
	}

	private boolean blocked(Slot slot) {
		return owner == Modules.INVENTORY_SORT ? SlotLocks.isLocked(slot) : SlotLocks.blocksMove(slot);
	}

	private void snapshot() {
		cursor = menu.getCarried().copy();
		for (int i = 0; i < expected.length; i++) {
			ItemStack live = menu.getSlot(i).getItem();
			if (expected[i] == null || !ItemStack.matches(expected[i], live)) {
				expected[i] = live.copy();
			}
		}
	}

	private boolean sameContext() {
		return client.player == player && client.level == level && player.connection == connection && client.gameMode != null
			&& player.containerMenu == menu && client.gui.screen() == screen && player.isAlive() && !player.isSpectator()
			&& menu.slots.size() == expected.length && (screen == null || Slots.supported(screen));
	}

	private boolean valid() {
		if (owner == Modules.BETTER_TOTEM && !Modules.AUTO_TOTEM.get()) {
			return false;
		}
		if (screen == null && delay > 0 && (player.isUsingItem() || player.isSprinting()
			|| player.getDeltaMovement().horizontalDistanceSqr() >= 0.0025)) {
			return false;
		}
		if (!sameContext() || !owner.enabled() || delay != clickDelayTicks() || CameraControl.freecam()
			|| !ItemStack.matches(cursor, menu.getCarried())) {
			return false;
		}
		for (int i = 0; i < expected.length; i++) {
			Slot slot = menu.getSlot(i);
			if (locked[i] != blocked(slot) || !ItemStack.matches(expected[i], slot.getItem())) {
				return false;
			}
		}
		return true;
	}

	public static boolean start(Minecraft client, AbstractContainerMenu menu, Module owner, BooleanSupplier step) {
		if (active != null || client.player == null || !owner.enabled() || !menu.getCarried().isEmpty()) {
			return false;
		}
		ClickPacer task = new ClickPacer(client, menu, owner, step);
		if (!task.valid()) {
			return false;
		}
		active = task;
		if (task.delay == 0) {
			while (active == task) {
				task.advance();
			}
		}
		return true;
	}

	public record Click(int slot, int button, ContainerInput input) {}

	public static boolean batch(Minecraft client, AbstractContainerMenu menu, Module owner, List<Click> clicks) {
		var iterator = clicks.iterator();
		return !clicks.isEmpty() && start(client, menu, owner, () -> {
			Click click = iterator.next();
			return dispatch(click.slot, click.button, click.input) && iterator.hasNext();
		});
	}

	public static void transfer(Minecraft client, AbstractContainerMenu menu, Module owner, int from, int to, int button) {
		batch(client, menu, owner, List.of(new Click(from, 0, ContainerInput.PICKUP),
			new Click(to, button, ContainerInput.PICKUP), new Click(from, 0, ContainerInput.PICKUP)));
	}

	static boolean dispatch(int index, int button, ContainerInput input) {
		ClickPacer task = active;
		if (task == null || !task.valid() || index < 0 || index >= task.expected.length) {
			return false;
		}
		Slot slot = task.menu.getSlot(index);
		ItemStack held = task.cursor;
		if (!slot.isActive() || task.blocked(slot) || slot.hasItem() && !slot.mayPickup(task.player)) {
			return false;
		}
		if (input == ContainerInput.PICKUP) {
			if (!Slots.ordinary(slot.getItem()) || !Slots.ordinary(held)
				|| !held.isEmpty() && !slot.mayPlace(held)) {
				return false;
			}
			if (held.isEmpty()) {
				// A completed transfer with no remainder must not pick the original slot up again.
				if (task.source == slot || !slot.hasItem()) {
					return false;
				}
				task.source = slot;
			}
			ItemStack previous = task.expected[index];
			ItemStack nextCursor;
			ItemStack nextSlot;
			if (held.isEmpty() || !previous.isEmpty() && !ItemStack.isSameItemSameComponents(previous, held)) {
				if (!held.isEmpty() && held.getCount() > slot.getMaxStackSize(held)) {
					return false;
				}
				nextCursor = previous;
				nextSlot = held;
			} else {
				int amount = Math.min(button == 0 ? held.getCount() : 1, slot.getMaxStackSize(held) - previous.getCount());
				if (amount <= 0) {
					return false;
				}
				nextCursor = held.copyWithCount(held.getCount() - amount);
				nextSlot = held.copyWithCount(previous.getCount() + amount);
			}
			task.send(index, button, input);
			task.diverged = !ItemStack.matches(nextCursor, task.menu.getCarried()) || !ItemStack.matches(nextSlot, slot.getItem());
			return !task.diverged;
		} else if (input == ContainerInput.SWAP) {
			ItemStack incoming = task.player.getInventory().getItem(button).copy();
			if (SlotLocks.blocksMove(button) || !incoming.isEmpty()
				&& (!slot.mayPlace(incoming) || incoming.getCount() > slot.getMaxStackSize(incoming))) {
				return false;
			}
			task.send(index, button, input);
			task.diverged = !ItemStack.matches(incoming, slot.getItem())
				|| !ItemStack.matches(task.expected[index], task.player.getInventory().getItem(button));
			return !task.diverged;
		}
		task.send(index, button, input);
		return true;
	}

	private void send(int index, int button, ContainerInput input) {
		try {
			sending = true;
			Slots.click(client, menu, index, button, input);
			clicks++;
			cooldown = delay;
		} finally {
			sending = false;
		}
	}

	private void advance() {
		if (!valid() || clicks >= 1500) {
			cancel();
			return;
		}
		int before = clicks;
		try {
			boolean more = step.getAsBoolean();
			if (active != this) {
				return;
			}
			if (diverged) {
				active = null;
				player.sendOverlayMessage(Component.translatable("imtweakin.inventory.changed"));
				return;
			}
			if (clicks != before) {
				snapshot();
				if (cursor.isEmpty()) {
					source = null;
				}
			}
			if (!more || clicks == before) {
				cancel();
			}
		} catch (RuntimeException | Error failure) {
			clear();
			throw failure;
		}
	}

	public static void manualInput() {
		if (!sending) {
			cancel();
		}
	}

	public static void disabled(Module owner) {
		if (active != null && active.owner == owner) {
			cancel();
		}
	}

	public static void cancel() {
		ClickPacer task = active;
		active = null;
		if (task == null || task.cursor.isEmpty() || task.client.player != task.player) {
			return;
		}
		Slot slot = task.source;
		int index = slot != null ? Slots.menuIndex(task.menu, slot) : -1;
		if (task.sameContext() && index >= 0 && slot.isActive()
			&& !slot.hasItem() && !task.blocked(slot) && slot.mayPlace(task.cursor)
			&& slot.getMaxStackSize(task.cursor) >= task.cursor.getCount()
			&& ItemStack.matches(task.cursor, task.menu.getCarried()) && Slots.ordinary(task.cursor)) {
			task.send(index, 0, ContainerInput.PICKUP);
		}
		if (!task.menu.getCarried().isEmpty()) {
			task.player.sendOverlayMessage(Component.translatable("imtweakin.inventory.recover"));
		}
	}

	public static boolean isBusy() {
		return active != null;
	}

	public static void clear() {
		active = null;
		cooldown = 0;
	}

	public static void tick(Minecraft client) {
		if (cooldown > 0) {
			cooldown--;
		}
		if (active != null && cooldown == 0) {
			active.advance();
		}
	}
}
