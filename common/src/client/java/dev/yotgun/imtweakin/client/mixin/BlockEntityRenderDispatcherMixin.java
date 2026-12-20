package dev.yotgun.imtweakin.client.mixin;

import dev.yotgun.imtweakin.client.feature.render.NoRender;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** No Render: block entity extras (beacon beams, the enchanting book, sign text, spawner mobs) that are hidden. */
@Mixin(BlockEntityRenderDispatcher.class)
abstract class BlockEntityRenderDispatcherMixin {
	@Inject(method = "tryExtractRenderState", at = @At("HEAD"), cancellable = true)
	private void imtweakin$noRender(final BlockEntity blockEntity, final float partialTicks, final ModelFeatureRenderer.CrumblingOverlay breakProgress,
		final boolean isGloballyRendered, final CallbackInfoReturnable<Object> cir) {
		if (NoRender.hides(blockEntity)) {
			cir.setReturnValue(null);
		}
	}
}
