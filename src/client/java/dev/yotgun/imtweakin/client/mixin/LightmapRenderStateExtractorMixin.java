package dev.yotgun.imtweakin.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.yotgun.imtweakin.client.feature.EffectVisuals;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Clearer Potion Effects (16): no darkness pulsing when hiding negative effects. */
@Mixin(LightmapRenderStateExtractor.class)
abstract class LightmapRenderStateExtractorMixin {
	@WrapOperation(
		method = "extract",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;getEffectBlendFactor(Lnet/minecraft/core/Holder;F)F")
	)
	private float imtweakin$darkness(final LocalPlayer player, final Holder<MobEffect> effect, final float partialTicks, final Operation<Float> original) {
		return EffectVisuals.hideNegative() ? 0.0F : original.call(player, effect, partialTicks);
	}
}
