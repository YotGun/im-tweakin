package dev.yotgun.imtweakin.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.feature.EffectVisuals;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffect;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Pumpkin Overlay (10), Powder Snow Overlay (11) and the nausea overlay of Clearer Potion Effects (16). */
@Mixin(Hud.class)
abstract class HudMixin {
	private static final String TEXTURE_OVERLAY =
		"Lnet/minecraft/client/gui/Hud;extractTextureOverlay(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/resources/Identifier;F)V";

	/** Overlays from worn items (in vanilla only the carved pumpkin). */
	@WrapOperation(method = "extractCameraOverlays", at = @At(value = "INVOKE", target = TEXTURE_OVERLAY, ordinal = 0))
	private void imtweakin$pumpkin(final Hud hud, final GuiGraphicsExtractor graphics, final Identifier texture, final float alpha, final Operation<Void> original) {
		float opacity = Modules.PUMPKIN_BLUR.enabled() ? Modules.PUMPKIN_BLUR_OPACITY.getFloat() : 1.0F;
		if (opacity > 0.0F) {
			original.call(hud, graphics, texture, alpha * opacity);
		}
	}

	@WrapOperation(method = "extractCameraOverlays", at = @At(value = "INVOKE", target = TEXTURE_OVERLAY, ordinal = 1))
	private void imtweakin$powderSnow(final Hud hud, final GuiGraphicsExtractor graphics, final Identifier texture, final float alpha, final Operation<Void> original) {
		float opacity = Modules.POWDER_SNOW.enabled() ? Modules.POWDER_SNOW_OPACITY.getFloat() : 1.0F;
		if (opacity > 0.0F) {
			original.call(hud, graphics, texture, alpha * opacity);
		}
	}

	/** The only effect blend factor read here is nausea's. */
	@WrapOperation(
		method = "extractCameraOverlays",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;getEffectBlendFactor(Lnet/minecraft/core/Holder;F)F")
	)
	private float imtweakin$nauseaOverlay(final LocalPlayer player, final Holder<MobEffect> effect, final float partialTicks, final Operation<Float> original) {
		return EffectVisuals.hideNegative() ? 0.0F : original.call(player, effect, partialTicks);
	}
}
