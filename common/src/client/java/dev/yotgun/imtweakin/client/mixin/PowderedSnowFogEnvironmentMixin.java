package dev.yotgun.imtweakin.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.yotgun.imtweakin.client.feature.CameraControl;
import net.minecraft.client.renderer.fog.environment.PowderedSnowFogEnvironment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Freecam: flying through powder snow uses spectator mode's thin fog instead of a white wall. */
@Mixin(PowderedSnowFogEnvironment.class)
abstract class PowderedSnowFogEnvironmentMixin {
	@ModifyExpressionValue(method = "setupFog", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;isSpectator()Z"))
	private boolean imtweakin$freecamFog(final boolean spectator) {
		return spectator || CameraControl.freecam();
	}
}
