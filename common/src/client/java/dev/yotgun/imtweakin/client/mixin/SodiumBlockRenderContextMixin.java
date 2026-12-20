package dev.yotgun.imtweakin.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.yotgun.imtweakin.client.feature.cheat.Xray;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Xray with Sodium, block faces and shading (see {@code SodiumMeshingTaskMixin}). Sodium culls faces itself instead
 * of asking {@code Block.shouldRenderFace}, so a hidden neighbour is shown to it as air, the same way Wurst's Xray
 * hooks Sodium's face culling. Lighting needs nothing extra: Sodium reads it through the same vanilla method
 * {@code LightCoordsUtilMixin} makes fully bright.
 */
@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.model.AbstractBlockRenderContext", remap = false)
abstract class SodiumBlockRenderContextMixin {
	@WrapOperation(
		method = "shouldDrawSide",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/block/BlockAndTintGetter;getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;"),
		require = 0
	)
	private BlockState imtweakin$xrayFaces(final BlockAndTintGetter level, final BlockPos pos, final Operation<BlockState> original) {
		BlockState neighbor = original.call(level, pos);
		return Xray.active() && Xray.hides(neighbor) ? Blocks.AIR.defaultBlockState() : neighbor;
	}

	/** Ambient occlusion would darken shown blocks surrounded by hidden ones. */
	@ModifyExpressionValue(
		method = "prepareAoInfo",
		at = @At(value = "INVOKE", target = "Lnet/caffeinemc/mods/sodium/client/world/LevelSlice;useAmbientOcclusion()Z"),
		require = 0
	)
	private boolean imtweakin$xrayNoAmbientOcclusion(final boolean ambientOcclusion) {
		return ambientOcclusion && !Xray.active();
	}
}
