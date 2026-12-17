package dev.yotgun.imtweakin.client.feature.misc;

import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.feature.inventory.SlotLocks;
import dev.yotgun.imtweakin.client.mixin.FishingHookAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * Auto Replenish, Auto Tool, Auto Elytra, Auto Respawn, Anti AFK and Auto Fish. Every inventory change is a normal
 * slot click in the player's own inventory (the packets a player's clicks send), so they work on any server.
 */
public final class Automation {
	/** Inventory menu slot numbers: hotbar 36–44, main 9–35, chest armour 6, offhand 45. */
	private static final int CHEST_SLOT = 6;
	private static final int OFFHAND_SLOT = 45;

	private static final ItemStack[] lastHotbar = new ItemStack[10];
	private static int toolPreviousSlot = -1;
	private static int elytraSwappedFrom = -1;
	private static boolean jumpWasDown;
	/** Whether the player was off the ground at the end of the last tick, so a jump press is a second jump. */
	private static boolean airborneLastTick;
	private static @Nullable DeathScreen deathScreen;
	private static int deathTicks;
	private static int afkTicks;
	private static int afkSneakTicks;
	private static boolean afkRotateBack;
	private static int fishCooldown;
	private static int recastTicks = -1;

	private Automation() {
	}

	public static void tick(final Minecraft minecraft) {
		autoRespawn(minecraft);
		LocalPlayer player = minecraft.player;
		if (player == null || minecraft.gameMode == null) {
			toolPreviousSlot = -1;
			elytraSwappedFrom = -1;
			return;
		}

		autoToolSwitchBack(minecraft, player);
		if (minecraft.gui.screen() == null && player.isAlive()) {
			replenish(minecraft, player);
			autoElytra(minecraft, player);
			antiAfk(minecraft, player);
			autoFish(minecraft, player);
		} else {
			remember(player);
		}

		jumpWasDown = minecraft.options.keyJump.isDown();
	}

	// --- Auto Replenish ----------------------------------------------------------------------------------

	private static void replenish(final Minecraft minecraft, final LocalPlayer player) {
		Inventory inventory = player.getInventory();
		if (!Modules.AUTO_REPLENISH.enabled() || player.hasInfiniteMaterials()) {
			remember(player);
			return;
		}

		int threshold = (int) Modules.AUTO_REPLENISH_THRESHOLD.get();
		for (int i = 0; i < 10; i++) {
			if (i == 9 && !Modules.AUTO_REPLENISH_OFFHAND.get()) {
				continue;
			}

			ItemStack before = lastHotbar[i];
			ItemStack now = i == 9 ? player.getOffhandItem() : inventory.getItem(i);
			if (before == null || before.isEmpty()) {
				continue;
			}

			boolean stackable = before.isStackable();
			boolean empty = now.isEmpty();
			boolean low = !empty && ItemStack.isSameItemSameComponents(before, now) && stackable && now.getCount() < threshold && now.getCount() < before.getCount();
			if (!(empty && (stackable || Modules.AUTO_REPLENISH_UNSTACKABLE.get())) && !low) {
				continue;
			}

			int menuSlot = i == 9 ? OFFHAND_SLOT : InventoryMenu.USE_ROW_SLOT_START + i;
			if (SlotLocks.blocksMove(player.inventoryMenu.getSlot(menuSlot))) {
				continue;
			}

			int source = findInMain(player, before);
			if (source < 0) {
				continue;
			}

			if (empty) {
				// Swap the whole stack in: button 0–8 is a hotbar slot, 40 the offhand.
				minecraft.gameMode.handleContainerInput(player.inventoryMenu.containerId, source, i == 9 ? 40 : i, ContainerInput.SWAP, player);
			} else {
				// Top up: pick up the spare stack, drop it on the low one, and put back anything that didn't fit.
				click(minecraft, player, source);
				click(minecraft, player, menuSlot);
				if (!player.inventoryMenu.getCarried().isEmpty()) {
					click(minecraft, player, source);
				}
			}

			// One refill per tick is plenty, and keeps the clicks in order. Only this slot is remembered again;
			// the others keep their old contents, so a second slot that ran out is refilled next tick.
			lastHotbar[i] = (i == 9 ? player.getOffhandItem() : inventory.getItem(i)).copy();
			return;
		}

		remember(player);
	}

	private static void remember(final LocalPlayer player) {
		for (int i = 0; i < 9; i++) {
			lastHotbar[i] = player.getInventory().getItem(i).copy();
		}

		lastHotbar[9] = player.getOffhandItem().copy();
	}

