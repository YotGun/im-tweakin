package dev.yotgun.imtweakin.client.feature.misc;

import dev.yotgun.imtweakin.client.config.Modules;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Holder;
import net.minecraft.core.component.BlockTransformer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlockTransformers;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** No Axe Strip: right-clicking a log, copper or waxed block with an axe does nothing, so you don't strip it by accident. */
public final class NoAxeStrip {
	private NoAxeStrip() {
	}

	public static boolean blocks(final LocalPlayer player, final InteractionHand hand, final BlockHitResult hit) {
		if (!Modules.NO_AXE_STRIP.enabled() || Modules.NO_AXE_STRIP_SNEAK.get() && player.isShiftKeyDown()) {
			return false;
		}

		ItemStack stack = player.getItemInHand(hand);
		Holder<BlockTransformer> transformer = stack.get(DataComponents.BLOCK_TRANSFORMER);
		if (transformer == null || !transformer.is(BlockTransformers.AXE)) {
			return false;
		}

		Level level = player.level();
		// Never block opening interactive copper doors, trapdoors, fence gates, or chests when not sneaking.
		if (!player.isShiftKeyDown()) {
			BlockState state = level.getBlockState(hit.getBlockPos());
			Block block = state.getBlock();
			if (state.getMenuProvider(level, hit.getBlockPos()) != null
				|| block instanceof DoorBlock || block instanceof TrapDoorBlock || block instanceof FenceGateBlock) {
				return false;
			}
		}

		for (BlockTransformer.BlockTransformData data : transformer.value().transforms()) {
			if (!data.disallowedFaces().contains(hit.getDirection())
				&& data.blockStateProvider().value().getOptionalState(level, level.getRandom(), hit.getBlockPos()) != null) {
				return true;
			}
		}

		return false;
	}
}
