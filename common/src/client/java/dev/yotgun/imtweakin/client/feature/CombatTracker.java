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
 * Clicks per second, combo, reach and the last target, for the keystrokes, combo/reach and target info HUD elements.
 *
 * <p>Hits are confirmed by the server's damage event matching a recent direct attack, so fire ticks, thorns, and
 * sweeping collateral never inflate the combo, and click deques are pruned continuously to avoid leaks.
 */
public final class CombatTracker {
	private static final long CPS_WINDOW_MS = 1000L;
	/** How long after swinging a damage event still counts as that swing's hit. */
	private static final int HIT_CONFIRM_TICKS = 20;

	private static final ArrayDeque<Long> LEFT_CLICKS = new ArrayDeque<>();
	private static final ArrayDeque<Long> RIGHT_CLICKS = new ArrayDeque<>();

	private static int tick;
	private static int combo;
	private static int comboTargetId = -1;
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
		if (!Modules.KEYSTROKES.enabled() || !Modules.KEYSTROKES_MOUSE.get() || !Modules.KEYSTROKES_CPS.get()) {
			return;
		}
		long now = Util.getMillis();
		if (button == InputConstants.MOUSE_BUTTON_LEFT) {
			LEFT_CLICKS.addLast(now);
			prune(LEFT_CLICKS, now);
		} else if (button == InputConstants.MOUSE_BUTTON_RIGHT) {
			RIGHT_CLICKS.addLast(now);
			prune(RIGHT_CLICKS, now);
		}
	}

	/** The local player swung at {@code entity}. */
	public static void attack(final Player player, final Entity entity) {
		if (!Modules.COMBO_REACH.enabled() && !Modules.TARGET_INFO.enabled()) {
			return;
		}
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
		if (!Modules.COMBO_REACH.enabled()) {
			return;
		}
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.player == null) {
			return;
		}

		int self = minecraft.player.getId();
		if (packet.entityId() == self) {
			combo = 0;
		} else if (packet.sourceCauseId() == self && packet.sourceDirectId() == self) {
			// Only count direct hits matching our pending swing target so fire, sweeping collateral, and thorns don't inflate combo.
			if (packet.entityId() == pendingTargetId && tick - pendingTick <= HIT_CONFIRM_TICKS) {
				if (comboTargetId != packet.entityId()) {
					combo = 0;
					comboTargetId = packet.entityId();
				}
				combo++;
				lastHitTick = tick;
				reach = pendingReach;
				pendingTargetId = -1;
			}
		}
	}

	public static void tick(final Minecraft minecraft) {
		if (!Modules.KEYSTROKES.enabled() && !Modules.COMBO_REACH.enabled() && !Modules.TARGET_INFO.enabled()) {
			if (pendingTargetId != -1 || target != null || !LEFT_CLICKS.isEmpty() || !RIGHT_CLICKS.isEmpty() || comboTargetId != -1) {
				reset();
			}
			return;
		}
		tick++;
		long now = Util.getMillis();
		prune(LEFT_CLICKS, now);
		prune(RIGHT_CLICKS, now);

		if (minecraft.player == null || minecraft.level == null) {
			reset();
			return;
		}

		if (tick - lastHitTick > Modules.COMBO_REACH_RESET.get() * 20.0) {
			combo = 0;
			comboTargetId = -1;
			reach = -1.0;
		}

		if (target != null && (target.isRemoved() || target.level() != minecraft.level)) {
			target = null;
		}
	}

	public static void reset() {
		LEFT_CLICKS.clear();
		RIGHT_CLICKS.clear();
		combo = 0;
		comboTargetId = -1;
		reach = -1.0;
		pendingTargetId = -1;
		target = null;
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

	/** Whether a confirmed hit happened within the configured combo reset window. */
	public static boolean hasRecentHit() {
		return combo > 0 || reach >= 0.0;
	}

	/** The last living entity the player swung at, if it was within {@code timeoutTicks}. */
	public static @Nullable LivingEntity target(final int timeoutTicks) {
		return target != null && tick - targetTick <= timeoutTicks ? target : null;
	}

	private static int count(final ArrayDeque<Long> clicks) {
		prune(clicks, Util.getMillis());
		return clicks.size();
	}

	private static void prune(final ArrayDeque<Long> clicks, final long now) {
		long cutoff = now - CPS_WINDOW_MS;
		while (!clicks.isEmpty() && clicks.peekFirst() < cutoff) {
			clicks.removeFirst();
		}
	}

	private static Vec3 closestPoint(final AABB box, final Vec3 point) {
		return new Vec3(
			Math.clamp(point.x, box.minX, box.maxX),
			Math.clamp(point.y, box.minY, box.maxY),
			Math.clamp(point.z, box.minZ, box.maxZ)
		);
	}
}
