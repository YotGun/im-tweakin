package dev.yotgun.imtweakin.client.mixin;

import dev.yotgun.imtweakin.client.feature.EffectVisuals;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.environment.BlindnessFogEnvironment;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Clearer Potion Effects (16): lighter blindness. */
@Mixin(BlindnessFogEnvironment.class)
abstract class BlindnessFogEnvironmentMixin {
	@Inject(method = "setupFog", at = @At("TAIL"))
	private void imtweakin$lighterBlindness(
		final FogData fog, final Camera camera, final ClientLevel level, final float renderDistance, final DeltaTracker deltaTracker, final CallbackInfo ci
	) {
		EffectVisuals.thin(fog, EffectVisuals.blindness(), renderDistance);
	}

	/** Blindness also darkens the sky; scale that the same way. */
	@Inject(method = "getModifiedDarkness", at = @At("RETURN"), cancellable = true)
	private void imtweakin$lighterBlindnessSky(
		final LivingEntity entity, final float darkness, final float partialTickTime, final CallbackInfoReturnable<Float> cir
	) {
		float strength = EffectVisuals.blindness();
		if (strength < 1.0F) {
			cir.setReturnValue(darkness + (cir.getReturnValueF() - darkness) * strength);
		}
	}
}
