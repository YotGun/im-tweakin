package dev.yotgun.imtweakin.client.feature.inventory;

import dev.yotgun.imtweakin.client.config.Modules;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;

/**
 * Shared client-side packet & action pacer for Server Compatibility mode.
 *
 * <p>When {@link Modules#INTERFACE_SERVER_COMPAT} is off, container clicks run immediately at full singleplayer
 * speed. When it is on, bursts of container clicks (from sorting, hotbar row swaps, mouse tweaks, etc.) are
 * queued and drained at a steady server-friendly cadence, aborting cleanly if the container changes or closes.
 */
public final class ClickPacer {
	private static final Deque<Task> QUEUE = new ArrayDeque<>();
	private static int activeContainerId = Integer.MIN_VALUE;
	private static int cooldownTicks;

	private ClickPacer() {
	}

	/** Whether Server Compatibility mode is enabled. */
	public static boolean isServerCompat() {
		return Modules.INTERFACE_SERVER_COMPAT.get();
	}

	/** Delay in ticks between consecutive container clicks in Server Compatibility mode (0 when off). */
	public static int clickDelayTicks() {
		return isServerCompat() ? Math.max(1, Modules.INTERFACE_CLICK_DELAY.getInt()) : 0;
	}

	/**
	 * Whether a background inventory click (without an inventory screen open) is safe right now.
	 * In Server Compatibility mode, waits until the player isn't actively sprinting/moving horizontally or using an item,
	 * avoiding InventoryMove anticheat flags.
	 */
	public static boolean canBackgroundInventoryClick(final LocalPlayer player) {
		if (!isServerCompat()) {
			return true;
		}

		if (player.isUsingItem() || player.isSprinting()) {
			return false;
		}

		double horizontalSpeedSq = player.getDeltaMovement().horizontalDistanceSqr();
		return horizontalSpeedSq < 0.0025;
	}

	/**
	 * Submits a single container click. Executes immediately when Server Compatibility is off; queues it otherwise.
	 */
	public static void click(final Minecraft minecraft, final AbstractContainerMenu menu, final int slot, final int button, final ContainerInput input) {
		if (!isServerCompat()) {
			Slots.click(minecraft, menu, slot, button, input);
			return;
		}

		enqueue(menu.containerId, () -> {
			LocalPlayer player = minecraft.player;
			if (player == null || player.containerMenu.containerId != menu.containerId) {
				return false;
			}

			Slots.click(minecraft, player.containerMenu, slot, button, input);
			return true;
		});
	}

	/**
	 * Queues a multi-step container task whose {@code step} performs at most one click per invocation and returns
	 * {@code true} while more steps remain.
	 */
	public static void enqueueTask(final int containerId, final BooleanSupplier step) {
		if (!isServerCompat()) {
			int guard = 0;
			while (guard++ < 1500 && step.getAsBoolean()) {
				// Run immediately at singleplayer speed.
			}
			return;
		}

		if (activeContainerId != containerId) {
			QUEUE.clear();
			activeContainerId = containerId;
		}

		QUEUE.addLast(new Task(containerId, step, true));
	}

	/** Queues a single one-shot action bound to {@code containerId}. */
	public static void enqueue(final int containerId, final BooleanSupplier oneShot) {
		if (activeContainerId != containerId) {
			QUEUE.clear();
			activeContainerId = containerId;
		}

		QUEUE.addLast(new Task(containerId, oneShot, false));
	}

	public static boolean isBusy() {
		return !QUEUE.isEmpty();
	}

	public static void clear() {
		QUEUE.clear();
		activeContainerId = Integer.MIN_VALUE;
		cooldownTicks = 0;
	}

	public static void tick(final Minecraft minecraft) {
		if (QUEUE.isEmpty()) {
			if (cooldownTicks > 0) {
				cooldownTicks--;
			}
			return;
		}

		LocalPlayer player = minecraft.player;
		if (player == null || minecraft.gameMode == null) {
			clear();
			return;
		}

		int currentContainer = player.containerMenu.containerId;
		if (currentContainer != activeContainerId) {
			clear();
			return;
		}

		if (cooldownTicks > 0) {
			cooldownTicks--;
			return;
		}

		Task head = QUEUE.peekFirst();
		if (head == null) {
			return;
		}

		if (head.containerId != currentContainer) {
			clear();
			return;
		}

		if (head.repeating) {
			boolean more = head.action.getAsBoolean();
			if (!more) {
				QUEUE.pollFirst();
			}
		} else {
			QUEUE.pollFirst();
			head.action.getAsBoolean();
		}

		cooldownTicks = Math.max(0, clickDelayTicks() - 1);
	}

	private record Task(int containerId, BooleanSupplier action, boolean repeating) {
	}
}