	/** A main inventory (not hotbar) slot holding the same item, as an inventory menu slot number, or -1. */
	private static int findInMain(final LocalPlayer player, final ItemStack like) {
		for (int slot = InventoryMenu.INV_SLOT_START; slot < InventoryMenu.INV_SLOT_END; slot++) {
			ItemStack stack = player.inventoryMenu.getSlot(slot).getItem();
			if (!stack.isEmpty() && ItemStack.isSameItemSameComponents(stack, like) && !SlotLocks.blocksMove(player.inventoryMenu.getSlot(slot))) {
				return slot;
			}
		}

		return -1;
	}

	private static void click(final Minecraft minecraft, final LocalPlayer player, final int slot) {
		minecraft.gameMode.handleContainerInput(player.inventoryMenu.containerId, slot, 0, ContainerInput.PICKUP, player);
	}

	// --- Auto Tool ---------------------------------------------------------------------------------------

	/** Called just before the player starts breaking a block. */
	public static void startBreaking(final Minecraft minecraft, final BlockPos pos) {
		LocalPlayer player = minecraft.player;
		if (!Modules.AUTO_TOOL.enabled() || player == null || minecraft.level == null || player.hasInfiniteMaterials()
			|| Modules.AUTO_TOOL_SNEAK.get() && player.isShiftKeyDown()) {
			return;
		}

		BlockState state = minecraft.level.getBlockState(pos);
		if (state.getDestroySpeed(minecraft.level, pos) == 0.0F) {
			return;
		}

		Inventory inventory = player.getInventory();
		int current = inventory.getSelectedSlot();
		int best = current;
		float bestScore = score(inventory.getItem(current), state);
		for (int i = 0; i < 9; i++) {
			float score = score(inventory.getItem(i), state);
			if (score > bestScore) {
				best = i;
				bestScore = score;
			}
		}

		if (best != current) {
			if (toolPreviousSlot < 0) {
				toolPreviousSlot = current;
			}

			inventory.setSelectedSlot(best);
		}
	}

	private static float score(final ItemStack stack, final BlockState state) {
		// Never pick a tool that is about to break, or one Tool Protection would stop you using.
		if (stack.isDamageableItem()) {
			int left = stack.getMaxDamage() - stack.getDamageValue();
			int protect = Modules.TOOL_PROTECTION.enabled()
				? Math.min(Modules.TOOL_PROTECTION_THRESHOLD.getInt(), Math.max(1, stack.getMaxDamage() / 4))
				: 1;
			if (left <= protect) {
				return -1.0F;
			}
		}

		float speed = stack.getDestroySpeed(state);
		// A tool that gets the drops beats a faster one that doesn't (like a pickaxe on iron ore).
		if (state.requiresCorrectToolForDrops() && stack.isCorrectToolForDrops(state)) {
			speed += 1000.0F;
		}

		return speed;
	}

	private static void autoToolSwitchBack(final Minecraft minecraft, final LocalPlayer player) {
		if (toolPreviousSlot < 0) {
			return;
		}

		if (!Modules.AUTO_TOOL.enabled() || !Modules.AUTO_TOOL_SWITCH_BACK.get()) {
			toolPreviousSlot = -1;
			return;
		}

		if (!minecraft.options.keyAttack.isDown() && !minecraft.gameMode.isDestroying()) {
			player.getInventory().setSelectedSlot(toolPreviousSlot);
			toolPreviousSlot = -1;
		}
	}

	// --- Auto Elytra -------------------------------------------------------------------------------------

	private static void autoElytra(final Minecraft minecraft, final LocalPlayer player) {
		boolean airborne = airborneLastTick;
		airborneLastTick = !player.onGround();
		if (!Modules.AUTO_ELYTRA.enabled()) {
			elytraSwappedFrom = -1;
			return;
		}

		// This runs after the player's tick, so on the tick a jump from the ground is pressed the player is already
		// in the air. Only a press while the player was already in the air (the second jump) counts, like vanilla.
		boolean jumpPressed = minecraft.options.keyJump.isDown() && !jumpWasDown && airborne;
		ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
		if (jumpPressed && !player.onGround() && !player.isFallFlying() && !player.isInLiquid() && !player.onClimbable()
			&& !player.getAbilities().flying && !player.isPassenger() && !LivingEntity.canGlideUsing(chest, EquipmentSlot.CHEST)) {
			int elytra = findElytra(player);
			if (elytra >= 0) {
				swapWithChest(minecraft, player, elytra);
				// Swapping back puts the chestplate (or nothing) back where the elytra came from.
				elytraSwappedFrom = elytra;
				if (player.tryToStartFallFlying()) {
					player.connection.send(new ServerboundPlayerCommandPacket(player, ServerboundPlayerCommandPacket.Action.START_FALL_FLYING));
				}
			}

			return;
		}

		if (elytraSwappedFrom >= 0 && (player.onGround() || player.isInLiquid()) && !player.isFallFlying()) {
			if (Modules.AUTO_ELYTRA_SWAP_BACK.get() && chest.has(DataComponents.GLIDER)) {
				swapWithChest(minecraft, player, elytraSwappedFrom);
			}

			elytraSwappedFrom = -1;
		}
	}

