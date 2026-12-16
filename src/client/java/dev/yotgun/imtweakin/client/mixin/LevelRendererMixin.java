package dev.yotgun.imtweakin.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.yotgun.imtweakin.client.config.Modules;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.level.BlockOutlineRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * #65 Block outline: the colour and thickness of the outline around the block being looked at. The high
 * contrast outline (an accessibility option) is left alone.
 */
@Mixin(LevelRenderer.class)
abstract class LevelRendererMixin {
	@WrapOperation(
		method = "submitBlockOutline",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/LevelRenderer;submitHitOutline(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/rendertype/RenderType;Lnet/minecraft/client/renderer/state/level/BlockOutlineRenderState;IFZ)V"
		)
	)
	private void imtweakin$outline(
		final LevelRenderer renderer,
		final PoseStack poseStack,
		final SubmitNodeCollector collector,
		final RenderType renderType,
		final BlockOutlineRenderState state,
		final int color,
		final float width,
		final boolean afterTerrain,
		final Operation<Void> original
	) {
		if (Modules.BLOCK_OUTLINE.enabled() && !state.highContrast()) {
			original.call(
				renderer, poseStack, collector, renderType, state, Modules.BLOCK_OUTLINE_COLOR.get(),
				width * (float) Modules.BLOCK_OUTLINE_THICKNESS.get(), afterTerrain
			);
			return;
		}

		original.call(renderer, poseStack, collector, renderType, state, color, width, afterTerrain);
	}
}
