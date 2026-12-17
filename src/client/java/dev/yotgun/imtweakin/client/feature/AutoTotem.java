package dev.yotgun.imtweakin.client.feature;

import dev.yotgun.imtweakin.client.config.Choices.AutoTotemMode;
import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.feature.inventory.SlotLocks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Auto Totem (part of Better Totem), after Meteor Client's AutoTotem: keeps a totem of undying in your offhand.
 * Always mode does it all the time; Smart mode only when you could die soon: low health (absorption counted),
 * gliding with an elytra, a fall that would hurt more than the health you have left, or end crystals nearby.
 *
 * <p>The totem is moved with the same click as pressing the offhand swap key (F) over it in the inventory, so it
 * works on servers. The item that was in the offhand goes where the totem was. Only while no other container is
 * open and nothing is on the cursor, never in creative, and locked slots are left alone.
 */
public final class AutoTotem {
	private static final int OFFHAND_SLOT = 45;
	/** The button number that means "swap with the offhand" in a swap click. */
	private static final int OFFHAND_BUTTON = 40;
	/** How far end crystals count as dangerous, in blocks. */
	private static final double CRYSTAL_RANGE = 12.0;
	/** How far down to look for the ground when working out fall damage. */
	private static final int FALL_SCAN = 64;

	private static int cooldown;

	private AutoTotem() {
	}

	public static void tick(final Minecraft minecraft) {
		if (cooldown > 0) {
			cooldown--;
		}

		LocalPlayer player = minecraft.player;
		if (!Modules.BETTER_TOTEM.enabled() || !Modules.AUTO_TOTEM.get() || player == null || minecraft.gameMode == null || cooldown > 0
			|| !player.isAlive() || player.isSpectator() || player.hasInfiniteMaterials()
			|| player.containerMenu != player.inventoryMenu || !player.inventoryMenu.getCarried().isEmpty()
			|| player.getOffhandItem().is(Items.TOTEM_OF_UNDYING) || !wanted(player)) {
			return;
		}

		InventoryMenu menu = player.inventoryMenu;
		if (!menu.getSlot(OFFHAND_SLOT).getItem().isEmpty() && SlotLocks.blocksMove(menu.getSlot(OFFHAND_SLOT))) {
			return;
		}

		int slot = findTotem(menu);
		if (slot >= 0) {
			minecraft.gameMode.handleContainerInput(menu.containerId, slot, OFFHAND_BUTTON, ContainerInput.SWAP, player);
			cooldown = Modules.AUTO_TOTEM_DELAY.getInt();
		}
	}

	/** Whether a totem should be in the offhand right now. */
	private static boolean wanted(final LocalPlayer player) {
		if (Modules.AUTO_TOTEM_MODE.is(AutoTotemMode.ALWAYS)) {
			return true;
		}

		if (Modules.AUTO_TOTEM_ELYTRA.get() && player.isFallFlying()) {
			return true;
		}

		if (Modules.AUTO_TOTEM_CRYSTALS.get()
			&& !player.level().getEntitiesOfClass(EndCrystal.class, player.getBoundingBox().inflate(CRYSTAL_RANGE)).isEmpty()) {
			return true;
		}

		float health = player.getHealth() + player.getAbsorptionAmount();
		if (Modules.AUTO_TOTEM_FALL.get()) {
			health -= fallDamage(player);
		}

		return health <= Modules.AUTO_TOTEM_HEALTH.getFloat() * 2.0F;
	}

	/**
	 * Roughly how much the current fall will hurt on landing: the distance fallen so far plus the distance to the
	 * ground, less the three blocks that are free. Armour and Feather Falling are ignored, so it errs on the safe
	 * side; landing in water or slow falling means no damage.
	 */
	private static float fallDamage(final LocalPlayer player) {
		if (player.onGround() || player.isInWater() || player.getAbilities().flying || player.isFallFlying()
			|| player.hasEffect(MobEffects.SLOW_FALLING) || player.getDeltaMovement().y >= 0.0) {
			return 0.0F;
		}

		Level level = player.level();
		BlockPos.MutableBlockPos pos = player.blockPosition().mutable();
		int bottom = Math.max(level.getMinY(), pos.getY() - FALL_SCAN);
		float drop = FALL_SCAN;
		for (int y = pos.getY(); y >= bottom; y--) {
			pos.setY(y);
			BlockState state = level.getBlockState(pos);
			if (!state.getFluidState().isEmpty()) {
				return 0.0F;
			}

			VoxelShape shape = state.getCollisionShape(level, pos);
			if (!shape.isEmpty()) {
				drop = (float) (player.getY() - (y + shape.max(Direction.Axis.Y)));
				break;
			}
		}

		return Math.max(0.0F, (float) player.fallDistance + drop - 3.0F);
	}

	/** An inventory slot holding a totem, the main inventory before the hotbar, or -1. */
	private static int findTotem(final InventoryMenu menu) {
		for (int slot = InventoryMenu.INV_SLOT_START; slot < InventoryMenu.USE_ROW_SLOT_END; slot++) {
			if (menu.getSlot(slot).getItem().is(Items.TOTEM_OF_UNDYING) && !SlotLocks.blocksMove(menu.getSlot(slot))) {
				return slot;
			}
		}

		return -1;
	}
}
