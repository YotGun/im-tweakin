package dev.yotgun.imtweakin.client.mixin;

import dev.yotgun.imtweakin.client.feature.EffectVisuals;
import net.minecraft.client.renderer.fog.environment.MobEffectFogEnvironment;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.material.FogType;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Clearer Potion Effects (16): turn the blindness and darkness fog off entirely. */
@Mixin(MobEffectFogEnvironment.class)
abstract class MobEffectFogEnvironmentMixin {
	@Shadow
	public abstract Holder<MobEffect> getMobEffect();

	@Inject(method = "isApplicable", at = @At("RETURN"), cancellable = true)
	private void imtweakin$disable(final @Nullable FogType fogType, final Entity entity, final CallbackInfoReturnable<Boolean> cir) {
		if (!cir.getReturnValueZ()) {
			return;
		}

		Holder<MobEffect> effect = this.getMobEffect();
		boolean negative = effect.value().getCategory() == MobEffectCategory.HARMFUL;
		if ((EffectVisuals.hideNegative() && negative) || effect.value() == MobEffects.BLINDNESS.value() && EffectVisuals.blindness() <= 0.0F) {
			cir.setReturnValue(false);
		}
	}
}
