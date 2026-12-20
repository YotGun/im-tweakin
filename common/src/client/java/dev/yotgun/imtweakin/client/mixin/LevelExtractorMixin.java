package dev.yotgun.imtweakin.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.feature.CameraControl;
import dev.yotgun.imtweakin.client.feature.EffectVisuals;
import dev.yotgun.imtweakin.client.feature.WorldOverlays;
import dev.yotgun.imtweakin.client.feature.world.DynamicLighting;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.debug.DebugRenderer;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Clearer Potion Effects (16): no nausea wobble when hiding negative effects.
 * Also where the in-world overlays (38, 39) are emitted and the cloud height (48) is set, and where Freecam
 * drops the overlays that belong to your player, as spectator mode does.
 */
@Mixin(LevelExtractor.class)
abstract class LevelExtractorMixin {
	@Shadow
	@Final
	private LevelRenderState levelRenderState;

	@WrapOperation(
		method = "extractPlayerState",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;getEffectBlendFactor(Lnet/minecraft/core/Holder;F)F")
	)
	private float imtweakin$nausea(final LocalPlayer player, final Holder<MobEffect> effect, final float partialTicks, final Operation<Float> original) {
		return EffectVisuals.hideNegative() ? 0.0F : original.call(player, effect, partialTicks);
	}

	/** Right after vanilla's debug renderers (F3+G and friends) emit their gizmos, emit ours the same way. */
	@WrapOperation(
		method = "extract",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/debug/DebugRenderer;emitGizmos(Lnet/minecraft/client/renderer/culling/Frustum;DDDF)V")
	)
	private void imtweakin$overlays(
		final DebugRenderer renderer, final Frustum frustum, final double camX, final double camY, final double camZ, final float partialTicks,
		final Operation<Void> original
	) {
		original.call(renderer, frustum, camX, camY, camZ, partialTicks);
		DynamicLighting.onFrame(Minecraft.getInstance(), partialTicks);
		WorldOverlays.emit(frustum, camX, camY, camZ, partialTicks);
		if (Modules.SKY.enabled()) {
			this.levelRenderState.cloudHeight = Modules.SKY_CLOUD_HEIGHT.getFloat();
		}
	}

	/** Freecam: no block texture over the screen when the camera is inside a block, so you can see into caves like a spectator. */
	@Inject(method = "getViewBlockingState", at = @At("HEAD"), cancellable = true)
	private static void imtweakin$freecamInWall(final LocalPlayer player, final Frustum frustum, final CallbackInfoReturnable<BlockState> cir) {
		if (CameraControl.freecam()) {
			cir.setReturnValue(null);
		}
	}

	/** Freecam: your player's underwater and burning overlays stay with your player, not the camera (spectators get neither). */
	@Inject(method = "extractPlayerState", at = @At("TAIL"))
	private void imtweakin$freecamOverlays(
		final Camera camera, final DeltaTracker deltaTracker, final float worldPartialTicks, final PlayerRenderState state, final CallbackInfo ci
	) {
		if (CameraControl.freecam()) {
			state.waterOverlay = null;
			state.isOnFire = false;
		}
	}
}
