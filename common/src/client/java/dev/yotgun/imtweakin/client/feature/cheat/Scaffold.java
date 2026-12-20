package dev.yotgun.imtweakin.client.feature.cheat;

import dev.yotgun.imtweakin.client.config.Modules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Scaffold (from Meteor Client): places a block from the hotbar under your feet as you walk, so you can bridge
 * without looking down. It aims a little ahead (where you'll be next tick), clicks on a neighbouring block when
 * there is one and into the air otherwise. Tower places under you while you jump straight up and boosts the jump.
 * Safe Walk keeps you from walking off the edge before a block is down.
 */
public final class Scaffold {
	private static final int HOTBAR_SIZE = 9;
	private static final double JUMP = 0.42;
	/** Neighbours to click on, most natural first: the block below, then the sides. */
	private static final Direction[] SUPPORTS = {Direction.DOWN, Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST};

	private Scaffold() {
	}

	/** Whether Safe Walk should stop the player at edges for Scaffold. */
	public static boolean safeWalk() {
		return Modules.SCAFFOLD.enabled() && Modules.SCAFFOLD_SAFE_WALK.get();
	}

	public static void tick(final Minecraft minecraft) {
		LocalPlayer player = minecraft.player;
		ClientLevel level = minecraft.level;
		if (!Modules.SCAFFOLD.enabled() || player == null || level == null || minecraft.gameMode == null
			|| !dev.yotgun.imtweakin.client.feature.InventoryUse.canAct(minecraft) || player.isSpectator() || player.getAbilities().flying || player.isPassenger()) {
			return;
		}

		Vec3 motion = player.getDeltaMovement();
		BlockPos ahead = BlockPos.containing(player.getX() + motion.x, player.getY() - 0.5, player.getZ() + motion.z);
		BlockPos under = BlockPos.containing(player.getX(), player.getY() - 0.5, player.getZ());
		boolean placed = place(minecraft, player, level, under);
		if (!placed && !under.equals(ahead) && minecraft.gui.screen() == null && player == minecraft.player && level == minecraft.level) {
			placed |= place(minecraft, player, level, ahead);
		}

		Vec3 now = player.getDeltaMovement();
		boolean still = player.input.getMoveVector().lengthSquared() < 1.0E-4F;
		if (placed && Modules.SCAFFOLD_TOWER.get() && still && player.input.keyPresses.jump()) {
			player.setDeltaMovement(now.x, JUMP, now.z);
		}
	}

	/** Places a block at {@code pos} if it is empty; {@code true} if one was placed. */
	private static boolean place(final Minecraft minecraft, final LocalPlayer player, final ClientLevel level, final BlockPos pos) {
		if (!level.getBlockState(pos).canBeReplaced() || !level.isInWorldBounds(pos) || !level.getWorldBorder().isWithinBounds(pos)) {
			return false;
		}

		Inventory inventory = player.getInventory();
		int selected = inventory.getSelectedSlot();
		int slot = blockSlot(inventory, selected);
		if (slot < 0) {
			return false;
		}

		BlockHitResult hit = AirPlace.hit(pos, Direction.UP);
		for (Direction direction : SUPPORTS) {
			BlockPos neighbor = pos.relative(direction);
			var neighborState = level.getBlockState(neighbor);
			if (neighborState.isCollisionShapeFullBlock(level, neighbor)
				&& !neighborState.hasBlockEntity()
				&& !dev.yotgun.imtweakin.client.feature.survival.SurvivalOverlays.isInteractiveBlock(level, neighbor, neighborState)) {
				Direction face = direction.getOpposite();
				Vec3 location = Vec3.atCenterOf(neighbor).add(face.getStepX() * 0.5, face.getStepY() * 0.5, face.getStepZ() * 0.5);
				hit = new BlockHitResult(location, face, neighbor, false);
				break;
			}
		}

		inventory.setSelectedSlot(slot);
		try {
			BlockItem item = (BlockItem) inventory.getItem(slot).getItem();
			InteractionResult result = minecraft.gameMode.useItemOn(player, InteractionHand.MAIN_HAND, hit);
			if (result.consumesAction() && minecraft.gui.screen() == null && player == minecraft.player && level == minecraft.level
				&& level.getBlockState(pos).is(item.getBlock())) {
				player.swing(InteractionHand.MAIN_HAND, player.getMainHandItem().getInteractAnimation(), false);
				return true;
			}
			return false;
		} finally {
			if (Modules.SCAFFOLD_SWITCH_BACK.get() && inventory.getSelectedSlot() == slot) {
				inventory.setSelectedSlot(selected);
			}
		}
	}

	/** The hotbar slot with a full block to build with, the held one first; -1 if none. */
	private static int blockSlot(final Inventory inventory, final int selected) {
		if (buildable(inventory.getItem(selected))) {
			return selected;
		}

		for (int slot = 0; slot < HOTBAR_SIZE; slot++) {
			if (buildable(inventory.getItem(slot))) {
				return slot;
			}
		}

		return -1;
	}

	/** A block item whose block is a full cube to stand on (no slabs, torches, sand that falls through, ...). */
	private static boolean buildable(final ItemStack stack) {
		return stack.getItem() instanceof BlockItem item
			&& item.getBlock().defaultBlockState().isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO)
			&& !(item.getBlock() instanceof net.minecraft.world.level.block.FallingBlock);
	}
}
