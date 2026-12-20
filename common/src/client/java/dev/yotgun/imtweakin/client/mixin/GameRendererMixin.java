package dev.yotgun.imtweakin.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.resource.CrossFrameResourcePool;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.feature.CameraControl;
import dev.yotgun.imtweakin.client.feature.render.MotionBlur;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.server.packs.resources.ResourceManager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * View Bobbing (13): weaker bobbing, or bobbing of the hand only. Only does anything while vanilla's View Bobbing is on.
 * Also hides the hand while zoomed (9) and in freecam.
 */
@Mixin(GameRenderer.class)
abstract class GameRendererMixin {
	@Shadow
	@Final
	private Minecraft minecraft;

	@Shadow
	@Final
	private RenderTarget mainRenderTarget;

	@Shadow
	@Final
	private CrossFrameResourcePool resourcePool;

	@Inject(
		method = "render",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;applyPostEffects()V", shift = At.Shift.AFTER)
	)
	private void imtweakin$motionBlur(final CallbackInfo ci) {
		MotionBlur.apply(this.minecraft, this.mainRenderTarget, this.resourcePool);
	}

	@Inject(method = "onResourceManagerReload", at = @At("TAIL"))
	private void imtweakin$motionBlurReload(final ResourceManager manager, final CallbackInfo ci) {
		MotionBlur.onReload();
	}

	@Inject(method = "close", at = @At("HEAD"))
	private void imtweakin$motionBlurClose(final CallbackInfo ci) {
		MotionBlur.close();
	}
	@ModifyExpressionValue(method = "bobView", at = @At(value = "FIELD", target = "Lnet/minecraft/client/renderer/state/level/CameraEntityRenderState;bob:F"))
	private float imtweakin$bobStrength(final float bob) {
		return Modules.VIEW_BOBBING.enabled() ? bob * Modules.VIEW_BOBBING_STRENGTH.getFloat() : bob;
	}

	/** The camera bobs in renderLevel; the hand bobs separately in renderItemInHand. */
	@WrapOperation(
		method = "renderLevel",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;bobView(Lnet/minecraft/client/renderer/state/level/CameraRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;)V")
	)
	private void imtweakin$handOnly(final GameRenderer renderer, final CameraRenderState camera, final PoseStack poseStack, final Operation<Void> original) {
		if (!(Modules.VIEW_BOBBING.enabled() && Modules.VIEW_BOBBING_HAND_ONLY.get())) {
			original.call(renderer, camera, poseStack);
		}
	}

	@Inject(method = "renderItemInHand", at = @At("HEAD"), cancellable = true)
	private void imtweakin$hideHand(final CameraRenderState camera, final PlayerRenderState player, final GpuTextureView depth, final CallbackInfo ci) {
		if (CameraControl.hideHand()) {
			ci.cancel();
		}
	}
}
