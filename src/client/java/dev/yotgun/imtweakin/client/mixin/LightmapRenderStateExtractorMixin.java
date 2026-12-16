package dev.yotgun.imtweakin.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.yotgun.imtweakin.client.config.Choices.FullbrightMode;
import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.feature.EffectVisuals;
import net.minecraft.client.renderer.state.LightmapRenderState;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Clearer Potion Effects (16): no darkness pulsing when hiding negative effects. Fullbright (44). */
@Mixin(LightmapRenderStateExtractor.class)
abstract class LightmapRenderStateExtractorMixin {
	@WrapOperation(
		method = "extract",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;getEffectBlendFactor(Lnet/minecraft/core/Holder;F)F")
	)
	private float imtweakin$darkness(final LocalPlayer player, final Holder<MobEffect> effect, final float partialTicks, final Operation<Float> original) {
		return EffectVisuals.hideNegative() ? 0.0F : original.call(player, effect, partialTicks);
	}

	/**
	 * Gamma: the old "brightness 1500%" trick, done on the lightmap only, so the real Brightness option is untouched.
	 * Night Vision: lights the world like the effect does, without the effect (no icon, no flashing at the end).
	 */
	@Inject(method = "extract", at = @At("TAIL"))
	private void imtweakin$fullbright(final LightmapRenderState renderState, final float partialTicks, final CallbackInfo ci) {
		if (!renderState.needsUpdate || !Modules.FULLBRIGHT.enabled()) {
			return;
		}

		if (Modules.FULLBRIGHT_MODE.is(FullbrightMode.NIGHT_VISION)) {
			renderState.nightVisionEffectIntensity = 1.0F;
		} else {
			renderState.brightness = Math.max(renderState.brightness, 15.0F);
		}
	}
}
