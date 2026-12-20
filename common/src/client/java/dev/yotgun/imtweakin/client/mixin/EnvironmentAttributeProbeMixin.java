package dev.yotgun.imtweakin.client.mixin;

import dev.yotgun.imtweakin.client.config.Modules;
import net.minecraft.world.attribute.EnvironmentAttribute;
import net.minecraft.world.attribute.EnvironmentAttributeProbe;
import net.minecraft.world.attribute.EnvironmentAttributes;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.joml.Vector4fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Custom Sky: your own sky, fog and cloud colours. Only the camera uses this probe, so nothing else changes. */
@Mixin(EnvironmentAttributeProbe.class)
abstract class EnvironmentAttributeProbeMixin {
	@SuppressWarnings("unchecked")
	@Inject(method = "getValue", at = @At("RETURN"), cancellable = true)
	private <Value> void imtweakin$ambience(final EnvironmentAttribute<Value> attribute, final float partialTicks, final CallbackInfoReturnable<Value> cir) {
		if (!Modules.SKY.enabled()) {
			return;
		}

		if (attribute == EnvironmentAttributes.SKY_COLOR && Modules.SKY_CUSTOM_SKY.get()) {
			cir.setReturnValue((Value) imtweakin$rgb(Modules.SKY_SKY_COLOUR.get()));
		} else if (attribute == EnvironmentAttributes.FOG_COLOR && Modules.SKY_CUSTOM_FOG.get()) {
			cir.setReturnValue((Value) imtweakin$rgb(Modules.SKY_FOG_COLOUR.get()));
		} else if (attribute == EnvironmentAttributes.CLOUD_COLOR && Modules.SKY_CUSTOM_CLOUDS.get()) {
			// Keep vanilla's alpha: it is 0 where there should be no clouds at all.
			if (cir.getReturnValue() instanceof Vector4fc current) {
				Vector3f rgb = imtweakin$rgb(Modules.SKY_CLOUD_COLOUR.get());
				cir.setReturnValue((Value) new Vector4f(rgb, current.w()));
			}
		}
	}

	private static Vector3f imtweakin$rgb(final int colour) {
		return new Vector3f((colour >> 16 & 0xFF) / 255.0F, (colour >> 8 & 0xFF) / 255.0F, (colour & 0xFF) / 255.0F);
	}
}
