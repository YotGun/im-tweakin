package dev.yotgun.imtweakin.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.feature.survival.PlacementGhost;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.level.BlockOutlineRenderState;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * #65 Block outline: the colour and thickness of the outline around the block being looked at. The high
 * contrast outline (an accessibility option) is left alone.
 */
@Mixin(LevelRenderer.class)
abstract class LevelRendererMixin {
	/** Placement Preview: the see-through block, drawn with the other world features. */
	@Inject(
		method = "submitFeatures",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/LevelRenderer;submitTransientBlocks(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/LevelRenderState;)V", shift = At.Shift.AFTER)
	)
	private void imtweakin$placementGhost(final LevelRenderState levelRenderState, final SubmitNodeCollector collector, final boolean renderOutline, final CallbackInfo ci) {
		PlacementGhost.submit(collector, levelRenderState.cameraRenderState.pos);
	}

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
				renderer, poseStack, collector, renderType, state, imtweakin$outlineColor(),
				width * (float) Modules.BLOCK_OUTLINE_THICKNESS.get(), afterTerrain
			);
			return;
		}

		original.call(renderer, poseStack, collector, renderType, state, color, width, afterTerrain);
	}

	/** The chosen colour, or with RGB on a hue that goes round the rainbow (once every 3 seconds at 1x) at the chosen opacity. */
	@Unique
	private static int imtweakin$outlineColor() {
		int color = Modules.BLOCK_OUTLINE_COLOR.get();
		if (!Modules.BLOCK_OUTLINE_RGB.get()) {
			return color;
		}

		float hue = (float) ((Util.getMillis() * Modules.BLOCK_OUTLINE_RGB_SPEED.get() / 3000.0) % 1.0);
		return ARGB.color(Math.max(ARGB.alpha(color), 0x99), Mth.hsvToRgb(hue, 1.0F, 1.0F));
	}
}
