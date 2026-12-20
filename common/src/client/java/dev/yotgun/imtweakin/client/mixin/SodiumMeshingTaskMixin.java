package dev.yotgun.imtweakin.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.yotgun.imtweakin.client.feature.cheat.Xray;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Xray with Sodium: Sodium builds chunk sections in its own meshing task instead of vanilla's
 * {@code SectionCompiler}, but walks the blocks the same way, so this does what {@code SectionCompilerMixin} does
 * there. Only applied when Sodium is installed, and nothing is required, so a Sodium update that moves things can't
 * crash the game (Xray just stops working with it).
 */
@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.chunk.compile.tasks.ChunkBuilderMeshingTask", remap = false)
abstract class SodiumMeshingTaskMixin {
	@WrapOperation(
		method = "execute",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;getRenderShape()Lnet/minecraft/world/level/block/RenderShape;"),
		require = 0
	)
	private RenderShape imtweakin$xrayShape(final BlockState state, final Operation<RenderShape> original) {
		return Xray.hides(state) ? RenderShape.INVISIBLE : original.call(state);
	}

	@WrapOperation(
		method = "execute",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;getFluidState()Lnet/minecraft/world/level/material/FluidState;"),
		require = 0
	)
	private FluidState imtweakin$xrayFluid(final BlockState state, final Operation<FluidState> original) {
		return Xray.hidesFluid(state) ? Fluids.EMPTY.defaultFluidState() : original.call(state);
	}

	@WrapOperation(
		method = "execute",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;hasBlockEntity()Z"),
		require = 0
	)
	private boolean imtweakin$xrayBlockEntity(final BlockState state, final Operation<Boolean> original) {
		return original.call(state) && !Xray.hides(state);
	}

	/** Nothing counts as solid, so Sodium's cave culling can't skip sections with shown blocks behind the ground. */
	@WrapOperation(
		method = "execute",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;isSolidRender()Z"),
		require = 0
	)
	private boolean imtweakin$xrayNoCulling(final BlockState state, final Operation<Boolean> original) {
		return original.call(state) && !Xray.active();
	}
}
