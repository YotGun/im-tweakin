package dev.yotgun.imtweakin.neoforge.mixin;

import dev.yotgun.imtweakin.client.feature.render.NoRender;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * No Render on NeoForge: block entities are extracted through NeoForge's frustum-aware {@code tryExtractRenderState},
 * not the vanilla overload the shared mixin hooks, so hidden block entity extras are skipped here too.
 */
@Mixin(BlockEntityRenderDispatcher.class)
abstract class BlockEntityRenderDispatcherMixin {
	@Inject(
		method = "tryExtractRenderState(Lnet/minecraft/world/level/block/entity/BlockEntity;FLnet/minecraft/client/renderer/feature/ModelFeatureRenderer$CrumblingOverlay;ZLnet/minecraft/client/renderer/culling/Frustum;)Lnet/minecraft/client/renderer/blockentity/state/BlockEntityRenderState;",
		at = @At("HEAD"), cancellable = true
	)
	private void imtweakin$noRender(final BlockEntity blockEntity, final float partialTicks, final ModelFeatureRenderer.CrumblingOverlay breakProgress,
		final boolean isGloballyRendered, final Frustum frustum, final CallbackInfoReturnable<Object> cir) {
		if (NoRender.hides(blockEntity)) {
			cir.setReturnValue(null);
		}
	}
}
