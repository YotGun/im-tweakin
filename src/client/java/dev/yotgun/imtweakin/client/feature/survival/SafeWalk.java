package dev.yotgun.imtweakin.client.feature.survival;

import dev.yotgun.imtweakin.client.config.Choices.SafeWalkMode;
import dev.yotgun.imtweakin.client.config.Modules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;

/**
 * Safe Walk in Sneak mode: holds sneak for you while the way you are walking would take you off the edge of a
 * block, so vanilla's own sneaking stops you there (and you slow down, like a real sneak). Walk away from the edge
 * and sneak lets go again. Stop mode is {@code PlayerSafeWalkMixin}.
 */
public final class SafeWalk {
	/** How far ahead of this tick's movement to look, so sneak is on before the step that would go over. */
	private static final double LOOK_AHEAD = 1.5;
	/** Roughly how far the movement keys push the player in one tick. */
	private static final double INPUT_PUSH = 0.15;

	private SafeWalk() {
	}

	/** Whether sneak should be pressed this tick; {@code move} is the movement keys (x left, y forward). */
	public static boolean shouldSneak(final Vec2 move) {
		if (!Modules.SAFE_WALK.enabled() || !Modules.SAFE_WALK_MODE.is(SafeWalkMode.SNEAK)) {
			return false;
		}

		LocalPlayer player = Minecraft.getInstance().player;
		if (player == null || !player.onGround() || player.getAbilities().flying || player.isPassenger() || player.isInWater()
			|| player.onClimbable()) {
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

		if (dx == 0.0 && dz == 0.0) {
			return false;
		}

		return canFall(player, dx * LOOK_AHEAD, dz * LOOK_AHEAD);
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
