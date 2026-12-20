package dev.yotgun.imtweakin.client.feature.survival;

import dev.yotgun.imtweakin.client.config.Choices.SafeWalkMode;
import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.feature.inventory.ClickPacer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;

/**
 * Safe Walk in Sneak mode (and Stop mode when Server Compatibility is on): holds sneak for you while walking
 * toward an edge. Uses multi-step lookahead + axis checks so 1-block holes are never skipped, and a short
 * un-sneak hold delay so diagonal edges don't flicker.
 */
public final class SafeWalk {
	/** Roughly how far the movement keys push the player in one tick. */
	private static final double INPUT_PUSH = 0.15;
	/** Ticks to keep sneaking after leaving an edge so diagonal walking doesn't rapidly toggle sneak. */
	private static final int UNSNEAK_HOLD_TICKS = 3;
	private static int holdTicks;

	private SafeWalk() {
	}

	/** Whether sneak should be pressed this tick; {@code move} is the movement keys (x left, y forward). */
	public static boolean shouldSneak(final Vec2 move) {
		if (dev.yotgun.imtweakin.client.feature.CameraControl.freecam()) {
			holdTicks = 0;
			return false;
		}
		boolean active = Modules.SAFE_WALK.enabled()
			&& (Modules.SAFE_WALK_MODE.is(SafeWalkMode.SNEAK) || ClickPacer.isServerCompat())
			|| ClickPacer.isServerCompat() && dev.yotgun.imtweakin.client.feature.cheat.Scaffold.safeWalk();
		if (!active) {
			holdTicks = 0;
			return false;
		}

		LocalPlayer player = Minecraft.getInstance().player;
		if (player == null || !player.onGround() || player.getAbilities().flying || player.isPassenger() || player.isInWater()
			|| player.onClimbable()) {
			holdTicks = 0;
			return false;
		}

		Vec3 velocity = player.getDeltaMovement();
		double dx = velocity.x;
		double dz = velocity.z;
		if (move.x != 0.0F || move.y != 0.0F) {
			// The same turn vanilla uses to make the movement keys into a direction in the world.
			float yaw = player.getYRot() * Mth.DEG_TO_RAD;
			float sin = Mth.sin(yaw);
			float cos = Mth.cos(yaw);
			dx += (move.x * cos - move.y * sin) * INPUT_PUSH;
			dz += (move.y * cos + move.x * sin) * INPUT_PUSH;
		}

		if (Math.abs(dx) < 1.0E-4 && Math.abs(dz) < 1.0E-4) {
			if (holdTicks > 0) {
				holdTicks--;
				return true;
			}
			return false;
		}

		// Sample multiple steps along the trajectory AND per-axis projections so narrow 1-block holes are caught.
		boolean nearEdge = canFall(player, dx * 0.4, dz * 0.4)
			|| canFall(player, dx * 0.85, dz * 0.85)
			|| canFall(player, dx * 1.35, dz * 1.35)
			|| (Math.abs(dx) > 1.0E-4 && canFall(player, dx * 1.1, 0.0))
			|| (Math.abs(dz) > 1.0E-4 && canFall(player, 0.0, dz * 1.1));

		if (nearEdge) {
			holdTicks = UNSNEAK_HOLD_TICKS;
			return true;
		}

		if (holdTicks > 0) {
			holdTicks--;
			return true;
		}

		return false;
	}

	/** Vanilla's edge test: nothing to stand on within a step down after moving by (dx, dz). */
	private static boolean canFall(final LocalPlayer player, final double dx, final double dz) {
		AABB box = player.getBoundingBox();
		return player.level().noCollision(player, new AABB(
			box.minX + 1.0E-7 + dx, box.minY - player.maxUpStep() - 1.0E-7, box.minZ + 1.0E-7 + dz,
			box.maxX - 1.0E-7 + dx, box.minY, box.maxZ - 1.0E-7 + dz
		));
	}
}
