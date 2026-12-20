package dev.yotgun.imtweakin.neoforge.mixin;

import dev.yotgun.imtweakin.client.feature.cheat.Xray;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Xray on NeoForge: the renderer calls NeoForge's level-aware {@code shouldRenderFace} overload, not the vanilla one
 * the shared {@code BlockMixin} hooks, so the same rule goes here: faces next to hidden blocks are drawn.
 */
@Mixin(Block.class)
abstract class BlockMixin {
	@Inject(
		method = "shouldRenderFace(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/Direction;)Z",
		at = @At("HEAD"), cancellable = true
	)
	private static void imtweakin$xrayFaces(final BlockGetter level, final BlockPos pos, final BlockState state, final BlockState neighborState,
		final Direction direction, final CallbackInfoReturnable<Boolean> cir) {
		if (Xray.active() && Xray.hides(neighborState)) {
			cir.setReturnValue(true);
		}
	}
}
