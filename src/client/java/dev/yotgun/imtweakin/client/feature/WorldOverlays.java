package dev.yotgun.imtweakin.client.feature;

import dev.yotgun.imtweakin.client.config.Choices.LightOverlayMode;
import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.feature.survival.SurvivalOverlays;
import dev.yotgun.imtweakin.client.feature.survival.Waypoints;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalLong;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.debug.DebugScreenEntries;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.debug.ChunkBorderRenderer;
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
 * the Light Overlay (#38), Chunk Borders (#39) and slime chunks (#39).
 *
 * <p>Gizmos go through vanilla's own render pipeline, so this works with Sodium and other renderers.
 * The light overlay is only rescanned every half second, not every frame.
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

	private static final List<Mark> MARKS = new ArrayList<>();
	private static @Nullable ChunkBorderRenderer chunkBorders;
	private static int ticksUntilScan;
	private static @Nullable String parsedSeedText;
	private static OptionalLong parsedSeed = OptionalLong.empty();

	private WorldOverlays() {
	}

	public static void tick(final Minecraft minecraft) {
		if (!Modules.LIGHT_OVERLAY.enabled() || minecraft.level == null || minecraft.getCameraEntity() == null) {
			MARKS.clear();
			ticksUntilScan = 0;
			return;
		}

		if (--ticksUntilScan <= 0) {
			ticksUntilScan = RESCAN_TICKS;
			scanLight(minecraft.level, minecraft.getCameraEntity().blockPosition());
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

		if (Modules.CHUNK_BORDERS.enabled()) {
			// Vanilla's own F3+G renderer; skipped if F3+G is already showing it.
			if (!minecraft.debugEntries.isCurrentlyEnabled(DebugScreenEntries.CHUNK_BORDERS)) {
				if (chunkBorders == null) {
					chunkBorders = new ChunkBorderRenderer(minecraft);
				}

				chunkBorders.emitGizmos(camX, camY, camZ, minecraft.getConnection().createDebugValueAccess(), frustum, partialTicks);
			}

			if (Modules.CHUNK_BORDERS_SLIME.get()) {
				emitSlimeChunks(level, camera);
			}
		}

		if (Modules.LIGHT_OVERLAY.enabled()) {
			emitLight();
		}

		SurvivalOverlays.emit(minecraft);
		Waypoints.emit(minecraft, camX, camY, camZ);
	}

	// --- Slime chunks -------------------------------------------------------------------------------------

	/** The seed to use: the real one in singleplayer, otherwise the one typed into the settings. */
	public static OptionalLong seed() {
		IntegratedServer server = Minecraft.getInstance().getSingleplayerServer();
		if (server != null) {
			return OptionalLong.of(server.getWorldGenSettings().options().seed());
		}

		String text = Modules.CHUNK_BORDERS_SEED.get().trim();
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

	private static void scanLight(final ClientLevel level, final BlockPos center) {
		MARKS.clear();
		boolean all = Modules.LIGHT_OVERLAY_MODE.is(LightOverlayMode.ALL_BLOCKS);
		int range = Modules.LIGHT_OVERLAY_RANGE.getInt();
		int vertical = Math.min(range / 2 + 2, 12);
		BlockPos.MutableBlockPos floor = new BlockPos.MutableBlockPos();
		BlockPos.MutableBlockPos space = new BlockPos.MutableBlockPos();
		int limit = all ? MAX_NUMBERS : MAX_MARKS;
		// Nearest rings first, so the cap cuts off the far edge rather than one side.
		for (int r = 0; r <= range && MARKS.size() < limit; r++) {
			for (int dx = -r; dx <= r; dx++) {
				for (int dz = -r; dz <= r; dz++) {
					if (Math.max(Math.abs(dx), Math.abs(dz)) != r || dx * dx + dz * dz > range * range) {
						continue;
					}

					for (int dy = -vertical; dy <= vertical; dy++) {
						floor.set(center.getX() + dx, center.getY() + dy, center.getZ() + dz);
						space.set(floor.getX(), floor.getY() + 1, floor.getZ());
						if (!level.isLoaded(space)) {
							continue;
						}

						BlockState below = level.getBlockState(floor);
						BlockState above = level.getBlockState(space);
						if (!NaturalSpawner.isValidEmptySpawnBlock(level, space, above, above.getFluidState(), EntityTypes.ZOMBIE)) {
							continue;
						}

						boolean spawnFloor = below.isValidSpawn(level, floor, EntityTypes.ZOMBIE);
						if (all ? !spawnFloor && !below.isFaceSturdy(level, floor, Direction.UP) : !spawnFloor) {
							continue;
						}

						int block = level.getBrightness(LightLayer.BLOCK, space);
						int sky = level.getBrightness(LightLayer.SKY, space);
						if (!all && block > 0) {
							continue;
						}

						VoxelShape shape = above.getCollisionShape(level, space);
						double top = floor.getY() + 1.0 + (shape.isEmpty() ? 0.0 : shape.max(Direction.Axis.Y));
						int color = block > 0 || !spawnFloor ? GREEN : sky > 0 ? YELLOW : RED;
						MARKS.add(new Mark(floor.getX(), top, floor.getZ(), color, block));
						if (MARKS.size() >= limit) {
							return;
						}
					}
				}
			}
		}
	}

	private static void emitLight() {
		boolean all = Modules.LIGHT_OVERLAY_MODE.is(LightOverlayMode.ALL_BLOCKS);
		for (Mark mark : MARKS) {
			double y = mark.y() + 0.01;
			if (all) {
				Gizmos.billboardText(Integer.toString(mark.light()), new Vec3(mark.x() + 0.5, y + 0.15, mark.z() + 0.5),
					TextGizmo.Style.forColorAndCentered(mark.color()).withScale(0.25F));
			} else {
				Gizmos.line(new Vec3(mark.x() + 0.2, y, mark.z() + 0.2), new Vec3(mark.x() + 0.8, y, mark.z() + 0.8), mark.color(), 2.0F);
				Gizmos.line(new Vec3(mark.x() + 0.8, y, mark.z() + 0.2), new Vec3(mark.x() + 0.2, y, mark.z() + 0.8), mark.color(), 2.0F);
			}
		}
	}

	/** A block whose top is at {@code y}; {@code y} is already the height of whatever thin block (carpet, snow) sits on it. */
	private record Mark(int x, double y, int z, int color, int light) {
	}
}
