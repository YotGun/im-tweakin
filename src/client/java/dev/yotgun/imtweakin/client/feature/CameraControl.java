package dev.yotgun.imtweakin.client.feature;

import dev.yotgun.imtweakin.client.config.Choices.KeyMode;
import dev.yotgun.imtweakin.client.config.Modules;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Zoom (#42, including Hide Hand #9), Freelook (#43) and Freecam.
 *
 * <p>All three only change where the client camera is and where it points. The player itself does not
 * move or turn (freecam stops your movement keys reaching the player), so nothing odd is sent to servers.
 */
public final class CameraControl {
	private static final double MIN_ZOOM = 1.0;
	private static final double MAX_ZOOM = 50.0;

	private static @Nullable KeyMapping zoomKey;
	private static @Nullable KeyMapping freelookKey;
	private static @Nullable KeyMapping freecamKey;

	// Zoom
	private static boolean zooming;
	/** The zoom while the key is held; starts at the setting and is changed by scrolling. */
	private static double zoomLevel = 1.0;
	private static double zoomOld = 1.0;
	private static double zoomNow = 1.0;
	private static double baseFov;
	private static double zoomedFov;

	// Freelook
	private static boolean freelook;
	private static @Nullable CameraType freelookRestore;
	private static float lookYaw;
	private static float lookPitch;

	// Freecam
	private static boolean freecam;
	private static Vec3 camPos = Vec3.ZERO;
	private static Vec3 camPosOld = Vec3.ZERO;
	private static float camYaw;
	private static float camPitch;

	private CameraControl() {
	}

	public static void setKeys(final KeyMapping zoom, final KeyMapping look, final KeyMapping cam) {
		zoomKey = zoom;
		freelookKey = look;
		freecamKey = cam;
	}

	public static void tick(final Minecraft minecraft) {
		LocalPlayer player = minecraft.player;
		if (player == null) {
			stopFreelook(minecraft);
			freecam = false;
			zooming = false;
			zoomOld = zoomNow = 1.0;
			return;
		}

		// --- Zoom ---
		boolean wantZoom = Modules.ZOOM.enabled() && zoomKey != null && zoomKey.isDown() && minecraft.gui.screen() == null;
		if (wantZoom && !zooming) {
			zoomLevel = Modules.ZOOM_LEVEL.get();
		}

		zooming = wantZoom;
		zoomOld = zoomNow;
		double target = zooming ? zoomLevel : 1.0;
		// Eases in over a few ticks, like the spyglass and OptiFine's zoom.
		zoomNow += (target - zoomNow) * 0.5;
		if (Math.abs(target - zoomNow) < 0.01) {
			zoomNow = target;
		}

		// --- Freecam ---
		if (freecamKey != null) {
			while (freecamKey.consumeClick()) {
				if (minecraft.options.keyDebugModifier.isDown()) {
					continue;
				}

				if (!Modules.FREECAM.enabled()) {
					continue; // off: the key does nothing at all
				}

				if (freecam) {
					freecam = false;
				} else {
					stopFreelook(minecraft);
					freecam = true;
					camPos = camPosOld = player.getEyePosition(1.0F);
					camYaw = player.getYRot();
					camPitch = player.getXRot();
				}
			}
		}

		if (freecam && !Modules.FREECAM.enabled()) {
			freecam = false;
		}

		// --- Freelook ---
		boolean wantLook;
		if (!Modules.FREELOOK.enabled() || freecam || freelookKey == null) {
			wantLook = false;
			if (freelookKey != null) {
				while (freelookKey.consumeClick()) {
					// Drop presses while it is off.
				}
			}
		} else if (Modules.FREELOOK_MODE.is(KeyMode.TOGGLE)) {
			wantLook = freelook;
			while (freelookKey.consumeClick()) {
				wantLook = !wantLook;
			}
		} else {
			wantLook = freelookKey.isDown();
		}

		if (wantLook && !freelook) {
			freelook = true;
			lookYaw = player.getYRot();
			lookPitch = player.getXRot();
			CameraType type = minecraft.options.getCameraType();
			freelookRestore = type;
			if (type.isFirstPerson()) {
				minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK);
			}
		} else if (!wantLook && freelook) {
			stopFreelook(minecraft);
		}
	}

	private static void stopFreelook(final Minecraft minecraft) {
		if (freelook && freelookRestore != null) {
			minecraft.options.setCameraType(freelookRestore);
		}

		freelook = false;
		freelookRestore = null;
	}

	// --- Zoom ----------------------------------------------------------------------------------------------

	public static double zoom(final float partialTicks) {
		return Mth.lerp(partialTicks, zoomOld, zoomNow);
	}

	public static boolean zooming() {
		return zooming;
	}

	/** Scrolling while zoomed: up zooms further in. Returns false if the scroll should go to the hotbar. */
	public static boolean scroll(final double amount) {
		if (!zooming || !Modules.ZOOM_SCROLL.get() || amount == 0.0) {
			return false;
		}

		zoomLevel = Math.clamp(zoomLevel * (amount > 0.0 ? 1.25 : 0.8), MIN_ZOOM, MAX_ZOOM);
		return true;
	}

	public static boolean smoothCamera() {
		return zooming && Modules.ZOOM_SMOOTH.get();
	}

	/** Hide the hand: while zoomed in (if Zoom's Hide Hand is on) and always in freecam, where it would float in front of the camera. */
	public static boolean hideHand() {
		return freecam || Modules.ZOOM.enabled() && Modules.ZOOM_HIDE_HAND.get() && zoomNow > 1.01;
	}

	/** Called with the field of view before and after zooming, so the mouse can follow the real view size. */
	public static void recordFov(final double base, final double zoomed) {
		baseFov = base;
		zoomedFov = zoomed;
	}

	// --- Mouse ---------------------------------------------------------------------------------------------

	/**
	 * Takes a mouse movement (already in the units {@code Entity.turn} uses).
	 *
	 * @return true if freelook or freecam used it, so the player should not turn
	 */
	public static boolean turn(final double dx, final double dy) {
		if (freecam) {
			camYaw += (float) dx * 0.15F;
			camPitch = Math.clamp(camPitch + (float) dy * 0.15F, -90.0F, 90.0F);
			return true;
		}

		if (freelook) {
			lookYaw += (float) dx * 0.15F;
			lookPitch = Math.clamp(lookPitch + (float) dy * 0.15F, -90.0F, 90.0F);
			return true;
		}

		return false;
	}

	/**
	 * How much slower the mouse turns while zoomed. It follows the field of view (the width of what you see), so
	 * moving the mouse sweeps the crosshair across the same part of the screen at any zoom and any FOV setting.
	 */
	public static double sensitivity() {
		// Keep cm/360: the mouse turns the camera exactly as far as it does unzoomed.
		if (Modules.ZOOM_KEEP_SENSITIVITY.get() || zoomNow <= 1.0 || baseFov <= 0.0 || zoomedFov <= 0.0) {
			return 1.0;
		}

		double ratio = Math.tan(Math.toRadians(zoomedFov) / 2.0) / Math.tan(Math.toRadians(baseFov) / 2.0);
		return ratio * Modules.ZOOM_SENSITIVITY.get();
	}

	// --- Third person crosshair ----------------------------------------------------------------------------

	/** Third Person's crosshair: shown in the back view, where the camera looks the same way as the player. */
	public static boolean thirdPersonCrosshair(final Minecraft minecraft) {
		return Modules.THIRD_PERSON.enabled() && Modules.THIRD_PERSON_CROSSHAIR.get() && !freelook && !freecam
			&& minecraft.options.getCameraType() == CameraType.THIRD_PERSON_BACK;
	}

	/**
	 * Where the player should aim so it hits what is in the middle of the screen. Without a shoulder offset the
	 * camera is straight behind the player and the two already line up, so this returns null.
	 */
	public static @Nullable Vec3 thirdPersonAimTarget(final Minecraft minecraft, final float partialTicks) {
		if (!thirdPersonCrosshair(minecraft) || Modules.THIRD_PERSON_SHOULDER.get() == 0.0 || minecraft.level == null || minecraft.player == null) {
			return null;
		}

		LocalPlayer player = minecraft.player;
		Vec3 camera = minecraft.gameRenderer.mainCamera().position();
		Vec3 direction = player.getViewVector(partialTicks);
		// Start level with the player, not at the camera: the camera can sit inside a wall behind you.
		Vec3 from = camera.add(direction.scale(Math.max(0.0, player.getEyePosition(partialTicks).subtract(camera).dot(direction))));
		Vec3 to = from.add(direction.scale(128.0));
		BlockHitResult block = minecraft.level.clip(new ClipContext(from, to, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
		if (block.getType() != HitResult.Type.MISS) {
			to = block.getLocation();
		}

		// A mob or player under the crosshair counts too, so you hit what you aim at.
		EntityHitResult entity = ProjectileUtil.getEntityHitResult(
			player, from, to, new AABB(from, to).inflate(1.0), target -> !target.isSpectator() && target.isPickable(), from.distanceToSqr(to)
		);
		return entity != null ? entity.getLocation() : to;
	}

	// --- Freelook ------------------------------------------------------------------------------------------

	public static boolean freelook() {
		return freelook;
	}

	public static float lookYaw() {
		return lookYaw;
	}

	public static float lookPitch() {
		return lookPitch;
	}

	// --- Freecam -------------------------------------------------------------------------------------------

	public static boolean freecam() {
		return freecam;
	}

	/** Moves the free camera from the movement keys; called once per tick instead of moving the player. */
	public static void moveFreecam(final Input keys) {
		camPosOld = camPos;
		float forward = (keys.forward() ? 1 : 0) - (keys.backward() ? 1 : 0);
		float strafe = (keys.left() ? 1 : 0) - (keys.right() ? 1 : 0);
		float up = (keys.jump() ? 1 : 0) - (keys.shift() ? 1 : 0);
		if (forward == 0 && strafe == 0 && up == 0) {
			return;
		}

		double speed = 0.6 * Modules.FREECAM_SPEED.get() * (keys.sprint() ? 2.0 : 1.0);
		Vec3 look = Vec3.directionFromRotation(camPitch, camYaw);
		Vec3 left = Vec3.directionFromRotation(0.0F, camYaw - 90.0F);
		Vec3 move = look.scale(forward).add(left.scale(strafe)).add(0.0, up, 0.0);
		if (move.lengthSqr() > 1.0E-6) {
			camPos = camPos.add(move.normalize().scale(speed));
		}
	}

	public static Vec3 freecamPosition(final float partialTicks) {
		return camPosOld.lerp(camPos, partialTicks);
	}

	public static float freecamYaw() {
		return camYaw;
	}

	public static float freecamPitch() {
		return camPitch;
	}
}
