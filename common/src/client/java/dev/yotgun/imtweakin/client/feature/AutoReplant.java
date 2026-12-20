package dev.yotgun.imtweakin.client.feature;

import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.feature.inventory.ClickPacer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * #77a: after you break a crop, plants the same crop again on the next tick, using the seed from your
 * inventory. Works with every crop that grows from a seed on farmland, nether wart and cocoa beans.
 */
public final class AutoReplant {
	/** Ticks to keep trying, for example while the server catches up. */
	private static final int RETRY_TICKS = 8;
	/** Vanilla survival block-interaction reach (4.5 blocks), avoiding reach AC flags. */
	private static final double MAX_DISTANCE_SQ = 4.5 * 4.5;

	private record Pending(BlockPos pos, BlockState state, Item seed, int ticksLeft) {
	}

	private static final List<Pending> PENDING = new ArrayList<>();
	private static int compatCooldown;
	private static Object owner, world;

	private AutoReplant() {
	}

	/** The local player just broke {@code state} at {@code pos}. */
	public static void broken(final Minecraft minecraft, final BlockPos pos, final BlockState state) {
		if (!Modules.AUTO_REPLANT.enabled() || minecraft.level == null || !replantable(state.getBlock())) {
			return;
		}

		if (Modules.AUTO_REPLANT_MATURE.get() && !mature(state)) {
			return;
		}

		ItemStack seed = state.getCloneItemStack(minecraft.level, pos, false);
		if (!seed.isEmpty()) {
			if (owner != minecraft.player || world != minecraft.level) {
				PENDING.clear();
				owner = minecraft.player;
				world = minecraft.level;
			}
			PENDING.add(new Pending(pos.immutable(), state, seed.getItem(), RETRY_TICKS));
		}
	}

	public static void tick(final Minecraft minecraft) {
		if (PENDING.isEmpty()) {
			owner = world = null;
			return;
		}

		ClientLevel level = minecraft.level;
		if (!InventoryUse.canAct(minecraft) || owner != minecraft.player || world != level || !Modules.AUTO_REPLANT.enabled()) {
			PENDING.clear();
			return;
		}

		if (compatCooldown > 0) {
			compatCooldown--;
			return;
		}

		int plantedThisTick = 0;
		for (int i = PENDING.size() - 1; i >= 0; i--) {
			Pending pending = PENDING.get(i);
			boolean alreadyFilled = !level.getBlockState(pending.pos()).isAir();
			boolean tooFar = minecraft.player.distanceToSqr(Vec3.atCenterOf(pending.pos())) > MAX_DISTANCE_SQ;
			boolean done = alreadyFilled || tooFar;
			if (!done) {
				if (ClickPacer.isServerCompat() && plantedThisTick >= 1) {
					continue;
				}
				done = plant(minecraft, pending);
				if (done) {
					plantedThisTick++;
				}
			}

			if (done || pending.ticksLeft() <= 1) {
				PENDING.remove(i);
			} else {
				PENDING.set(i, new Pending(pending.pos(), pending.state(), pending.seed(), pending.ticksLeft() - 1));
			}
		}

		if (plantedThisTick > 0 && ClickPacer.isServerCompat()) {
			compatCooldown = ClickPacer.clickDelayTicks();
		}
	}

	private static boolean plant(final Minecraft minecraft, final Pending pending) {
		if (!pending.state().canSurvive(minecraft.level, pending.pos())) {
			return true;
		}

		BlockHitResult target = target(pending);

		return InventoryUse.with(minecraft, stack -> stack.is(pending.seed()), hand -> {
			InteractionResult result = minecraft.gameMode.useItemOn(minecraft.player, hand, target);
			if (result instanceof InteractionResult.Success success && success.swingSource() == InteractionResult.SwingSource.PREDICTED) {
				minecraft.player.swing(hand, minecraft.player.getItemInHand(hand).getInteractAnimation(), false);
			}

			return result.consumesAction();
		});
	}

	/** The block face to click: the top of the soil, or the side of the jungle log for cocoa. */
	private static BlockHitResult target(final Pending pending) {
		if (pending.state().getBlock() instanceof CocoaBlock) {
			Direction facing = pending.state().getValue(CocoaBlock.FACING);
			BlockPos log = pending.pos().relative(facing);
			Direction face = facing.getOpposite();
			return new BlockHitResult(Vec3.atCenterOf(log).relative(face, 0.5), face, log, false);
		}

		BlockPos soil = pending.pos().below();
		return new BlockHitResult(Vec3.atCenterOf(soil).relative(Direction.UP, 0.5), Direction.UP, soil, false);
	}

	private static boolean replantable(final Block block) {
		return block instanceof CropBlock || block instanceof NetherWartBlock || block instanceof CocoaBlock;
	}

	private static boolean mature(final BlockState state) {
		if (state.getBlock() instanceof CropBlock crop) {
			return crop.isMaxAge(state);
		}

		for (Property<?> property : state.getProperties()) {
			if (property instanceof IntegerProperty age && property.getName().equals("age")) {
				return state.getValue(age) >= age.getPossibleValues().stream().mapToInt(Integer::intValue).max().orElse(0);
			}
		}

		return true;
	}
}
