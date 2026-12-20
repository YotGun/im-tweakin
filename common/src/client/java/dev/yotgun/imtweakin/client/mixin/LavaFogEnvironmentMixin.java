package dev.yotgun.imtweakin.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.yotgun.imtweakin.client.feature.CameraControl;
import dev.yotgun.imtweakin.client.feature.EffectVisuals;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.environment.LavaFogEnvironment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Clear Liquids (15): see further in lava. Freecam gets spectator mode's lava fog. */
@Mixin(LavaFogEnvironment.class)
abstract class LavaFogEnvironmentMixin {
	@ModifyExpressionValue(method = "setupFog", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;isSpectator()Z"))
	private boolean imtweakin$freecamFog(final boolean spectator) {
		return spectator || CameraControl.freecam();
	}

	@Inject(method = "setupFog", at = @At("TAIL"))
	private void imtweakin$clearLava(
		final FogData fog, final Camera camera, final ClientLevel level, final float renderDistance, final DeltaTracker deltaTracker, final CallbackInfo ci
	) {
		EffectVisuals.thin(fog, EffectVisuals.lavaFog(), renderDistance);
	}
}
