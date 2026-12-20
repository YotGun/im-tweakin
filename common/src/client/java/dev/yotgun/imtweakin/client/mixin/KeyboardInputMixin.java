package dev.yotgun.imtweakin.client.mixin;

import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.feature.CameraControl;
import dev.yotgun.imtweakin.client.feature.survival.SafeWalk;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.KeyboardInput;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.Vec2;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * SOCD / Snap Tap: when both keys of a pair (left and right, or forward and back) are held, the one pressed last wins
 * instead of the two cancelling out. Safe Walk (Sneak mode): sneak is held for you at block edges. Freecam: the
 * movement keys fly the camera, and the player stands still.
 */
@Mixin(KeyboardInput.class)
abstract class KeyboardInputMixin extends ClientInput {
	@Unique
	private boolean imtweakin$wasLeft;
	@Unique
	private boolean imtweakin$wasRight;
	@Unique
	private boolean imtweakin$wasForward;
	@Unique
	private boolean imtweakin$wasBackward;
	@Unique
	private boolean imtweakin$leftWins;
	@Unique
	private boolean imtweakin$forwardWins;

	/** Declared before the freecam injector, so it runs first. */
	@Inject(method = "tick", at = @At("TAIL"))
	private void imtweakin$snapTap(final CallbackInfo ci) {
		Input keys = this.keyPresses;
		if (keys.left() && !this.imtweakin$wasLeft) {
			this.imtweakin$leftWins = true;
		}

		if (keys.right() && !this.imtweakin$wasRight) {
			this.imtweakin$leftWins = false;
		}

		if (keys.forward() && !this.imtweakin$wasForward) {
			this.imtweakin$forwardWins = true;
		}

		if (keys.backward() && !this.imtweakin$wasBackward) {
			this.imtweakin$forwardWins = false;
		}

		this.imtweakin$wasLeft = keys.left();
		this.imtweakin$wasRight = keys.right();
		this.imtweakin$wasForward = keys.forward();
		this.imtweakin$wasBackward = keys.backward();
		if (!Modules.SOCD.enabled() || !(keys.left() && keys.right() || keys.forward() && keys.backward())) {
			return;
		}

		boolean left = keys.left();
		boolean right = keys.right();
		boolean forward = keys.forward();
		boolean backward = keys.backward();
		if (left && right) {
			left = this.imtweakin$leftWins;
			right = !this.imtweakin$leftWins;
		}

		if (forward && backward) {
			forward = this.imtweakin$forwardWins;
			backward = !this.imtweakin$forwardWins;
		}

		this.keyPresses = new Input(forward, backward, left, right, keys.jump(), keys.shift(), keys.sprint());
		this.moveVector = new Vec2(imtweakin$impulse(left, right), imtweakin$impulse(forward, backward)).normalized();
	}

	/** Declared after SOCD, so it sees the final movement keys, and before freecam. */
	@Inject(method = "tick", at = @At("TAIL"))
	private void imtweakin$safeWalkSneak(final CallbackInfo ci) {
		if (CameraControl.freecam()) {
			return;
		}
		Input keys = this.keyPresses;
		if (!keys.shift() && (dev.yotgun.imtweakin.client.feature.misc.Automation.syntheticSneak() || SafeWalk.shouldSneak(this.moveVector))) {
			this.keyPresses = new Input(keys.forward(), keys.backward(), keys.left(), keys.right(), keys.jump(), true, keys.sprint());
		}
	}

	@Inject(method = "tick", at = @At("TAIL"))
	private void imtweakin$freecam(final CallbackInfo ci) {
		if (CameraControl.freecam()) {
			CameraControl.moveFreecam(this.keyPresses);
			this.keyPresses = Input.EMPTY;
			this.moveVector = Vec2.ZERO;
		}
	}

	@Unique
	private static float imtweakin$impulse(final boolean positive, final boolean negative) {
		return positive == negative ? 0.0F : positive ? 1.0F : -1.0F;
	}
}
