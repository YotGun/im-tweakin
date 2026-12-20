package dev.yotgun.imtweakin.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.yotgun.imtweakin.client.config.Choices.TiltDirection;
import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.feature.CameraControl;
import dev.yotgun.imtweakin.client.feature.EffectVisuals;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Vector3f;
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
	private Level level;

	@Shadow
	private Entity entity;

	@Shadow
	private Vec3 position;

	@Shadow
	private Vector3f left;

	@Shadow
	protected abstract void setRotation(float yRot, float xRot);

	@Shadow
	protected abstract void setPosition(Vec3 position);

	@Inject(method = "calculateFov", at = @At("RETURN"), cancellable = true)
	private void imtweakin$zoom(final float partialTicks, final CallbackInfoReturnable<Float> cir) {
		double zoom = CameraControl.zoom(partialTicks);
		if (zoom > 1.0) {
			float base = cir.getReturnValueF();
			// Optical angular zoom: tan(zoomedFov/2) = tan(baseFov/2) / zoom.
			float zoomed = (float) Math.toDegrees(2.0 * Math.atan(Math.tan(Math.toRadians(base) * 0.5) / zoom));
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

	/** Third person shoulder offset: moves the camera sideways as well as back, clipped against walls when no-clip is off. */
	@WrapOperation(method = ALIGN, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;move(FFF)V", ordinal = 0))
	private void imtweakin$shoulder(final Camera camera, final float forwards, final float up, final float right, final Operation<Void> original) {
		float shoulder = Modules.THIRD_PERSON.enabled() ? Modules.THIRD_PERSON_SHOULDER.getFloat() : 0.0F;
		original.call(camera, forwards, up, right);
		if (shoulder == 0.0F) {
			return;
		}

		float effective = shoulder;
		if (!Modules.THIRD_PERSON_NO_CLIP.get() && this.level != null && this.entity != null) {
			// In Camera.move(f, u, l), the 3rd arg scales this.left. Check collision along that vector.
			Vec3 from = this.position;
			Vec3 dir = new Vec3(this.left.x(), this.left.y(), this.left.z());
			Vec3 to = from.add(dir.scale(shoulder));
			HitResult hit = this.level.clip(new ClipContext(from, to, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, this.entity));
			if (hit.getType() != HitResult.Type.MISS) {
				double dist = hit.getLocation().distanceTo(from);
				double safe = Math.max(0.0, dist - 0.2);
				effective = (float) (Math.signum(shoulder) * Math.min(Math.abs(shoulder), safe));
			}
		}

		if (effective != 0.0F) {
			original.call(camera, 0.0F, 0.0F, effective);
		}
	}

	/**
	 * Freecam: like a spectator, a camera inside a solid block skips cave culling, so the caves and tunnels around
	 * it show instead of the world turning into void.
	 */
	@Inject(method = "extractRenderState", at = @At("TAIL"))
	private void imtweakin$freecamSmartCull(final CameraRenderState cameraState, final DeltaTracker deltaTracker, final CallbackInfo ci) {
		if (CameraControl.freecam() && this.level != null && this.level.getBlockState(cameraState.blockPos).isSolidRender()) {
			cameraState.smartCull = false;
		}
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
		boolean negative = effect.value().getCategory() == net.minecraft.world.effect.MobEffectCategory.HARMFUL;
		if ((EffectVisuals.hideNegative() && negative) || effect.value() == MobEffects.BLINDNESS.value() && EffectVisuals.blindness() <= 0.0F) {
			return false;
		}

		return original.call(entity, effect);
	}
}
