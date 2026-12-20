package dev.yotgun.imtweakin.client.feature.render;

import dev.yotgun.imtweakin.client.config.Modules;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;

/**
 * Item Physics: dropped items lie on the ground instead of floating and spinning (see
 * {@code ItemEntityRendererMixin}). While an item is in the air (thrown, dropped or popped out of a broken block)
 * it tumbles end over end, faster the faster it moves, and once it lands it rolls over onto its nearest resting
 * side instead of snapping flat.
 *
 * <p>The tumble angle is kept on the item entity itself and advanced every frame, so it carries on smoothly from
 * where it was rather than being worked out from the item's age.
 */
public final class ItemPhysics {
	/** Degrees per tick at the slowest and fastest, at 100% spin. */
	private static final float MIN_SPEED = 12.0F;
	private static final float MAX_SPEED = 40.0F;

	private ItemPhysics() {
	}

	/** Added to {@link ItemEntity} by a mixin: the tumble angle and when it was last advanced. */
	public interface Tumbling {
		float imtweakin$spin();

		void imtweakin$setSpin(float spin);

		float imtweakin$lastAge();

		void imtweakin$setLastAge(float age);
	}

	/** Added to the item's render state by a mixin: the tumble angle for this frame, in degrees. */
	public interface SpinState {
		float imtweakin$spin();

		void imtweakin$setSpin(float spin);

		/** On the ground or in water: only then is the item raised so it doesn't dip into the ground. */
		boolean imtweakin$resting();

		void imtweakin$setResting(boolean resting);
	}

	/** Items thin enough to lie flat, like ingots; anything thicker (blocks) sits on its base. */
	public static boolean flat(final AABB box) {
		return box.getZsize() <= 0.0625F;
	}

	/** Advances the item's tumble to this frame and returns the angle to draw it at, in degrees. */
	public static float update(final ItemEntity entity, final float partialTicks, final boolean flat) {
		Tumbling tumbling = (Tumbling) entity;
		float strength = Modules.ITEM_PHYSICS_SPIN.getFloat();
		if (strength <= 0.0F) {
			tumbling.imtweakin$setLastAge(-1.0F);
			return 0.0F;
		}

		float age = entity.tickCount + partialTicks;
		float last = tumbling.imtweakin$lastAge();
		tumbling.imtweakin$setLastAge(age);
		boolean resting = entity.onGround();
		boolean inWater = entity.isInWater() && !resting;
		float spin = tumbling.imtweakin$spin();
		if (last < 0.0F) {
			// First time this item is drawn: already lying there, or a random angle if it is still flying.
			spin = resting ? 0.0F : entity.bobOffs * Mth.RAD_TO_DEG;
			tumbling.imtweakin$setSpin(spin);
			return spin;
		}

		float ticks = Math.clamp(age - last, 0.0F, 4.0F);
		if (inWater) {
			// Gentle buoyant bobbing tilt in water instead of snapping flat, wrapping cleanly across 0/360.
			float target = Mth.sin(age * 0.15F + entity.bobOffs) * 18.0F;
			float factor = 1.0F - (float) Math.pow(0.85, ticks);
			spin += Mth.wrapDegrees(target - spin) * factor;
		} else if (!resting) {
			float speed = Math.clamp((float) entity.getDeltaMovement().length() * 120.0F, MIN_SPEED, MAX_SPEED) * strength;
			// Half the items tumble forwards, half backwards.
			spin += (entity.bobOffs > Mth.PI ? -speed : speed) * ticks;
		} else {
			float side = flat ? 180.0F : 90.0F;
			float target = Math.round(spin / side) * side;
			// Frame-rate independent exponential decay toward the nearest flat side.
			float factor = 1.0F - (float) Math.pow(0.7, ticks);
			spin += (target - spin) * factor;
			if (Math.abs(target - spin) < 0.5F) {
				spin = target;
			}
		}

		spin %= 360.0F;
		tumbling.imtweakin$setSpin(spin);
		return spin;
	}

	/**
	 * How far to raise the item so no part of it dips into the ground while it is turned {@code spin} degrees
	 * away from lying still.
	 */
	public static float lift(final AABB box, final float spin, final boolean flat) {
		if (spin == 0.0F) {
			return 0.0F;
		}

		// The item turns around its middle, so it needs raising by how much taller it is at this angle than lying
		// still. Lying flat, the model's depth is its height and its height lies along the ground.
		float sin = Math.abs(Mth.sin(spin * Mth.DEG_TO_RAD));
		float cos = Math.abs(Mth.cos(spin * Mth.DEG_TO_RAD));
		float halfHeight = (float) box.getYsize() / 2.0F;
		float halfDepth = (float) box.getZsize() / 2.0F;
		float rest = flat ? halfDepth : halfHeight;
		float across = flat ? halfHeight : halfDepth;
		return Math.max(0.0F, rest * cos + across * sin - rest);
	}
}
