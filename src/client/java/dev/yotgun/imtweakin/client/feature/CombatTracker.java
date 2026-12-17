package dev.yotgun.imtweakin.client.feature;

import com.mojang.blaze3d.platform.InputConstants;
import dev.yotgun.imtweakin.client.config.Modules;
import java.util.ArrayDeque;
import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.game.ClientboundDamageEventPacket;
import net.minecraft.util.Util;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Clicks per second, combo, reach and the last target, for the CPS, keystrokes, combo/reach and target info
 * HUD elements.
 *
 * <p>Hits are confirmed by the server's damage event (sent to every client that can see the entity), so the
 * combo only counts hits that actually did damage, and this works the same in singleplayer and multiplayer.
 */
public final class CombatTracker {
	private static final long CPS_WINDOW_MS = 1000L;
	/** How long after swinging a damage event still counts as that swing's hit. */
	private static final int HIT_CONFIRM_TICKS = 20;

	private static final ArrayDeque<Long> LEFT_CLICKS = new ArrayDeque<>();
	private static final ArrayDeque<Long> RIGHT_CLICKS = new ArrayDeque<>();

	private static int tick;
	private static int combo;
	private static int lastHitTick = Integer.MIN_VALUE / 2;
	private static double reach = -1.0;
	private static int pendingTargetId = -1;
	private static int pendingTick;
	private static double pendingReach;
	private static @Nullable LivingEntity target;
	private static int targetTick;

	private CombatTracker() {
	}

	// ---- Events ----

	/** A mouse button was pressed with no screen open. */
	public static void click(final int button) {
		if (button == InputConstants.MOUSE_BUTTON_LEFT) {
			LEFT_CLICKS.addLast(Util.getMillis());
		} else if (button == InputConstants.MOUSE_BUTTON_RIGHT) {
			RIGHT_CLICKS.addLast(Util.getMillis());
		}
	}

	/** The local player swung at {@code entity}. */
	public static void attack(final Player player, final Entity entity) {
		Minecraft minecraft = Minecraft.getInstance();
		Vec3 eye = player.getEyePosition();
		Vec3 point = minecraft.hitResult instanceof EntityHitResult hit && hit.getEntity() == entity
			? hit.getLocation()
			: closestPoint(entity.getBoundingBox(), eye);
		pendingTargetId = entity.getId();
		pendingTick = tick;
		pendingReach = eye.distanceTo(point);
		if (entity instanceof LivingEntity living) {
			target = living;
			targetTick = tick;
		}
	}

	public static void damage(final ClientboundDamageEventPacket packet) {
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.player == null) {
			return;
		}

		int self = minecraft.player.getId();
		if (packet.entityId() == self) {
			combo = 0;
		} else if (packet.sourceCauseId() == self) {
			combo++;
			lastHitTick = tick;
			if (packet.entityId() == pendingTargetId && tick - pendingTick <= HIT_CONFIRM_TICKS) {
				reach = pendingReach;
				pendingTargetId = -1;
			}
		}
	}

	public static void tick(final Minecraft minecraft) {
		tick++;
		if (tick - lastHitTick > Modules.COMBO_REACH_RESET.get() * 20.0) {
			combo = 0;
			reach = -1.0;
		}

		if (target != null && (target.isRemoved() || minecraft.level == null || target.level() != minecraft.level)) {
			target = null;
		}
	}

	// ---- Queries ----

	public static int leftCps() {
		return count(LEFT_CLICKS);
	}

	public static int rightCps() {
		return count(RIGHT_CLICKS);
	}

	public static int combo() {
		return combo;
	}

	/** Distance of the last confirmed hit in blocks, or a negative number if there is none recently. */
	public static double reach() {
		return reach;
	}

	/** The last living entity the player swung at, if it was within {@code timeoutTicks}. */
	public static @Nullable LivingEntity target(final int timeoutTicks) {
		return target != null && tick - targetTick <= timeoutTicks ? target : null;
	}

	private static int count(final ArrayDeque<Long> clicks) {
		long cutoff = Util.getMillis() - CPS_WINDOW_MS;
		while (!clicks.isEmpty() && clicks.peekFirst() < cutoff) {
			clicks.removeFirst();
		}

		return clicks.size();
	}

	private static Vec3 closestPoint(final AABB box, final Vec3 point) {
		return new Vec3(
			Math.clamp(point.x, box.minX, box.maxX),
			Math.clamp(point.y, box.minY, box.maxY),
			Math.clamp(point.z, box.minZ, box.maxZ)
		);
	}
}
