package dev.yotgun.imtweakin.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.feature.CameraControl;
import dev.yotgun.imtweakin.client.feature.VillagerRefresh;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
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