	/** An inventory menu slot holding a usable elytra, or -1. */
	private static int findElytra(final LocalPlayer player) {
		for (int slot = InventoryMenu.INV_SLOT_START; slot < InventoryMenu.USE_ROW_SLOT_END; slot++) {
			ItemStack stack = player.inventoryMenu.getSlot(slot).getItem();
			if (LivingEntity.canGlideUsing(stack, EquipmentSlot.CHEST) && !SlotLocks.blocksMove(player.inventoryMenu.getSlot(slot))) {
				return slot;
			}
		}

		return -1;
	}

	private static void swapWithChest(final Minecraft minecraft, final LocalPlayer player, final int slot) {
		if (slot >= InventoryMenu.USE_ROW_SLOT_START) {
			minecraft.gameMode.handleContainerInput(player.inventoryMenu.containerId, CHEST_SLOT, slot - InventoryMenu.USE_ROW_SLOT_START, ContainerInput.SWAP, player);
		} else {
			click(minecraft, player, slot);
			click(minecraft, player, CHEST_SLOT);
			click(minecraft, player, slot);
		}
	}

	// --- Auto Respawn ------------------------------------------------------------------------------------

	private static void autoRespawn(final Minecraft minecraft) {
		if (!(minecraft.gui.screen() instanceof DeathScreen screen) || !Modules.AUTO_RESPAWN.enabled() || minecraft.player == null) {
			deathScreen = null;
			return;
		}

		if (screen != deathScreen) {
			deathScreen = screen;
			deathTicks = 0;
		}

		// Hardcore has no respawning, only spectating; leave that choice to the player.
		if (minecraft.level != null && minecraft.level.getLevelData().isHardcore()) {
			return;
		}

		if (deathTicks++ == (int) Math.round(Modules.AUTO_RESPAWN_DELAY.get() * 20.0)) {
			minecraft.player.respawn();
		}
	}

	// --- Anti AFK ----------------------------------------------------------------------------------------

	private static void antiAfk(final Minecraft minecraft, final LocalPlayer player) {
		if (afkSneakTicks > 0 && --afkSneakTicks == 0) {
			minecraft.options.keyShift.setDown(false);
		}

		if (!Modules.ANTI_AFK.enabled()) {
			afkTicks = 0;
			return;
		}

		if (++afkTicks < (int) (Modules.ANTI_AFK_INTERVAL.get() * 20.0)) {
			return;
		}

		afkTicks = 0;
		if (Modules.ANTI_AFK_JUMP.get() && player.onGround()) {
			player.jumpFromGround();
		}

		if (Modules.ANTI_AFK_ROTATE.get()) {
			player.setYRot(player.getYRot() + (afkRotateBack ? -15.0F : 15.0F));
			afkRotateBack = !afkRotateBack;
		}

		if (Modules.ANTI_AFK_SNEAK.get()) {
			minecraft.options.keyShift.setDown(true);
			afkSneakTicks = 5;
		}
	}

	// --- Auto Fish ---------------------------------------------------------------------------------------

	private static void autoFish(final Minecraft minecraft, final LocalPlayer player) {
		if (!Modules.AUTO_FISH.enabled()) {
			recastTicks = -1;
			return;
		}

		if (fishCooldown > 0) {
			fishCooldown--;
		}

		InteractionHand hand = player.getMainHandItem().getItem() instanceof FishingRodItem
			? InteractionHand.MAIN_HAND
			: player.getOffhandItem().getItem() instanceof FishingRodItem ? InteractionHand.OFF_HAND : null;
		if (hand == null) {
			recastTicks = -1;
			return;
		}

		if (player.fishing != null && ((FishingHookAccessor) player.fishing).imtweakin$biting() && fishCooldown == 0) {
			minecraft.gameMode.useItem(player, hand);
			fishCooldown = 10;
			recastTicks = Modules.AUTO_FISH_RECAST.get() ? (int) Math.round(Modules.AUTO_FISH_DELAY.get() * 20.0) : -1;
			return;
		}

		if (recastTicks > 0) {
			recastTicks--;
		} else if (recastTicks == 0) {
			recastTicks = -1;
			if (player.fishing == null) {
				minecraft.gameMode.useItem(player, hand);
				fishCooldown = 10;
			}
		}
	}
}
