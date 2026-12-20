package dev.yotgun.imtweakin.client.feature;

import dev.yotgun.imtweakin.client.config.Choices.LightOverlayMode;
import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.feature.cheat.AirPlace;
import dev.yotgun.imtweakin.client.feature.cheat.BlockHighlights;
import dev.yotgun.imtweakin.client.feature.misc.Breadcrumbs;
import dev.yotgun.imtweakin.client.feature.misc.Trajectories;
import dev.yotgun.imtweakin.client.feature.survival.RadiusOverlays;
import dev.yotgun.imtweakin.client.feature.survival.SurvivalOverlays;
import dev.yotgun.imtweakin.client.feature.survival.Waypoints;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalLong;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * In-world overlays drawn with vanilla's gizmos (the same thing the F3 debug renderers use):
 * the Light Overlay (#38) and the Seed Map's slime chunk outline (#39).
 *
 * <p>Gizmos go through vanilla's own render pipeline, so this works with Sodium and other renderers.
 * Light marks pre-allocate their Vec3 endpoints during the periodic scan so per-frame rendering allocates nothing.
 */
public final class WorldOverlays {
	private static final int RED = 0xFFFF3030;
	private static final int YELLOW = 0xFFFFE030;
	private static final int GREEN = 0xFF40FF40;
	private static final int SLIME_STROKE = 0xFF40E040;
	private static final int SLIME_FILL = 0x3040E040;
	private static final int MAX_MARKS = 3000;
	private static final int MAX_NUMBERS = 1200;
	private static final int RESCAN_TICKS = 10;
	private static final long SLIME_SALT = 987234911L;
	private static final String[] LIGHT_LABELS = {
		"0", "1", "2", "3", "4", "5", "6", "7", "8", "9", "10", "11", "12", "13", "14", "15"
	};

	private static final List<Mark> MARKS = new ArrayList<>();
	private static int ticksUntilScan;
	private static int nextCheck;
	private static BlockPos scanCenter;
	private static ClientLevel scanLevel;
	private static final List<Mark> building = new ArrayList<>();
	private static @Nullable String parsedSeedText;
	private static OptionalLong parsedSeed = OptionalLong.empty();

	private WorldOverlays() {
	}

	public static void tick(final Minecraft minecraft) {
		if (!Modules.LIGHT_OVERLAY.enabled() || minecraft.level == null || minecraft.getCameraEntity() == null) {
			MARKS.clear();
			building.clear();
			scanLevel = null;
			nextCheck = ticksUntilScan = 0;
			return;
		}

		if (minecraft.level != scanLevel) {
			MARKS.clear();
			nextCheck = ticksUntilScan = 0;
			scanLevel = minecraft.level;
		}
		if (nextCheck == 0) {
			if (--ticksUntilScan > 0 || !dev.yotgun.imtweakin.client.feature.world.OreLight.diagnosticsReady(scanLevel)) {
				return;
			}
			scanCenter = minecraft.getCameraEntity().blockPosition().immutable();
			building.clear();
		}
		if (scanLight(scanLevel, scanCenter)) {
			MARKS.clear();
			MARKS.addAll(building);
			nextCheck = 0;
			ticksUntilScan = RESCAN_TICKS;
		}
	}

	/** Called while the level is extracted for rendering, right after vanilla's debug renderers. */
	public static void emit(final Frustum frustum, final double camX, final double camY, final double camZ, final float partialTicks) {
		Minecraft minecraft = Minecraft.getInstance();
		ClientLevel level = minecraft.level;
		Entity camera = minecraft.getCameraEntity();
		if (level == null || camera == null || minecraft.getConnection() == null) {
			return;
		}

		if (Modules.SEED_MAP_SLIME.get()) {
			emitSlimeChunks(level, camera);
		}

		if (Modules.LIGHT_OVERLAY.enabled()) {
			emitLight();
		}

		SurvivalOverlays.emit(minecraft);
		RadiusOverlays.emit(minecraft, partialTicks);
		Waypoints.emit(minecraft, camX, camY, camZ);
		Breadcrumbs.emit(minecraft);
		AirPlace.emit(minecraft);
		VillagerRefresh.preview(minecraft);
		BlockHighlights.emit(minecraft);
		Trajectories.emit(minecraft, partialTicks);
	}

	// --- Slime chunks -------------------------------------------------------------------------------------

	/** The seed to use: the real one in singleplayer, otherwise the one typed into the settings. */
	public static OptionalLong seed() {
		IntegratedServer server = Minecraft.getInstance().getSingleplayerServer();
		if (server != null) {
			return OptionalLong.of(server.getWorldGenSettings().options().seed());
		}

		String text = Modules.SEED_MAP_SEED.get().trim();
		if (!text.equals(parsedSeedText)) {
			parsedSeedText = text;
			parsedSeed = text.isEmpty() ? OptionalLong.empty() : WorldOptions.parseSeed(text);
		}

		return parsedSeed;
	}

	public static boolean isSlimeChunk(final long seed, final int chunkX, final int chunkZ) {
		return WorldgenRandom.seedSlimeChunk(chunkX, chunkZ, seed, SLIME_SALT).nextInt(10) == 0;
	}

	private static void emitSlimeChunks(final ClientLevel level, final Entity camera) {
		// Slimes only spawn in slime chunks in the Overworld.
		if (level.dimension() != Level.OVERWORLD) {
			return;
		}

		OptionalLong seed = seed();
		if (seed.isEmpty()) {
			return;
		}

		int cx = camera.getBlockX() >> 4;
		int cz = camera.getBlockZ() >> 4;
		double y = Math.floor(camera.getY()) + 0.02;
		for (int dx = -2; dx <= 2; dx++) {
			for (int dz = -2; dz <= 2; dz++) {
				if (isSlimeChunk(seed.getAsLong(), cx + dx, cz + dz)) {
					double x0 = (cx + dx) * 16.0;
					double z0 = (cz + dz) * 16.0;
					Gizmos.rect(new Vec3(x0, y, z0), new Vec3(x0 + 16.0, y, z0 + 16.0), Direction.UP, GizmoStyle.strokeAndFill(SLIME_STROKE, 2.0F, SLIME_FILL));
				}
			}
		}
	}

	// --- Light overlay ------------------------------------------------------------------------------------

	private static boolean scanLight(final ClientLevel level, final BlockPos center) {
		int index = 0;
		boolean all = Modules.LIGHT_OVERLAY_MODE.is(LightOverlayMode.ALL_BLOCKS);
		boolean nether = level.dimension() == Level.NETHER;
		int range = Modules.LIGHT_OVERLAY_RANGE.getInt();
		int vertical = Math.min(range / 2 + 2, 10);
		BlockPos.MutableBlockPos floor = new BlockPos.MutableBlockPos();
		BlockPos.MutableBlockPos space = new BlockPos.MutableBlockPos();
		BlockPos.MutableBlockPos head = new BlockPos.MutableBlockPos();
		int limit = all ? MAX_NUMBERS : MAX_MARKS;
		int minY = level.getMinY();
		int maxY = level.getMaxY() - 2;
		int checkedBlocks = 0;
		// Cap total scanned positions per tick so max range never causes a frame spike.
		int scanBudget = 32_000;

		// Nearest rings first, so the cap cuts off the far edge rather than one side.
		for (int r = 0; r <= range && building.size() < limit; r++) {
			for (int dx = -r; dx <= r; dx++) {
				for (int dz = -r; dz <= r; dz++) {
					if (Math.max(Math.abs(dx), Math.abs(dz)) != r || dx * dx + dz * dz > range * range) {
						continue;
					}

					int x = center.getX() + dx;
					int z = center.getZ() + dz;
					if (!level.getChunkSource().hasChunk(x >> 4, z >> 4)) {
						continue;
					}

					int yStart = Math.max(minY, center.getY() - vertical);
					int yEnd = Math.min(maxY, center.getY() + vertical);
					for (int y = yStart; y <= yEnd; y++) {
						if (index++ < nextCheck) {
							continue;
						}
						if (checkedBlocks++ >= scanBudget) {
							nextCheck = index - 1;
							return false;
						}
						floor.set(x, y, z);
						BlockState below = level.getBlockState(floor);
						if (below.isAir()) {
							continue;
						}

						space.set(x, y + 1, z);
						BlockState above = level.getBlockState(space);
						if (!NaturalSpawner.isValidEmptySpawnBlock(level, space, above, above.getFluidState(), EntityTypes.ZOMBIE)) {
							continue;
						}

						// Check 2-block headroom so 1-block gaps aren't marked spawnable for standard hostile mobs.
						head.set(x, y + 2, z);
						BlockState aboveHead = level.getBlockState(head);
						if (!all && !NaturalSpawner.isValidEmptySpawnBlock(level, head, aboveHead, aboveHead.getFluidState(), EntityTypes.ZOMBIE)) {
							continue;
						}

						boolean spawnFloor = below.isValidSpawn(level, floor, EntityTypes.ZOMBIE);
						if (all ? !spawnFloor && !below.isFaceSturdy(level, floor, Direction.UP) : !spawnFloor) {
							continue;
						}

						int block = level.getBrightness(LightLayer.BLOCK, space);
						int sky = level.getBrightness(LightLayer.SKY, space);
						int color;
						if (nether) {
							// Nether: Piglins/Zombified Piglins/Wither Skeletons spawn <= 7, Blazes/Magma Cubes <= 11.
							if (!all && block > 11) {
								continue;
							}
							color = !spawnFloor || block > 11 ? GREEN : block <= 7 ? RED : YELLOW;
						} else {
							if (!all && block > 0) {
								continue;
							}
							color = block > 0 || !spawnFloor ? GREEN : sky > 0 ? YELLOW : RED;
						}

						VoxelShape shape = above.getCollisionShape(level, space);
						double top = y + 1.01 + (shape.isEmpty() ? 0.0 : shape.max(Direction.Axis.Y));
						building.add(new Mark(
							new Vec3(x + 0.5, top + 0.15, z + 0.5),
							new Vec3(x + 0.2, top, z + 0.2),
							new Vec3(x + 0.8, top, z + 0.8),
							new Vec3(x + 0.8, top, z + 0.2),
							new Vec3(x + 0.2, top, z + 0.8),
							color,
							Math.clamp(block, 0, 15)
						));
						if (building.size() >= limit) {
							return true;
						}
					}
				}
			}
		}
		return true;
	}

	private static void emitLight() {
		boolean all = Modules.LIGHT_OVERLAY_MODE.is(LightOverlayMode.ALL_BLOCKS);
		for (Mark mark : MARKS) {
			if (all) {
				Gizmos.billboardText(LIGHT_LABELS[mark.light()], mark.center(),
					TextGizmo.Style.forColorAndCentered(mark.color()).withScale(0.25F));
			} else {
				Gizmos.line(mark.a1(), mark.a2(), mark.color(), 2.0F);
				Gizmos.line(mark.b1(), mark.b2(), mark.color(), 2.0F);
			}
		}
	}

	/** Pre-computed gizmo vertices so per-frame rendering allocates zero Vec3 objects. */
	private record Mark(Vec3 center, Vec3 a1, Vec3 a2, Vec3 b1, Vec3 b2, int color, int light) {
	}
}
