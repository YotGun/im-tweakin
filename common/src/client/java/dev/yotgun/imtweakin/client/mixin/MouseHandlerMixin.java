package dev.yotgun.imtweakin.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.yotgun.imtweakin.client.feature.CameraControl;
import dev.yotgun.imtweakin.client.feature.CombatTracker;
import dev.yotgun.imtweakin.client.feature.survival.MouseTuning;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.ScrollWheelHandler;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.client.player.LocalPlayer;
import org.joml.Vector2i;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Counts clicks for the CPS display (#26, #27); only clicks in game count, not clicks in menus.
 * Mouse look for Zoom (42), Freelook (43) and Freecam, and scrolling to change the zoom or the freecam speed.
 */
@Mixin(MouseHandler.class)
abstract class MouseHandlerMixin {
	@Shadow
	@Final
	private Minecraft minecraft;

	@Shadow
	private double accumulatedDX;

	@Shadow
	private double accumulatedDY;

	/** Mouse Tuning: applies 2D sensor rotation and axis angle snapping to raw in-world mouse deltas. */
	@Inject(method = "turnPlayer", at = @At("HEAD"))
	private void imtweakin$mouseTuning(final double dt, final CallbackInfo ci) {
		if (this.accumulatedDX == 0.0 && this.accumulatedDY == 0.0) {
			return;
		}
		double[] tuned = MouseTuning.apply(this.accumulatedDX, this.accumulatedDY);
		this.accumulatedDX = tuned[0];
		this.accumulatedDY = tuned[1];
	}

	@Inject(method = "onButton", at = @At("HEAD"))
	private void imtweakin$countClick(final long handle, final MouseButtonInfo button, final int action, final CallbackInfo ci) {
		if (action == 1 && handle == this.minecraft.getWindow().handle() && this.minecraft.gui.screen() == null && this.minecraft.gui.overlay() == null) {
			CombatTracker.click(button.button());
		}
	}

	/** Freelook and freecam turn the camera instead of the player; zoom turns slower in all camera modes. */
	@WrapOperation(method = "turnPlayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;turn(DD)V"))
	private void imtweakin$turn(final LocalPlayer player, final double dx, final double dy, final Operation<Void> original) {
		double scale = CameraControl.sensitivity();
		double scaledDx = dx * scale;
		double scaledDy = dy * scale;
		if (!CameraControl.turn(scaledDx, scaledDy)) {
			original.call(player, scaledDx, scaledDy);
		}
	}

	@ModifyExpressionValue(method = "turnPlayer", at = @At(value = "FIELD", target = "Lnet/minecraft/client/Options;smoothCamera:Z"))
	private boolean imtweakin$zoomSmoothCamera(final boolean smooth) {
		return smooth || CameraControl.smoothCamera();
	}

	/** While zoomed the scroll wheel changes the zoom, and in freecam the flight speed, instead of the hotbar slot. */
	@WrapOperation(method = "onScroll", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/ScrollWheelHandler;onMouseScroll(DD)Lorg/joml/Vector2i;"))
	private Vector2i imtweakin$zoomScroll(final ScrollWheelHandler handler, final double x, final double y, final Operation<Vector2i> original) {
		if (CameraControl.scroll(y)) {
			return new Vector2i(0, 0);
		}

		Vector2i wheel = original.call(handler, x, y);
		if (CameraControl.freecamScroll(this.minecraft, wheel.y)) {
			return new Vector2i(0, 0);
		}

		return wheel;
	}
}
