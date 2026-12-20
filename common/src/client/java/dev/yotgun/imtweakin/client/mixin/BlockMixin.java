package dev.yotgun.imtweakin.client.mixin;

import dev.yotgun.imtweakin.client.feature.cheat.Xray;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Xray: a shown block's faces next to hidden blocks are drawn, since nothing covers them any more. */
@Mixin(Block.class)
abstract class BlockMixin {
	@Inject(method = "shouldRenderFace", at = @At("HEAD"), cancellable = true)
	private static void imtweakin$xrayFaces(final BlockState state, final BlockState neighborState, final Direction direction, final CallbackInfoReturnable<Boolean> cir) {
		if (Xray.active() && Xray.hides(neighborState)) {
			cir.setReturnValue(true);
		}
	}
}
