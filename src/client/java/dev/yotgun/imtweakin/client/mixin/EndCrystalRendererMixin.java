package dev.yotgun.imtweakin.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.yotgun.imtweakin.client.config.Modules;
import net.minecraft.client.renderer.entity.EndCrystalRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** End Crystal Tweaks (17): size, and keeping the dragon-fight beam on a crystal that no longer bounces. */
@Mixin(EndCrystalRenderer.class)
abstract class EndCrystalRendererMixin {
	@WrapOperation(method = "submit", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;scale(FFF)V"))
	private void imtweakin$scale(final PoseStack poseStack, final float x, final float y, final float z, final Operation<Void> original) {
		float scale = Modules.END_CRYSTALS.enabled() ? Modules.END_CRYSTALS_SCALE.getFloat() : 1.0F;
		original.call(poseStack, x * scale, y * scale, z * scale);
	}

	@WrapOperation(method = "submit", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/EndCrystalRenderer;getY(F)F"))
	private float imtweakin$beamHeight(final float time, final Operation<Float> original) {
		return original.call(Modules.END_CRYSTALS.enabled() && Modules.END_CRYSTALS_NO_BOUNCE.get() ? 0.0F : time);
	}
}
