package dev.yotgun.imtweakin.client.feature.misc;

import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.feature.inventory.ClickPacer;
import dev.yotgun.imtweakin.client.feature.inventory.SlotLocks;
import dev.yotgun.imtweakin.client.feature.survival.ToolProtection;
import dev.yotgun.imtweakin.client.mixin.FishingHookAccessor;
import java.util.Arrays;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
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
	private static @Nullable ClientLevel lastLevel;
	private static int manualActionSuppressTicks;
	private static int toolPreviousSlot = -1;
	private static int toolSelectedSlot = -1;
	private static int elytraSwappedFrom = -1;
	private static @Nullable ItemStack swappedChestplate;
	/**
	 * Ticks left to wait for the server before giving up on a glide after equipping the elytra. NeoForge servers decide
	 * gliding from an attribute they only update in the player's next server tick, and the client only learns it from
	 * the attribute sync that follows, so there the glide can only start a ping later. Vanilla servers allow it at once.
	 */
	private static int glideWaitTicks;
	private static final int GLIDE_WAIT_TICKS = 40;
	private static boolean jumpWasDown;
	/** Whether the player was off the ground at the end of the last tick, so a jump press is a second jump. */
	private static boolean airborneLastTick;
	private static @Nullable DeathScreen deathScreen;
	private static int deathTicks;
	private static int afkTicks;
	private static int afkSneakTicks;
	private static boolean afkHoldingSneak;
	private static boolean afkRotateBack;
	private static double lastAfkX = Double.NaN;
	private static double lastAfkZ = Double.NaN;
	private static float lastAfkYaw = Float.NaN;
	private static float lastAfkPitch = Float.NaN;
	private static LocalPlayer lastPlayer;
	private static Object watchedHook;
	private static InteractionHand rodHand;
	private static int fishCooldown;
	private static int fishReactTicks = -1;
	private static int recastTicks = -1;

	private Automation() {
	}

	/** Suppresses Auto Replenish briefly after an intentional Q drop or F offhand swap. */
	public static void onManualDropOrSwap() {
		manualActionSuppressTicks = 3;
	}

	public static void tick(final Minecraft minecraft) {
		autoRespawn(minecraft);
		LocalPlayer player = minecraft.player;
		ClientLevel level = minecraft.level;
		if (player == null || minecraft.gameMode == null || level == null) {
			resetSession(minecraft);
			return;
		}

		if (level != lastLevel || player != lastPlayer) {
			resetSession(minecraft);
			lastLevel = level;
			lastPlayer = player;
		}

		if (manualActionSuppressTicks > 0) {
			manualActionSuppressTicks--;
		}

		autoToolSwitchBack(minecraft, player);
		if (minecraft.gui.screen() == null && player.isAlive() && !dev.yotgun.imtweakin.client.feature.CameraControl.freecam()) {
			replenish(minecraft, player);
			autoElytra(minecraft, player);
			antiAfk(minecraft, player);
			autoFish(minecraft, player);
		} else {
			airborneLastTick = false;
			fishReactTicks = recastTicks = -1;
			watchedHook = null;
			remember(player);
			releaseAfkSneak(minecraft);
		}

		jumpWasDown = minecraft.options.keyJump.isDown();
	}

	private static void resetSession(final Minecraft minecraft) {
		lastLevel = null;
		lastPlayer = null;
		watchedHook = null;
		rodHand = null;
		airborneLastTick = jumpWasDown = afkRotateBack = false;
		fishCooldown = manualActionSuppressTicks = 0;
		Arrays.fill(lastHotbar, null);
		toolPreviousSlot = -1;
		toolSelectedSlot = -1;
		elytraSwappedFrom = -1;
		swappedChestplate = null;
		glideWaitTicks = 0;
		afkTicks = 0;
		lastAfkX = Double.NaN;
		fishReactTicks = -1;
		recastTicks = -1;
		releaseAfkSneak(minecraft);
	}

	private static void releaseAfkSneak(final Minecraft minecraft) {
		if (afkHoldingSneak) {
			afkHoldingSneak = false;
			afkSneakTicks = 0;
		}
	}

	// --- Auto Replenish ----------------------------------------------------------------------------------

	private static void replenish(final Minecraft minecraft, final LocalPlayer player) {
		Inventory inventory = player.getInventory();
		if (!Modules.AUTO_REPLENISH.enabled() || player.hasInfiniteMaterials()) {
			remember(player);
			return;
		}

		if (manualActionSuppressTicks > 0) {
			remember(player);
			return;
		}

		if (!ClickPacer.canBackgroundInventoryClick(player)) {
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
				ClickPacer.batch(minecraft, player.inventoryMenu, Modules.AUTO_REPLENISH, java.util.List.of(
					new ClickPacer.Click(source, i == 9 ? 40 : i, ContainerInput.SWAP)));
			} else {
				// Top up: pick up the spare stack, drop it on the low one, and put back anything that didn't fit.
				ClickPacer.transfer(minecraft, player.inventoryMenu, Modules.AUTO_REPLENISH, source, menuSlot, 0);
			}

			// One refill per tick is plenty, and keeps the clicks in order. Only this slot is remembered again;
			// the others keep their old contents, so a second slot that ran out is refilled next tick.
			lastHotbar[i] = (i == 9 ? player.getOffhandItem() : inventory.getItem(i)).copy();
			return;
		}

		remember(player);
	}

	private static void remember(final LocalPlayer player) {
		if (!Modules.AUTO_REPLENISH.enabled() || player.hasInfiniteMaterials()) {
			if (lastHotbar[0] != null) {
				Arrays.fill(lastHotbar, null);
			}
			return;
		}
		for (int i = 0; i < 9; i++) {
			lastHotbar[i] = player.getInventory().getItem(i).copy();
		}

		lastHotbar[9] = player.getOffhandItem().copy();
	}

	/**
	 * A main inventory (not hotbar) slot holding a matching replacement item, as an inventory menu slot number, or -1.
	 * For damageable unstackable items (tools/weapons), matches ignoring durability damage so a broken tool can be
	 * replaced with a fresh one.
	 */
	private static int findInMain(final LocalPlayer player, final ItemStack like) {
		boolean ignoreDamage = !like.isStackable() && like.isDamageableItem();
		ItemStack normalizedLike = ignoreDamage ? stripDamage(like) : like;

		for (int slot = InventoryMenu.INV_SLOT_START; slot < InventoryMenu.INV_SLOT_END; slot++) {
			ItemStack stack = player.inventoryMenu.getSlot(slot).getItem();
			if (stack.isEmpty() || SlotLocks.blocksMove(player.inventoryMenu.getSlot(slot))) {
				continue;
			}

			if (ignoreDamage) {
				if (stack.getItem() != like.getItem() || ToolProtection.isProtectedStack(stack)) {
					continue;
				}
				if (ItemStack.isSameItemSameComponents(stripDamage(stack), normalizedLike)) {
					return slot;
				}

			} else if (ItemStack.isSameItemSameComponents(stack, like)) {
				return slot;
			}
		}

		return -1;
	}

	private static ItemStack stripDamage(final ItemStack stack) {
		ItemStack copy = stack.copyWithCount(1);
		copy.remove(DataComponents.DAMAGE);
		return copy;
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

		Holder<Enchantment> efficiency = minecraft.level.registryAccess()
			.lookup(Registries.ENCHANTMENT)
			.flatMap(lookup -> lookup.get(Enchantments.EFFICIENCY))
			.orElse(null);

		Inventory inventory = player.getInventory();
		int current = inventory.getSelectedSlot();
		int best = current;
		float bestScore = score(inventory.getItem(current), state, efficiency);
		for (int i = 0; i < 9; i++) {
			float score = score(inventory.getItem(i), state, efficiency);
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
			toolSelectedSlot = best;
		}
	}

	private static float score(final ItemStack stack, final BlockState state, final @Nullable Holder<Enchantment> efficiency) {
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
		if (speed > 1.0F && efficiency != null) {
			int level = EnchantmentHelper.getItemEnchantmentLevel(efficiency, stack);
			if (level > 0) {
				speed += (float) (level * level + 1);
			}
		}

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
			toolSelectedSlot = -1;
			return;
		}

		// Respect manual hotbar switches made by the player while mining.
		if (toolSelectedSlot >= 0 && player.getInventory().getSelectedSlot() != toolSelectedSlot) {
			toolPreviousSlot = -1;
			toolSelectedSlot = -1;
			return;
		}

		if (!minecraft.options.keyAttack.isDown() && !minecraft.gameMode.isDestroying()) {
			player.getInventory().setSelectedSlot(toolPreviousSlot);
			toolPreviousSlot = -1;
			toolSelectedSlot = -1;
		}
	}

	// --- Auto Elytra -------------------------------------------------------------------------------------

	private static void autoElytra(final Minecraft minecraft, final LocalPlayer player) {
		boolean airborne = airborneLastTick;
		airborneLastTick = !player.onGround();
		if (!Modules.AUTO_ELYTRA.enabled()) {
			elytraSwappedFrom = -1;
			swappedChestplate = null;
			glideWaitTicks = 0;
			return;
		}

		// This runs after the player's tick, so on the tick a jump from the ground is pressed the player is already
		// in the air. Only a press while the player was already in the air (the second jump) counts, like vanilla.
		// The glide starts in the same tick as the swap where the server allows it, otherwise as soon as it does.
		// Never burst clicks in paced mode.
		if (ClickPacer.isServerCompat()) {
			elytraSwappedFrom = -1;
			swappedChestplate = null;
			glideWaitTicks = 0;
			return;
		}
		if (!ClickPacer.canBackgroundInventoryClick(player)) {
			return;
		}
		ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
		if (glideWaitTicks > 0) {
			if (player.isFallFlying()) {
				glideWaitTicks = 0;
			} else if (!player.onGround() && !player.isInLiquid() && LivingEntity.canGlideUsing(chest, EquipmentSlot.CHEST)) {
				if (startGlide(player)) {
					glideWaitTicks = 0;
				} else if (--glideWaitTicks == 0) {
					// The server never allowed it: put the chestplate back like a failed start would.
					swapBack(minecraft, player);
				}
				return;
			} else {
				// Landed (or the elytra is gone) before the glide could start: fall through to the usual swap back.
				glideWaitTicks = 0;
			}
		}

		boolean jumpPressed = minecraft.options.keyJump.isDown() && !jumpWasDown && airborne;
		if (jumpPressed && !player.onGround() && !player.isFallFlying() && !player.isInLiquid() && !player.onClimbable()
			&& !player.getAbilities().flying && !player.isPassenger() && !player.hasEffect(MobEffects.LEVITATION)
			&& !LivingEntity.canGlideUsing(chest, EquipmentSlot.CHEST)
			&& !SlotLocks.blocksMove(player.inventoryMenu.getSlot(CHEST_SLOT))) {
			int elytra = findElytra(player);
			if (elytra >= 0) {
				ItemStack previousChest = chest.copy();
				swapWithChest(minecraft, player, elytra);
				if (!LivingEntity.canGlideUsing(player.getItemBySlot(EquipmentSlot.CHEST), EquipmentSlot.CHEST)) {
					return;
				}
				elytraSwappedFrom = elytra;
				swappedChestplate = previousChest;
				if (!startGlide(player)) {
					// Wait for the server to see the elytra (NeoForge); swaps back if it never does.
					glideWaitTicks = GLIDE_WAIT_TICKS;
				}
			}

			return;
		}

		if (elytraSwappedFrom >= 0 && (player.onGround() || player.isInLiquid()) && !player.isFallFlying()) {
			if (Modules.AUTO_ELYTRA_SWAP_BACK.get() && chest.has(DataComponents.GLIDER)
				&& !SlotLocks.blocksMove(player.inventoryMenu.getSlot(CHEST_SLOT))) {
				int targetSlot = findSwappedChestplateSlot(player);
				if (targetSlot >= 0) {
					swapWithChest(minecraft, player, targetSlot);
				}
			}

			elytraSwappedFrom = -1;
			swappedChestplate = null;
		}
	}

	/** Starts gliding on the client and tells the server, like vanilla's own jump in the air. */
	private static boolean startGlide(final LocalPlayer player) {
		if (!player.tryToStartFallFlying()) {
			return false;
		}
		player.connection.send(new ServerboundPlayerCommandPacket(player, ServerboundPlayerCommandPacket.Action.START_FALL_FLYING));
		return true;
	}

	/** Puts the chestplate back after a glide that never started, whatever the Swap Back setting says. */
	private static void swapBack(final Minecraft minecraft, final LocalPlayer player) {
		if (!SlotLocks.blocksMove(player.inventoryMenu.getSlot(CHEST_SLOT))) {
			int targetSlot = findSwappedChestplateSlot(player);
			if (targetSlot >= 0) {
				swapWithChest(minecraft, player, targetSlot);
			}
		}

		elytraSwappedFrom = -1;
		swappedChestplate = null;
	}

	/** Finds where the swapped-out chestplate currently sits, preventing slot-drift corruption if inventory changed mid-flight. */
	private static int findSwappedChestplateSlot(final LocalPlayer player) {
		ItemStack wanted = swappedChestplate;
		if (wanted == null || wanted.isEmpty()) {
			// Chest slot was originally empty: only swap back into the original slot if it is still empty.
			if (elytraSwappedFrom >= InventoryMenu.INV_SLOT_START && elytraSwappedFrom < InventoryMenu.USE_ROW_SLOT_END
				&& player.inventoryMenu.getSlot(elytraSwappedFrom).getItem().isEmpty()
				&& !SlotLocks.blocksMove(player.inventoryMenu.getSlot(elytraSwappedFrom))) {
				return elytraSwappedFrom;
			}
			for (int slot = InventoryMenu.INV_SLOT_START; slot < InventoryMenu.USE_ROW_SLOT_END; slot++) {
				if (player.inventoryMenu.getSlot(slot).getItem().isEmpty() && !SlotLocks.blocksMove(player.inventoryMenu.getSlot(slot))) {
					return slot;
				}
			}
			return -1;
		}

		// Prefer the original slot if it still holds the exact chestplate.
		if (elytraSwappedFrom >= InventoryMenu.INV_SLOT_START && elytraSwappedFrom < InventoryMenu.USE_ROW_SLOT_END) {
			ItemStack candidate = player.inventoryMenu.getSlot(elytraSwappedFrom).getItem();
			if (ItemStack.isSameItemSameComponents(candidate, wanted) && !SlotLocks.blocksMove(player.inventoryMenu.getSlot(elytraSwappedFrom))) {
				return elytraSwappedFrom;
			}
		}

		// Otherwise search the inventory for where the chestplate moved.
		for (int slot = InventoryMenu.INV_SLOT_START; slot < InventoryMenu.USE_ROW_SLOT_END; slot++) {
			ItemStack candidate = player.inventoryMenu.getSlot(slot).getItem();
			if (ItemStack.isSameItemSameComponents(candidate, wanted) && !SlotLocks.blocksMove(player.inventoryMenu.getSlot(slot))) {
				return slot;
			}
		}

		return -1;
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
			ClickPacer.batch(minecraft, player.inventoryMenu, Modules.AUTO_ELYTRA, java.util.List.of(
				new ClickPacer.Click(CHEST_SLOT, slot - InventoryMenu.USE_ROW_SLOT_START, ContainerInput.SWAP)));
		} else {
			boolean empty = player.inventoryMenu.getSlot(slot).getItem().isEmpty();
			ClickPacer.transfer(minecraft, player.inventoryMenu, Modules.AUTO_ELYTRA, empty ? CHEST_SLOT : slot, empty ? slot : CHEST_SLOT, 0);
		}
	}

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

	public static boolean syntheticSneak() {
		return afkHoldingSneak && Modules.ANTI_AFK.enabled();
	}

	private static void antiAfk(final Minecraft minecraft, final LocalPlayer player) {
		if (afkSneakTicks > 0 && --afkSneakTicks == 0) {
			releaseAfkSneak(minecraft);
		}

		if (!Modules.ANTI_AFK.enabled()) {
			afkTicks = 0;
			releaseAfkSneak(minecraft);
			return;
		}

		// Detect real player activity: movement, look changes, or active input keys reset the idle timer.
		boolean playerInput = minecraft.options.keyUp.isDown()
			|| minecraft.options.keyDown.isDown()
			|| minecraft.options.keyLeft.isDown()
			|| minecraft.options.keyRight.isDown()
			|| minecraft.options.keyJump.isDown()
			|| minecraft.options.keyAttack.isDown()
			|| minecraft.options.keyUse.isDown()
			|| (minecraft.options.keyShift.isDown() && !afkHoldingSneak);

		boolean movedOrTurned = !Double.isNaN(lastAfkX)
			&& (Math.abs(player.getX() - lastAfkX) > 0.05
				|| Math.abs(player.getZ() - lastAfkZ) > 0.05
				|| Math.abs(player.getYRot() - lastAfkYaw) > 0.5F
				|| Math.abs(player.getXRot() - lastAfkPitch) > 0.5F);

		lastAfkX = player.getX();
		lastAfkZ = player.getZ();
		lastAfkYaw = player.getYRot();
		lastAfkPitch = player.getXRot();

		if (playerInput || movedOrTurned) {
			afkTicks = 0;
			return;
		}

		int intervalTicks = (int) (Modules.ANTI_AFK_INTERVAL.get() * 20.0);
		if (ClickPacer.isServerCompat()) {
			// Slight variance so intervals aren't mechanically identical.
			intervalTicks = Math.max(40, intervalTicks);
		}

		if (++afkTicks < intervalTicks) {
			return;
		}

		afkTicks = 0;
		if (Modules.ANTI_AFK_JUMP.get() && player.onGround()) {
			player.jumpFromGround();
		}

		if (Modules.ANTI_AFK_ROTATE.get()) {
			// Quantize rotation delta to vanilla mouse sensitivity GCD so anticheats don't flag non-GCD snaps.
			double sens = minecraft.options.sensitivity().get() * 0.6 + 0.2;
			float gcd = (float) (sens * sens * sens * 8.0 * 0.15);
			float rawDelta = (float) (ThreadLocalRandom.current().nextDouble(4.0, 12.0) * (afkRotateBack ? -1.0 : 1.0));
			float quantized = gcd > 1.0E-5F ? Math.round(rawDelta / gcd) * gcd : rawDelta;
			player.setYRot(player.getYRot() + quantized);
			lastAfkYaw = player.getYRot();
			afkRotateBack = !afkRotateBack;
		}

		if (Modules.ANTI_AFK_SNEAK.get() && !minecraft.options.keyShift.isDown()) {
			afkHoldingSneak = true;
			afkSneakTicks = 5;
		}
	}

	// --- Auto Fish ---------------------------------------------------------------------------------------

	private static void autoFish(final Minecraft minecraft, final LocalPlayer player) {
		if (!Modules.AUTO_FISH.enabled() || !dev.yotgun.imtweakin.client.feature.InventoryUse.canAct(minecraft)) {
			recastTicks = -1;
			fishReactTicks = -1;
			return;
		}

		if (fishCooldown > 0) {
			fishCooldown--;
		}

		InteractionHand hand = player.getMainHandItem().getItem() instanceof FishingRodItem
			? InteractionHand.MAIN_HAND
			: player.getOffhandItem().getItem() instanceof FishingRodItem ? InteractionHand.OFF_HAND : null;
		if (hand != rodHand || player.fishing != watchedHook) {
			fishReactTicks = -1;
			if (hand != rodHand || player.fishing != null) {
				recastTicks = -1;
			}
			watchedHook = player.fishing;
			rodHand = hand;
		}
		if (hand == null) {
			recastTicks = -1;
			fishReactTicks = -1;
			return;
		}

		if (player.fishing != null && ((FishingHookAccessor) player.fishing).imtweakin$biting() && fishCooldown == 0 && fishReactTicks < 0) {
			// Human-like reaction delay (longer in Server Compatibility mode) instead of 0-tick instant reeling.
			fishReactTicks = ClickPacer.isServerCompat()
				? ThreadLocalRandom.current().nextInt(3, 8)
				: ThreadLocalRandom.current().nextInt(1, 3);
		}

		if (fishReactTicks > 0) {
			fishReactTicks--;
			return;
		} else if (fishReactTicks == 0) {
			fishReactTicks = -1;
			if (player.fishing != null && ((FishingHookAccessor) player.fishing).imtweakin$biting() && !ToolProtection.blocks(minecraft, player, hand)) {
				minecraft.gameMode.useItem(player, hand);
				player.swing(hand, player.getItemInHand(hand).getInteractAnimation(), false);
				fishCooldown = 10;
				int baseRecast = (int) Math.round(Modules.AUTO_FISH_DELAY.get() * 20.0);
				int jitter = ClickPacer.isServerCompat() ? ThreadLocalRandom.current().nextInt(0, 6) : 0;
				recastTicks = Modules.AUTO_FISH_RECAST.get() ? baseRecast + jitter : -1;
			}
			return;
		}

		if (recastTicks > 0) {
			recastTicks--;
		} else if (recastTicks == 0) {
			recastTicks = -1;
			if (player.fishing == null && !ToolProtection.blocks(minecraft, player, hand)) {
				minecraft.gameMode.useItem(player, hand);
				player.swing(hand, player.getItemInHand(hand).getInteractAnimation(), false);
				fishCooldown = 10;
			}
		}
	}
}
