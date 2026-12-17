package dev.yotgun.imtweakin.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.feature.TotemAnimation;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.client.renderer.state.WindowRenderState;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Low Fire (1), Clear Liquids overlay (15) and Totem Animation (2, 3). */
@Mixin(ScreenEffectRenderer.class)
abstract class ScreenEffectRendererMixin {
	@Shadow
	@Final
	private GameRenderer gameRenderer;

	// ---- 1. Low fire: first-person fire overlay ----

	@WrapOperation(
		method = "submit",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/ScreenEffectRenderer;submitFire(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/texture/TextureAtlasSprite;)V")
	)
	private void imtweakin$lowFire(final PoseStack poseStack, final SubmitNodeCollector collector, final TextureAtlasSprite sprite, final Operation<Void> original) {
		if (!Modules.LOW_FIRE.enabled()) {
			original.call(poseStack, collector, sprite);
			return;
		}

		if (Modules.LOW_FIRE_HIDE.get()) {
			return;
		}

		poseStack.pushPose();
		// The flames reach about 0.36 units above the bottom of the screen, so this lowers them by that share of their
		// height: 35% takes a third off the top, 100% pushes them just out of sight.
		poseStack.translate(0.0F, -0.36F * Modules.LOW_FIRE_LOWER_BY.getFloat(), 0.0F);
		original.call(poseStack, collector, sprite);
		poseStack.popPose();
	}

	// ---- 15. Clear liquids: underwater overlay texture ----

	@WrapOperation(
		method = "submit",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/ScreenEffectRenderer;submitWater(Lnet/minecraft/client/renderer/state/level/PlayerRenderState$WaterOverlay;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;)V")
	)
	private void imtweakin$hideWaterOverlay(
		final PlayerRenderState.WaterOverlay overlay, final PoseStack poseStack, final SubmitNodeCollector collector, final Operation<Void> original
	) {
		if (!(Modules.CLEAR_LIQUIDS.enabled() && Modules.CLEAR_LIQUIDS_HIDE_OVERLAY.get())) {
			original.call(overlay, poseStack, collector);
		}
	}

	// ---- 2, 3. Totem animation ----

	@Inject(method = "renderItemActivationAnimation", at = @At("HEAD"), cancellable = true)
	private void imtweakin$hideTotem(final CallbackInfo ci) {
		if (TotemAnimation.hidden()) {
			ci.cancel();
		}
	}

	/** {@code int tick = 40 - ticks}: use the length this animation started with. */
	@ModifyConstant(method = "renderItemActivationAnimation", constant = @Constant(intValue = 40))
	private int imtweakin$totemLengthInt(final int vanilla) {
		return TotemAnimation.length();
	}

	/** {@code float scale = (tick + partialTicks) / 40}: progress through the (possibly longer or shorter) animation. */
	@ModifyConstant(method = "renderItemActivationAnimation", constant = @Constant(floatValue = 40.0F))
	private float imtweakin$totemLengthFloat(final float vanilla) {
		return TotemAnimation.length();
	}

	/** The first translate places the totem; add our offset, scaled with depth so it stays at the same spot on screen. */
	@WrapOperation(
		method = "renderItemActivationAnimation",
		at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;translate(FFF)V", ordinal = 0)
	)
	private void imtweakin$totemOffset(final PoseStack poseStack, final float x, final float y, final float z, final Operation<Void> original) {
		float offsetX = TotemAnimation.offsetX();
		float offsetY = TotemAnimation.offsetY();
		if (offsetX == 0.0F && offsetY == 0.0F) {
			original.call(poseStack, x, y, z);
			return;
		}

		// Screen effects use a perspective projection with the HUD field of view: at depth z, the visible half-height is -z * tan(fov / 2).
		WindowRenderState window = this.gameRenderer.gameRenderState().windowRenderState;
		float aspect = (float) window.width / Math.max(1, window.height);
		float fov = this.gameRenderer.gameRenderState().levelRenderState.cameraRenderState.hudFov;
		float halfHeight = -z * (float) Math.tan(Math.toRadians(fov) / 2.0);
		original.call(poseStack, x + offsetX * halfHeight * aspect, y + offsetY * halfHeight, z);
	}

	@WrapOperation(
		method = "renderItemActivationAnimation",
		at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;scale(FFF)V")
	)
	private void imtweakin$totemScale(final PoseStack poseStack, final float x, final float y, final float z, final Operation<Void> original) {
		float scale = TotemAnimation.scale();
		original.call(poseStack, x * scale, y * scale, z * scale);
	}

	@WrapOperation(
		method = "renderItemActivationAnimation",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/item/ItemStackRenderState;submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;III)V")
	)
	private void imtweakin$totemModel(
		final ItemStackRenderState item,
		final PoseStack poseStack,
		final SubmitNodeCollector collector,
		final int lightCoords,
		final int overlayCoords,
		final int outlineColor,
		final Operation<Void> original
	) {
		if (TotemAnimation.usesPlayerModel()) {
			TotemAnimation.submitPlayerModel(poseStack, collector, lightCoords);
		} else {
			original.call(item, poseStack, collector, lightCoords, overlayCoords, outlineColor);
		}
	}
}
