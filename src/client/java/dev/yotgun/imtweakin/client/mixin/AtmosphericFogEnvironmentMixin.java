package dev.yotgun.imtweakin.client.mixin;

import dev.yotgun.imtweakin.client.feature.EffectVisuals;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.environment.AtmosphericFogEnvironment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Clouds & Fog (48): less of the open-air fog (rain fog, the Nether's haze, boss fog). */
@Mixin(AtmosphericFogEnvironment.class)
abstract class AtmosphericFogEnvironmentMixin {
	@Inject(method = "setupFog", at = @At("TAIL"))
	private void imtweakin$distanceFog(
		final FogData fog, final Camera camera, final ClientLevel level, final float renderDistance, final DeltaTracker deltaTracker, final CallbackInfo ci
	) {
		EffectVisuals.thin(fog, EffectVisuals.skyFog(), renderDistance);
	}
}
