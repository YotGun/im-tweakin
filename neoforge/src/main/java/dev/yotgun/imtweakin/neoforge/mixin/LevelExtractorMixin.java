package dev.yotgun.imtweakin.neoforge.mixin;

import dev.yotgun.imtweakin.client.feature.CameraControl;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.extract.LevelExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Freecam on NeoForge: the in-wall overlay comes from NeoForge's {@code getViewBlockingStateAndPos}, not the vanilla
 * method the shared mixin hooks, so this clears it here too and the camera sees into caves like a spectator.
 */
@Mixin(LevelExtractor.class)
abstract class LevelExtractorMixin {
	@Inject(method = "getViewBlockingStateAndPos", at = @At("HEAD"), cancellable = true)
	private static void imtweakin$freecamInWall(final LocalPlayer player, final Frustum frustum, final CallbackInfoReturnable<Object> cir) {
		if (CameraControl.freecam()) {
			cir.setReturnValue(null);
		}
	}
}
