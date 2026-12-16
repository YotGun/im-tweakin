package dev.yotgun.imtweakin.client.mixin;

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

/** Clear Liquids (15): see further in lava. */
@Mixin(LavaFogEnvironment.class)
abstract class LavaFogEnvironmentMixin {
	@Inject(method = "setupFog", at = @At("TAIL"))
	private void imtweakin$clearLava(
		final FogData fog, final Camera camera, final ClientLevel level, final float renderDistance, final DeltaTracker deltaTracker, final CallbackInfo ci
	) {
		EffectVisuals.thin(fog, EffectVisuals.lavaFog(), renderDistance);
	}
}
