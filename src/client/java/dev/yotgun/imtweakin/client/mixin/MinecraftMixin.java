package dev.yotgun.imtweakin.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.feature.CameraControl;
import dev.yotgun.imtweakin.client.feature.VillagerRefresh;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Villager trade refresh (#77b) mines the lectern itself; vanilla would cancel that because the attack key is up.
 * Freecam: no attacking, using or picking blocks while the camera is away. Third Person (47): skip the front view.
 */
@Mixin(Minecraft.class)
abstract class MinecraftMixin {
	/**
	 * Third Person crosshair with a shoulder offset: pick what is under the middle of the screen. The player's rotation
	 * is only changed for this one ray and put back straight away, so it is never sent to the server.
	 */
	@WrapOperation(
		method = "pick",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;raycastHitResult(FLnet/minecraft/world/entity/Entity;)Lnet/minecraft/world/phys/HitResult;")
	)
	private HitResult imtweakin$thirdPersonAim(final LocalPlayer player, final float partialTicks, final Entity cameraEntity, final Operation<HitResult> original) {
		Vec3 target = cameraEntity == player ? CameraControl.thirdPersonAimTarget((Minecraft) (Object) this, partialTicks) : null;
		if (target == null) {
			return original.call(player, partialTicks, cameraEntity);
		}

		Vec3 aim = target.subtract(player.getEyePosition(partialTicks));
		float yRot = player.getYRot();
		float xRot = player.getXRot();
		float yRotO = player.yRotO;
		float xRotO = player.xRotO;
		float newY = (float) (Mth.atan2(aim.z, aim.x) * Mth.RAD_TO_DEG) - 90.0F;
		float newX = (float) -(Mth.atan2(aim.y, aim.horizontalDistance()) * Mth.RAD_TO_DEG);
		// Keep the yaw close to the current one so nothing that reads it sees a jump of 360 degrees.
		newY = yRot + Mth.wrapDegrees(newY - yRot);
		player.setYRot(newY);
		player.setXRot(newX);
		player.yRotO = newY;
		player.xRotO = player.getXRot();
		try {
			return original.call(player, partialTicks, cameraEntity);
		} finally {
			player.setYRot(yRot);
			player.setXRot(xRot);
			player.yRotO = yRotO;
			player.xRotO = xRotO;
		}
	}

	@Inject(method = "continueAttack", at = @At("HEAD"), cancellable = true)
	private void imtweakin$keepMining(final boolean down, final CallbackInfo ci) {
		if (!down && VillagerRefresh.breaking() || CameraControl.freecam()) {
			ci.cancel();
		}
	}

	@Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
	private void imtweakin$freecamAttack(final CallbackInfoReturnable<Boolean> cir) {
		if (CameraControl.freecam()) {
			cir.setReturnValue(false);
		}
	}

	@Inject(method = {"startUseItem", "pickBlockOrEntity"}, at = @At("HEAD"), cancellable = true)
	private void imtweakin$freecamUse(final CallbackInfo ci) {
		if (CameraControl.freecam()) {
			ci.cancel();
		}
	}

	@WrapOperation(method = "handleKeybinds", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/CameraType;cycle()Lnet/minecraft/client/CameraType;"))
	private CameraType imtweakin$skipFront(final CameraType type, final Operation<CameraType> original) {
		CameraType next = original.call(type);
		if (next == CameraType.THIRD_PERSON_FRONT && Modules.THIRD_PERSON.enabled() && Modules.THIRD_PERSON_SKIP_FRONT.get()) {
			return original.call(next);
		}

		return next;
	}
}
