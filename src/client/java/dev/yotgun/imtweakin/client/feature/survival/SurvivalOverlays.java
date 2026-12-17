package dev.yotgun.imtweakin.client.feature.survival;

import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.mixin.BlockItemInvoker;
import dev.yotgun.imtweakin.client.mixin.BeaconBlockEntityAccessor;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.util.ARGB;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BeaconBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.block.entity.EnderChestBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * World overlays for survival, drawn with vanilla's gizmos like the light overlay: block placement preview
 * (#69), beacon range (#70) and container highlight (#71). Block entities are only rescanned once a second.
 */
public final class SurvivalOverlays {
	private static final int RESCAN_TICKS = 20;
	/** Beacons up to 50 blocks of range away can still reach the player. */
	private static final int BEACON_SCAN_RADIUS = 64;

	private static final List<BlockPos> CONTAINERS = new ArrayList<>();
	private static final List<Beacon> BEACONS = new ArrayList<>();
	private static int ticksUntilScan;
	/** The level the lists were made in; a new one (another dimension or world) is scanned right away. */
	private static @Nullable ClientLevel scanned;

	private SurvivalOverlays() {
	}

	public static void tick(final Minecraft minecraft) {
		boolean containers = Modules.CONTAINER_HIGHLIGHT.enabled();
		boolean beacons = Modules.BEACON_RANGE.enabled();
		if (minecraft.level == null || minecraft.player == null || !containers && !beacons) {
			CONTAINERS.clear();
			BEACONS.clear();
			ticksUntilScan = 0;
			scanned = null;
			return;
		}

		if (--ticksUntilScan <= 0 || scanned != minecraft.level) {
			ticksUntilScan = RESCAN_TICKS;
			scanned = minecraft.level;
			scan(minecraft.level, minecraft.player.blockPosition(), containers, beacons);
		}
	}

	private static void scan(final ClientLevel level, final BlockPos center, final boolean containers, final boolean beacons) {
		CONTAINERS.clear();
		BEACONS.clear();
		int containerRange = Modules.CONTAINER_HIGHLIGHT_RANGE.getInt();
		int radius = beacons ? BEACON_SCAN_RADIUS : containerRange;
		int minChunkX = SectionPos.blockToSectionCoord(center.getX() - radius);
		int maxChunkX = SectionPos.blockToSectionCoord(center.getX() + radius);
		int minChunkZ = SectionPos.blockToSectionCoord(center.getZ() - radius);
		int maxChunkZ = SectionPos.blockToSectionCoord(center.getZ() + radius);
		double containerRangeSqr = (double) containerRange * containerRange;
		for (int chunkX = minChunkX; chunkX <= maxChunkX; chunkX++) {
			for (int chunkZ = minChunkZ; chunkZ <= maxChunkZ; chunkZ++) {
				LevelChunk chunk = level.getChunkSource().getChunkNow(chunkX, chunkZ);
				if (chunk == null) {
					continue;
				}

				for (BlockEntity blockEntity : chunk.getBlockEntities().values()) {
					BlockPos pos = blockEntity.getBlockPos();
					if (containers && isContainer(blockEntity) && pos.distSqr(center) <= containerRangeSqr) {
						CONTAINERS.add(pos);
					} else if (beacons && blockEntity instanceof BeaconBlockEntity beacon) {
						int levels = ((BeaconBlockEntityAccessor) beacon).imtweakin$levels();
						if (levels > 0) {
							BEACONS.add(new Beacon(pos, levels));
						}
					}
				}
			}
		}
	}

	private static boolean isContainer(final BlockEntity blockEntity) {
		return blockEntity instanceof ChestBlockEntity // also trapped chests
			|| blockEntity instanceof BarrelBlockEntity
			|| blockEntity instanceof ShulkerBoxBlockEntity
			|| blockEntity instanceof EnderChestBlockEntity
			|| blockEntity instanceof HopperBlockEntity
			|| blockEntity instanceof DispenserBlockEntity; // also droppers
	}

	/** Called while the level is extracted for rendering, with the other world overlays. */
	public static void emit(final Minecraft minecraft) {
		PlacementGhost.clear();
		ClientLevel level = minecraft.level;
		if (level == null) {
			return;
		}

		// The lists are from the last scan; skip anything broken since, and everything from another level.
		boolean current = level == scanned;

		if (Modules.CONTAINER_HIGHLIGHT.enabled()) {
			int color = Modules.CONTAINER_HIGHLIGHT_COLOR.get();
			GizmoStyle style = GizmoStyle.strokeAndFill(ARGB.opaque(color), 2.0F, color);
			for (BlockPos pos : current ? CONTAINERS : List.<BlockPos>of()) {
				BlockState state = level.getBlockState(pos);
				if (!state.hasBlockEntity()) {
					continue;
				}

				VoxelShape shape = state.getShape(level, pos);
				AABB box = shape.isEmpty() ? new AABB(pos) : shape.bounds().move(pos);
				// Through walls, so chests behind a wall can be found.
				Gizmos.cuboid(box, style).setAlwaysOnTop();
			}
		}

		if (Modules.BEACON_RANGE.enabled()) {
			int color = Modules.BEACON_RANGE_COLOR.get();
			for (Beacon beacon : current ? BEACONS : List.<Beacon>of()) {
				if (!(level.getBlockEntity(beacon.pos) instanceof BeaconBlockEntity)) {
					continue;
				}

				// The same box vanilla gives effects to: the range around the beacon, up to the top of the world.
				int range = beacon.levels * 10 + 10;
				AABB box = new AABB(beacon.pos).inflate(range).expandTowards(0.0, level.getHeight(), 0.0);
				box = box.setMaxY(Math.min(box.maxY, level.getMaxY() + 1.0));
				Gizmos.cuboid(box, GizmoStyle.stroke(ARGB.opaque(color), 2.0F));
				Gizmos.rect(
					new Vec3(box.minX, beacon.pos.getY() + 0.02, box.minZ),
					new Vec3(box.maxX, beacon.pos.getY() + 0.02, box.maxZ),
					Direction.UP,
					GizmoStyle.fill(ARGB.color(Math.min(ARGB.alpha(color), 40), color))
				);
			}
		}

		if (Modules.PLACEMENT_PREVIEW.enabled()) {
			emitPlacement(minecraft, level);
		}
	}

	private static void emitPlacement(final Minecraft minecraft, final ClientLevel level) {
		LocalPlayer player = minecraft.player;
		if (player == null || player.isSpectator() || !(minecraft.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) {
			return;
		}

		InteractionHand hand = InteractionHand.MAIN_HAND;
		ItemStack stack = player.getMainHandItem();
		if (!(stack.getItem() instanceof BlockItem)) {
			hand = InteractionHand.OFF_HAND;
			stack = player.getOffhandItem();
			if (!(stack.getItem() instanceof BlockItem)) {
				return;
			}
		}

		// Right-clicking a block that opens or does something (a chest, a door) wouldn't place anything.
		BlockState clicked = level.getBlockState(hit.getBlockPos());
		if (!player.isSecondaryUseActive() && clicked.getMenuProvider(level, hit.getBlockPos()) != null) {
			return;
		}

		BlockItem item = (BlockItem) stack.getItem();
		BlockPlaceContext context = item.updatePlacementContext(new BlockPlaceContext(player, hand, stack, hit));
		if (context == null || !context.canPlace()) {
			return;
		}

		// Ask the item, not its block: a sign or torch aimed at a wall places the wall version.
		BlockState state = ((BlockItemInvoker) item).imtweakin$getPlacementState(context);
		BlockPos pos = context.getClickedPos();
		if (state == null || !state.canSurvive(level, pos)) {
			return;
		}

		VoxelShape shape = state.getShape(level, pos);
		if (shape.isEmpty()) {
			return;
		}

		float opacity = Modules.PLACEMENT_PREVIEW_OPACITY.getFloat();
		if (PlacementGhost.set(level, state, pos, opacity)) {
			return;
		}

		// Blocks drawn by a block entity renderer (chests, signs) have no model to show, so outline their shape.
		GizmoStyle style = GizmoStyle.strokeAndFill(ARGB.white(opacity), 1.5F, ARGB.white(opacity * 0.5F));
		for (AABB box : shape.toAabbs()) {
			Gizmos.cuboid(box.move(pos), style);
		}
	}

	private record Beacon(BlockPos pos, int levels) {
	}
}
