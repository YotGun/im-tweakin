package dev.yotgun.imtweakin.client.feature.cheat;

import dev.yotgun.imtweakin.client.config.Modules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Air Place (from Meteor Client): with a block in hand and nothing under the crosshair, right click places it in mid
 * air, at the set distance in front of you. An outline shows where it will go.
 */
public final class AirPlace {
	private static final int OUTLINE = 0xFFFFFFFF;

	private AirPlace() {
	}

	/** Where a block would be placed in the air right now, or {@code null}. */
	public static @Nullable BlockPos target(final Minecraft minecraft) {
		LocalPlayer player = minecraft.player;
		if (!Modules.AIR_PLACE.enabled() || player == null || minecraft.level == null || player.isSpectator()
			|| dev.yotgun.imtweakin.client.feature.CameraControl.freecam()
			|| minecraft.hitResult == null || minecraft.hitResult.getType() != HitResult.Type.MISS
			|| !(holdsBlock(player, InteractionHand.MAIN_HAND) || holdsBlock(player, InteractionHand.OFF_HAND))) {
			return null;
		}

		Vec3 eye = player.getEyePosition();
		BlockPos pos = BlockPos.containing(eye.add(player.getViewVector(1.0F).scale(Modules.AIR_PLACE_RANGE.get())));
		return minecraft.level.getBlockState(pos).canBeReplaced()
			&& minecraft.level.isInWorldBounds(pos)
			&& minecraft.level.getWorldBorder().isWithinBounds(pos) ? pos : null;
	}

	private static boolean holdsBlock(final LocalPlayer player, final InteractionHand hand) {
		return player.getItemInHand(hand).getItem() instanceof BlockItem;
	}

	/** Called as right click starts: aims it at the air block, so vanilla places there. */
	public static @Nullable BlockHitResult forHand(Minecraft minecraft, InteractionHand hand) {
		BlockPos pos = target(minecraft);
		if (pos == null || minecraft.player == null || !holdsBlock(minecraft.player, hand)) {
			return null;
		}
		return hit(pos, Direction.orderedByNearest(minecraft.player)[0].getOpposite());
	}

	static BlockHitResult hit(final BlockPos pos, final Direction face) {
		Vec3 location = Vec3.atCenterOf(pos).add(face.getStepX() * 0.5, face.getStepY() * 0.5, face.getStepZ() * 0.5);
		return new BlockHitResult(location, face, pos, false);
	}

	/** Draws the outline of where the block will go. Called with the other world overlays. */
	public static void emit(final Minecraft minecraft) {
		if (!Modules.AIR_PLACE_OUTLINE.get()) {
			return;
		}

		BlockPos pos = target(minecraft);
		if (pos != null) {
			Gizmos.cuboid(new AABB(pos), GizmoStyle.stroke(OUTLINE, 2.0F));
		}
	}
}
