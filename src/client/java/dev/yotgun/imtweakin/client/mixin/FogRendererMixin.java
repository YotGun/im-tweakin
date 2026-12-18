package dev.yotgun.imtweakin.client.mixin;

import dev.yotgun.imtweakin.client.feature.EffectVisuals;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.FogRenderer;
import net.minecraft.world.level.material.FogType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Clouds & Fog (48): less of the fog at the edge of the render distance. Only in open air, not in water or lava. */
@Mixin(FogRenderer.class)
abstract class FogRendererMixin {
	@Inject(method = "setupFog", at = @At("RETURN"))
	private void imtweakin$renderDistanceFog(
		final Camera camera, final int renderDistanceInChunks, final DeltaTracker deltaTracker, final float darkenWorldAmount, final ClientLevel level,
		final boolean shouldCreateBossFog, final CallbackInfoReturnable<FogData> cir
	) {
		FogData fog = cir.getReturnValue();
		// Also clear powder snow fog when No Render hides the powder snow overlay.
		if (camera.getFogType() == FogType.POWDER_SNOW && dev.yotgun.imtweakin.client.config.Modules.NO_RENDER.enabled()
			&& dev.yotgun.imtweakin.client.config.Modules.POWDER_SNOW_OPACITY.get() <= 0.0) {
			EffectVisuals.thin(fog, 0.0F, renderDistanceInChunks * 16.0F);
			return;
		}

		float strength = EffectVisuals.skyFog();
		if (strength >= 1.0F || camera.getFogType() != FogType.NONE) {
			return;
		}

		if (strength <= 0.0F) {
			fog.renderDistanceStart = 1.0E9F;
			fog.renderDistanceEnd = 1.0E9F;
		} else {
			fog.renderDistanceStart = fog.renderDistanceEnd - (fog.renderDistanceEnd - fog.renderDistanceStart) * strength;
		}
	}
}
