package dev.yotgun.imtweakin.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.yotgun.imtweakin.client.config.Choices.TiltDirection;
import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.feature.CameraControl;
import dev.yotgun.imtweakin.client.feature.EffectVisuals;
import net.minecraft.client.Camera;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Damage Tilt direction (18), the sky darkening of Clearer Potion Effects (16), Zoom (42), Freelook (43),
 * Freecam and the Third Person tweaks (46, 47).
 */
@Mixin(Camera.class)
abstract class CameraMixin {
	private static final String ALIGN = "alignWithEntity";
	private static final String SET_ROTATION = "Lnet/minecraft/client/Camera;setRotation(FF)V";

	@Shadow
	private boolean detached;

	@Shadow
	protected abstract void setRotation(float yRot, float xRot);

	@Shadow
	protected abstract void setPosition(Vec3 position);

	@Inject(method = "calculateFov", at = @At("RETURN"), cancellable = true)
	private void imtweakin$zoom(final float partialTicks, final CallbackInfoReturnable<Float> cir) {
		double zoom = CameraControl.zoom(partialTicks);
		if (zoom != 1.0) {
			float base = cir.getReturnValueF();
			float zoomed = (float) (base / zoom);
			CameraControl.recordFov(base, zoomed);
			cir.setReturnValue(zoomed);
		}
	}

	/** Freecam: the camera sits where it was flown to, and counts as detached so your own player is drawn. */
	@Inject(method = ALIGN, at = @At("HEAD"), cancellable = true)
	private void imtweakin$freecam(final float partialTicks, final CallbackInfo ci) {
		if (CameraControl.freecam()) {
			this.setRotation(CameraControl.freecamYaw(), CameraControl.freecamPitch());
			this.setPosition(CameraControl.freecamPosition(partialTicks));
			this.detached = true;
			ci.cancel();
		}
	}

	/** Freelook: the camera uses its own direction instead of the player's (riding a minecart). */
	@WrapOperation(method = ALIGN, at = @At(value = "INVOKE", target = SET_ROTATION, ordinal = 0))
	private void imtweakin$freelookCart(final Camera camera, final float yRot, final float xRot, final Operation<Void> original) {
		this.imtweakin$look(camera, yRot, xRot, original);
	}

	/** Freelook: the camera uses its own direction instead of the player's. */
	@WrapOperation(method = ALIGN, at = @At(value = "INVOKE", target = SET_ROTATION, ordinal = 1))
	private void imtweakin$freelook(final Camera camera, final float yRot, final float xRot, final Operation<Void> original) {
		this.imtweakin$look(camera, yRot, xRot, original);
	}

	private void imtweakin$look(final Camera camera, final float yRot, final float xRot, final Operation<Void> original) {
		if (CameraControl.freelook()) {
			original.call(camera, CameraControl.lookYaw(), CameraControl.lookPitch());
		} else {
			original.call(camera, yRot, xRot);
		}
	}

	/** Third person distance; with No Wall Clipping the camera keeps its distance instead of moving in front of walls. */
	@WrapOperation(method = ALIGN, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;getMaxZoom(F)F"))
	private float imtweakin$distance(final Camera camera, final float distance, final Operation<Float> original) {
		if (!Modules.THIRD_PERSON.enabled()) {
			return original.call(camera, distance);
		}

		// Vanilla's distance is 4 blocks (times the camera distance attribute and the player's scale).
		float scaled = distance * Modules.THIRD_PERSON_DISTANCE.getFloat() / 4.0F;
		return Modules.THIRD_PERSON_NO_CLIP.get() ? scaled : original.call(camera, scaled);
	}

	/** Third person shoulder offset: moves the camera sideways as well as back. Positive is over the right shoulder. */
	@WrapOperation(method = ALIGN, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;move(FFF)V", ordinal = 0))
	private void imtweakin$shoulder(final Camera camera, final float forwards, final float up, final float right, final Operation<Void> original) {
		float shoulder = Modules.THIRD_PERSON.enabled() ? Modules.THIRD_PERSON_SHOULDER.getFloat() : 0.0F;
		// Camera-space +x is the screen's right, so a positive offset puts the camera over the right shoulder.
		original.call(camera, forwards, up, right + shoulder);
	}
	/** Classic tilt: always tilt the same way, as before Minecraft 1.19.4, instead of away from the attacker. */
	@WrapOperation(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;getHurtDir()F"))
	private float imtweakin$classicTilt(final LivingEntity entity, final Operation<Float> original) {
		if (Modules.DAMAGE_TILT.enabled() && Modules.DAMAGE_TILT_DIRECTION.is(TiltDirection.CLASSIC)) {
			return 0.0F;
		}

		return original.call(entity);
	}

	/** Blindness and darkness also hide the sky; skip that when their visuals are turned off. */
	@WrapOperation(
		method = "extractRenderState",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;hasEffect(Lnet/minecraft/core/Holder;)Z")
	)
	private boolean imtweakin$skyBlockingEffects(final LivingEntity entity, final Holder<MobEffect> effect, final Operation<Boolean> original) {
		if (EffectVisuals.hideNegative() || effect.is(MobEffects.BLINDNESS) && EffectVisuals.blindness() <= 0.0F) {
			return false;
		}

		return original.call(entity, effect);
	}
}
