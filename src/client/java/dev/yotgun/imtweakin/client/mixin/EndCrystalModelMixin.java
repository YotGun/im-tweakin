package dev.yotgun.imtweakin.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.yotgun.imtweakin.client.config.Modules;
import net.minecraft.client.model.object.crystal.EndCrystalModel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** End Crystal Tweaks (17): no bounce, no spin. */
@Mixin(EndCrystalModel.class)
abstract class EndCrystalModelMixin {
	/** The first read of the age drives the spin ({@code ageInTicks * 3}). */
	@ModifyExpressionValue(
		method = "setupAnim",
		at = @At(value = "FIELD", target = "Lnet/minecraft/client/renderer/entity/state/EndCrystalRenderState;ageInTicks:F", ordinal = 0)
	)
	private float imtweakin$noSpin(final float age) {
		return Modules.END_CRYSTALS.enabled() && Modules.END_CRYSTALS_NO_SPIN.get() ? 0.0F : age;
	}

	/** Always use the height at time 0 (the middle of the bounce). */
	@WrapOperation(method = "setupAnim", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/EndCrystalRenderer;getY(F)F"))
	private float imtweakin$noBounce(final float time, final Operation<Float> original) {
		return original.call(Modules.END_CRYSTALS.enabled() && Modules.END_CRYSTALS_NO_BOUNCE.get() ? 0.0F : time);
	}
}
