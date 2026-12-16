package dev.yotgun.imtweakin.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.yotgun.imtweakin.client.config.Choices.TiltDirection;
import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.feature.EffectVisuals;
import net.minecraft.client.Camera;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Damage Tilt direction (18) and the sky darkening of Clearer Potion Effects (16). */
@Mixin(Camera.class)
abstract class CameraMixin {
	/** Classic tilt: always tilt the same way, as before Minecraft 1.19.4, instead of away from the attacker. */
	@WrapOperation(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;getHurtDir()F"))
	private float imtweakin$classicTilt(final LivingEntity entity, final Operation<Float> original) {
		if (Modules.DAMAGE_TILT.enabled() && Modules.DAMAGE_TILT_DIRECTION.is(TiltDirection.CLASSIC)) {
			return 0.0F;
		}

		return original.call(entity);
	}

	/** Blindness and darkness also hide the sky; skip that when their visuals are turned off. */
	@WrapOperation(
		method = "extractRenderState",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;hasEffect(Lnet/minecraft/core/Holder;)Z")
	)
	private boolean imtweakin$skyBlockingEffects(final LivingEntity entity, final Holder<MobEffect> effect, final Operation<Boolean> original) {
		if (EffectVisuals.hideNegative() || effect.is(MobEffects.BLINDNESS) && EffectVisuals.blindness() <= 0.0F) {
			return false;
		}

		return original.call(entity, effect);
	}
}
