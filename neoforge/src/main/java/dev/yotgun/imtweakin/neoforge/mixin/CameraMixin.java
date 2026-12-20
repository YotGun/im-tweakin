package dev.yotgun.imtweakin.neoforge.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.yotgun.imtweakin.client.feature.CameraControl;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Freelook on NeoForge: NeoForge turns the camera with its 3-argument {@code setRotation} (yaw, pitch, roll) after
 * its camera-angles event, so the common hook on the 2-argument call never sees the normal camera.
 */
@Mixin(Camera.class)
abstract class CameraMixin {
	@WrapOperation(method = "alignWithEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;setRotation(FFF)V", ordinal = 0))
	private void imtweakin$freelook(final Camera camera, final float yRot, final float xRot, final float roll, final Operation<Void> original) {
		if (CameraControl.freelook()) {
			original.call(camera, CameraControl.lookYaw(), CameraControl.lookPitch(), roll);
		} else {
			original.call(camera, yRot, xRot, roll);
		}
	}
}
