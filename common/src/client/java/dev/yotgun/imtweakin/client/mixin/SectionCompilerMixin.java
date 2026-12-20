package dev.yotgun.imtweakin.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.yotgun.imtweakin.client.feature.cheat.Xray;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Xray: hidden blocks are left out when a chunk section is built, and nothing counts as solid so cave culling can't
 * skip sections with shown blocks behind the ground. A new compiler is made each time chunks are rebuilt, and with
 * Xray on it has ambient occlusion off, which would otherwise darken shown blocks surrounded by hidden ones.
 * {@code compile*} covers NeoForge, which overloads {@code compile} and moves the body into the new overload.
 */
@Mixin(SectionCompiler.class)
abstract class SectionCompilerMixin {
	@Shadow
	@Final
	@Mutable
	private boolean ambientOcclusion;

	@Inject(method = "<init>", at = @At("RETURN"))
	private void imtweakin$xrayNoAmbientOcclusion(final CallbackInfo ci) {
		if (Xray.active()) {
			this.ambientOcclusion = false;
		}
	}

	@ModifyExpressionValue(
		method = "compile*",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;isSolidRender()Z")
	)
	private boolean imtweakin$xrayNoCulling(final boolean solid) {
		return solid && !Xray.active();
	}

	@ModifyExpressionValue(
		method = "compile*",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;hasBlockEntity()Z")
	)
	private boolean imtweakin$xrayBlockEntity(final boolean hasBlockEntity, final @com.llamalad7.mixinextras.sugar.Local BlockState state) {
		return hasBlockEntity && !Xray.hides(state);
	}

	@ModifyExpressionValue(
		method = "compile*",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;getFluidState()Lnet/minecraft/world/level/material/FluidState;")
	)
	private FluidState imtweakin$xrayFluid(final FluidState fluid, final @com.llamalad7.mixinextras.sugar.Local BlockState state) {
		return Xray.hidesFluid(state) ? Fluids.EMPTY.defaultFluidState() : fluid;
	}

	@ModifyExpressionValue(
		method = "compile*",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;getRenderShape()Lnet/minecraft/world/level/block/RenderShape;")
	)
	private RenderShape imtweakin$xrayShape(final RenderShape shape, final @com.llamalad7.mixinextras.sugar.Local BlockState state) {
		return Xray.hides(state) ? RenderShape.INVISIBLE : shape;
	}
}
