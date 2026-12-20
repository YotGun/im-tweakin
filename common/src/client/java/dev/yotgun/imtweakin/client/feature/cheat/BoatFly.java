package dev.yotgun.imtweakin.client.feature.cheat;

import dev.yotgun.imtweakin.client.config.Modules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;

/**
 * Boat Fly (from Meteor Client): a boat you steer flies where you look. Forward and back (and strafing) move it,
 * jump rises and sprint sinks.
 */
public final class BoatFly {
	private BoatFly() {
	}

	/** The movement for the boat this tick, given the movement vanilla worked out. */
	public static Vec3 movement(final AbstractBoat boat, final Vec3 vanilla) {
		if (!boat.level().isClientSide()) {
			return vanilla;
		}
		Minecraft minecraft = Minecraft.getInstance();
		LocalPlayer player = minecraft.player;
		if (!Modules.BOAT_FLY.enabled() || player == null || boat.getControllingPassenger() != player) {
			return vanilla;
		}

		boat.setYRot(player.getYRot());
		Vec2 move = player.input.getMoveVector();
		double speed = Modules.BOAT_FLY_SPEED.get() / 20.0;
		double forward = move.y * speed;
		double strafe = move.x * speed;
		float yaw = player.getYRot() * Mth.DEG_TO_RAD;
		double sin = Mth.sin(yaw);
		double cos = Mth.cos(yaw);
		double x = strafe * cos - forward * sin;
		double z = forward * cos + strafe * sin;

		Input keys = player.input.keyPresses;
		double vertical = Modules.BOAT_FLY_VERTICAL.get() / 20.0;
		double y = keys.jump() == keys.sprint() ? 0.0 : keys.jump() ? vertical : -vertical;
		Vec3 movement = new Vec3(x, y, z);
		boat.setDeltaMovement(movement);
		return movement;
	}
}
