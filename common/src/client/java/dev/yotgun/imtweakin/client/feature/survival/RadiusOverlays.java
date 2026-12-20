package dev.yotgun.imtweakin.client.feature.survival;

import dev.yotgun.imtweakin.client.config.Choices.RadiusAnchorMode;
import dev.yotgun.imtweakin.client.config.Choices.RadiusStyle;
import dev.yotgun.imtweakin.client.config.Modules;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.ARGB;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightningRodBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ConduitBlockEntity;
import net.minecraft.world.level.block.entity.SculkSensorBlockEntity;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.entity.TrialSpawnerBlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Technical radius overlays rendered via vanilla gizmos (Sodium-safe):
 * <ul>
 *   <li>Mob spawning &amp; despawn spheres (24m safe, 32m random despawn, 128m instant despawn) with optional pinned anchor.</li>
 *   <li>Villager Iron Golem spawn box (17x13x17), golem detection box (33x33x33), and gossip/panic range (10m).</li>
 *   <li>Monster Spawner (16m) &amp; Trial Spawner (14m) activation spheres, Conduit range (32–96m + 8m hunt),
 *       Sculk Sensor (8m / 16m calibrated), Lightning Rod protection (128m), and Warden sonic boom / darkness ranges.</li>
 * </ul>
 */
public final class RadiusOverlays {
	private static final int COLOR_DESPAWN_24 = 0x45D483;
	private static final int COLOR_DESPAWN_32 = 0xF5B841;
	private static final int COLOR_DESPAWN_128 = 0xF25C5C;
	private static final int COLOR_GOLEM_SPAWN = 0x56D4E8;
	private static final int COLOR_GOLEM_DETECT = 0xF2994A;
	private static final int COLOR_GOSSIP = 0xD67BFF;
	private static final int COLOR_SPAWNER = 0xFF6B4A;
	private static final int COLOR_CONDUIT = 0x38D9C0;
	private static final int COLOR_CONDUIT_HUNT = 0xFF5577;
	private static final int COLOR_SCULK = 0x26C6DA;
	private static final int COLOR_LIGHTNING = 0xF2C94C;
	private static final int COLOR_WARDEN_SONIC = 0x4A8CFF;
	private static final int COLOR_WARDEN_DARK = 0x6E56CF;

	private static final int SEGMENTS_SMALL = 48;
	private static final int SEGMENTS_LARGE = 96;
	private static final double[] COS_SMALL = new double[SEGMENTS_SMALL + 1];
	private static final double[] SIN_SMALL = new double[SEGMENTS_SMALL + 1];
	private static final double[] COS_LARGE = new double[SEGMENTS_LARGE + 1];
	private static final double[] SIN_LARGE = new double[SEGMENTS_LARGE + 1];
	private static final double[] LATITUDE_ANGLES = {Math.toRadians(-45), Math.toRadians(45)};

	static {
		for (int i = 0; i <= SEGMENTS_SMALL; i++) {
			double a = (Math.PI * 2.0 * i) / SEGMENTS_SMALL;
			COS_SMALL[i] = Math.cos(a);
			SIN_SMALL[i] = Math.sin(a);
		}
		for (int i = 0; i <= SEGMENTS_LARGE; i++) {
			double a = (Math.PI * 2.0 * i) / SEGMENTS_LARGE;
			COS_LARGE[i] = Math.cos(a);
			SIN_LARGE[i] = Math.sin(a);
		}
	}

	private static final List<WorldRadius> CACHED_BLOCKS = new ArrayList<>();
	private static final List<BlockPos> CACHED_RODS = new ArrayList<>();
	private static @Nullable ClientLevel scanLevel;
	private static int scanTicks;
	private static int rodScanTicks;

	private static @Nullable Vec3 anchoredPos;
	private static @Nullable ResourceKey<Level> anchoredDimension;

	private RadiusOverlays() {
	}

	public static boolean isAnchored() {
		return anchoredPos != null;
	}

	public static @Nullable Vec3 anchoredPos() {
		return anchoredPos;
	}

	/** Pins or unpins the despawn sphere center at the player's current position. */
	public static void toggleAnchor(final Minecraft minecraft) {
		if (minecraft.player == null || minecraft.level == null) {
			return;
		}
		if (anchoredPos != null && Modules.RADIUS_ANCHOR_MODE.is(RadiusAnchorMode.ANCHORED)) {
			anchoredPos = null;
			anchoredDimension = null;
			Modules.RADIUS_ANCHOR_MODE.set(RadiusAnchorMode.FOLLOW_PLAYER);
			minecraft.gui.hud.setOverlayMessage(Component.translatable("imtweakin.radius_overlays.unpinned"), false);
		} else {
			anchoredPos = minecraft.player.position();
			anchoredDimension = minecraft.level.dimension();
			Modules.RADIUS_ANCHOR_MODE.set(RadiusAnchorMode.ANCHORED);
			minecraft.gui.hud.setOverlayMessage(Component.translatable(
				"imtweakin.radius_overlays.pinned",
				Math.round(anchoredPos.x), Math.round(anchoredPos.y), Math.round(anchoredPos.z)
			), false);
		}
	}

	public static void clear() {
		CACHED_BLOCKS.clear();
		CACHED_RODS.clear();
		scanLevel = null;
		scanTicks = 0;
		rodScanTicks = 0;
		anchoredPos = null;
		anchoredDimension = null;
	}

	public static void tick(final Minecraft minecraft) {
		ClientLevel level = minecraft.level;
		Entity camera = minecraft.getCameraEntity();
		if (!Modules.RADIUS_OVERLAYS.enabled() || level == null || camera == null) {
			CACHED_BLOCKS.clear();
			CACHED_RODS.clear();
			scanLevel = null;
			scanTicks = 0;
			rodScanTicks = 0;
			return;
		}

		if (level != scanLevel) {
			CACHED_BLOCKS.clear();
			CACHED_RODS.clear();
			scanLevel = level;
			scanTicks = 0;
			rodScanTicks = 0;
		}

		if (Modules.RADIUS_ANCHOR_MODE.is(RadiusAnchorMode.ANCHORED) && anchoredPos == null && minecraft.player != null) {
			anchoredPos = minecraft.player.position();
			anchoredDimension = level.dimension();
		}

		boolean needBlocks = Modules.RADIUS_SPAWNER.get() || Modules.RADIUS_CONDUIT.get() || Modules.RADIUS_SCULK.get();
		if (needBlocks && --scanTicks <= 0) {
			scanTicks = 20;
			scanBlockEntities(minecraft, level, camera.blockPosition());
		} else if (!needBlocks) {
			CACHED_BLOCKS.clear();
		}

		if (Modules.RADIUS_LIGHTNING_ROD.get() && --rodScanTicks <= 0) {
			rodScanTicks = 40;
			scanLightningRods(level, camera.blockPosition());
		} else if (!Modules.RADIUS_LIGHTNING_ROD.get()) {
			CACHED_RODS.clear();
		}
	}

	public static void emit(final Minecraft minecraft, final float partialTicks) {
		if (!Modules.RADIUS_OVERLAYS.enabled() || minecraft.level == null || minecraft.player == null) {
			return;
		}

		ClientLevel level = minecraft.level;
		int alpha = Math.clamp(Math.round(Modules.RADIUS_OPACITY.getFloat() * 255.0F), 24, 255);
		RadiusStyle style = Modules.RADIUS_STYLE.get();

		// 1. Player or anchored despawn spheres
		if (Modules.RADIUS_DESPAWN_24.get() || Modules.RADIUS_DESPAWN_32.get() || Modules.RADIUS_DESPAWN_128.get()) {
			Vec3 center;
			boolean pinned = Modules.RADIUS_ANCHOR_MODE.is(RadiusAnchorMode.ANCHORED)
				&& anchoredPos != null && level.dimension().equals(anchoredDimension);
			if (pinned) {
				center = anchoredPos;
				drawAnchorMarker(center, ARGB.color(alpha, 0xFFFFFF));
			} else {
				center = minecraft.player.getPosition(partialTicks);
			}

			if (Modules.RADIUS_DESPAWN_24.get()) {
				drawSphere(center, 24.0, ARGB.color(alpha, COLOR_DESPAWN_24), style, 1.5F);
			}
			if (Modules.RADIUS_DESPAWN_32.get()) {
				drawSphere(center, 32.0, ARGB.color(alpha, COLOR_DESPAWN_32), style, 1.5F);
			}
			if (Modules.RADIUS_DESPAWN_128.get()) {
				drawSphere(center, 128.0, ARGB.color(alpha, COLOR_DESPAWN_128), style, 2.0F);
			}
		}

		// 2. Villager Iron Golem & Gossip radii (nearest 12 villagers within 48 blocks)
		if (Modules.RADIUS_GOLEM_SPAWN.get() || Modules.RADIUS_GOLEM_DETECT.get() || Modules.RADIUS_VILLAGER_GOSSIP.get()) {
			Vec3 cam = minecraft.gameRenderer.mainCamera().position();
			AABB search = new AABB(cam.x - 48, cam.y - 32, cam.z - 48, cam.x + 48, cam.y + 32, cam.z + 48);
			List<Villager> villagers = level.getEntitiesOfClass(Villager.class, search, v -> v.isAlive() && !v.isBaby());
			if (villagers.size() > 12) {
				villagers.sort(Comparator.comparingDouble(v -> v.distanceToSqr(cam)));
				villagers = villagers.subList(0, 12);
			}
			int spawnCol = ARGB.color(alpha, COLOR_GOLEM_SPAWN);
			int spawnFill = ARGB.color(Math.max(12, alpha / 8), COLOR_GOLEM_SPAWN);
			int detectCol = ARGB.color(alpha, COLOR_GOLEM_DETECT);
			int gossipCol = ARGB.color(alpha, COLOR_GOSSIP);
			for (Villager villager : villagers) {
				BlockPos bp = villager.blockPosition();
				if (Modules.RADIUS_GOLEM_SPAWN.get()) {
					// Vanilla Iron Golem spawn attempt volume: 17x13x17 (+/-8 X/Z, +/-6 Y) centered on villager block
					AABB box = new AABB(bp.getX() - 8, bp.getY() - 6, bp.getZ() - 8, bp.getX() + 9, bp.getY() + 7, bp.getZ() + 9);
					Gizmos.cuboid(box, GizmoStyle.strokeAndFill(spawnCol, 1.5F, spawnFill));
				}
				if (Modules.RADIUS_GOLEM_DETECT.get()) {
					// Vanilla Iron Golem detection box: 33x33x33 (+/-16 in all directions)
					AABB box = new AABB(bp.getX() - 16, bp.getY() - 16, bp.getZ() - 16, bp.getX() + 17, bp.getY() + 17, bp.getZ() + 17);
					Gizmos.cuboid(box, GizmoStyle.stroke(detectCol, 1.5F));
				}
				if (Modules.RADIUS_VILLAGER_GOSSIP.get()) {
					// Villager panic/gossip sharing radius: 10 blocks
					drawSphere(villager.getPosition(partialTicks).add(0, 1.0, 0), 10.0, gossipCol, RadiusStyle.HORIZONTAL_CIRCLE, 1.5F);
				}
			}
		}

		// 3. Cached block-entity radii (Spawners, Trial Spawners, Conduits, Sculk Sensors)
		for (WorldRadius item : CACHED_BLOCKS) {
			int color = ARGB.color(alpha, item.rgb());
			drawSphere(item.center(), item.radius(), color, item.horizontalOnly() ? RadiusStyle.HORIZONTAL_CIRCLE : style, 1.5F);
		}

		// 4. Lightning Rods (128-block horizontal protection cylinder/circle)
		if (Modules.RADIUS_LIGHTNING_ROD.get() && !CACHED_RODS.isEmpty()) {
			int color = ARGB.color(alpha, COLOR_LIGHTNING);
			for (BlockPos rod : CACHED_RODS) {
				drawHorizontalCircle(Vec3.atCenterOf(rod), 128.0, color, 1.5F);
			}
		}

		// 5. Warden Sonic Boom (15m horizontal) & Darkness Pulse (20m sphere)
		if (Modules.RADIUS_WARDEN.get()) {
			Vec3 cam = minecraft.gameRenderer.mainCamera().position();
			AABB search = new AABB(cam.x - 64, cam.y - 48, cam.z - 64, cam.x + 64, cam.y + 48, cam.z + 64);
			List<Warden> wardens = level.getEntitiesOfClass(Warden.class, search, Entity::isAlive);
			int sonicCol = ARGB.color(alpha, COLOR_WARDEN_SONIC);
			int darkCol = ARGB.color(alpha, COLOR_WARDEN_DARK);
			for (Warden warden : wardens) {
				Vec3 pos = warden.getPosition(partialTicks).add(0, 1.4, 0);
				drawHorizontalCircle(pos, 15.0, sonicCol, 2.0F);
				drawSphere(pos, 20.0, darkCol, style, 1.5F);
			}
		}
	}

	private static void scanBlockEntities(final Minecraft minecraft, final ClientLevel level, final BlockPos center) {
		CACHED_BLOCKS.clear();
		int radiusChunks = Math.min(minecraft.options.getEffectiveRenderDistance(), 8);
		int cx0 = SectionPos.blockToSectionCoord(center.getX());
		int cz0 = SectionPos.blockToSectionCoord(center.getZ());
		boolean spawnerOn = Modules.RADIUS_SPAWNER.get();
		boolean conduitOn = Modules.RADIUS_CONDUIT.get();
		boolean sculkOn = Modules.RADIUS_SCULK.get();
		int maxEntries = 64;

		for (int dx = -radiusChunks; dx <= radiusChunks && CACHED_BLOCKS.size() < maxEntries; dx++) {
			for (int dz = -radiusChunks; dz <= radiusChunks && CACHED_BLOCKS.size() < maxEntries; dz++) {
				LevelChunk chunk = level.getChunkSource().getChunkNow(cx0 + dx, cz0 + dz);
				if (chunk == null) {
					continue;
				}
				for (BlockEntity be : chunk.getBlockEntities().values()) {
					if (CACHED_BLOCKS.size() >= maxEntries) {
						break;
					}
					BlockPos pos = be.getBlockPos();
					if (spawnerOn && be instanceof SpawnerBlockEntity) {
						CACHED_BLOCKS.add(new WorldRadius(Vec3.atCenterOf(pos), 16.0, COLOR_SPAWNER, false));
					} else if (spawnerOn && be instanceof TrialSpawnerBlockEntity trial) {
						double range = trial.getTrialSpawner().getRequiredPlayerRange();
						CACHED_BLOCKS.add(new WorldRadius(Vec3.atCenterOf(pos), range > 0 ? range : 14.0, COLOR_SPAWNER, false));
					} else if (conduitOn && be instanceof ConduitBlockEntity conduit) {
						int frame = countConduitFrame(level, pos);
						if (frame >= 16 || conduit.isActive()) {
							double range = Math.clamp((frame / 7) * 16, 32, 96);
							CACHED_BLOCKS.add(new WorldRadius(Vec3.atCenterOf(pos), range, COLOR_CONDUIT, false));
							if (frame >= 42 || conduit.isHunting()) {
								CACHED_BLOCKS.add(new WorldRadius(Vec3.atCenterOf(pos), 8.0, COLOR_CONDUIT_HUNT, false));
							}
						}
					} else if (sculkOn && be instanceof SculkSensorBlockEntity sculk) {
						int listen = sculk.getVibrationUser().getListenerRadius();
						CACHED_BLOCKS.add(new WorldRadius(Vec3.atCenterOf(pos), listen, COLOR_SCULK, false));
					}
				}
			}
		}
	}

	/** Counts valid prismarine/sea lantern frame blocks in the vanilla 5x5x5 conduit frame. */
	private static int countConduitFrame(final ClientLevel level, final BlockPos center) {
		int count = 0;
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		for (int dx = -2; dx <= 2; dx++) {
			for (int dy = -2; dy <= 2; dy++) {
				for (int dz = -2; dz <= 2; dz++) {
					if (Math.abs(dx) == 2 || Math.abs(dy) == 2 || Math.abs(dz) == 2) {
						int zeros = (dx == 0 ? 1 : 0) + (dy == 0 ? 1 : 0) + (dz == 0 ? 1 : 0);
						if (zeros == 0) {
							continue; // only the three 5x5 orthogonal rings count in vanilla
						}
						Block b = level.getBlockState(p.set(center.getX() + dx, center.getY() + dy, center.getZ() + dz)).getBlock();
						if (b == Blocks.PRISMARINE || b == Blocks.PRISMARINE_BRICKS || b == Blocks.SEA_LANTERN || b == Blocks.DARK_PRISMARINE) {
							count++;
						}
					}
				}
			}
		}
		return count;
	}

	private static void scanLightningRods(final ClientLevel level, final BlockPos center) {
		CACHED_RODS.clear();
		int radiusChunks = 4;
		int cx0 = SectionPos.blockToSectionCoord(center.getX());
		int cz0 = SectionPos.blockToSectionCoord(center.getZ());
		int maxRods = 12;
		for (int dx = -radiusChunks; dx <= radiusChunks && CACHED_RODS.size() < maxRods; dx++) {
			for (int dz = -radiusChunks; dz <= radiusChunks && CACHED_RODS.size() < maxRods; dz++) {
				LevelChunk chunk = level.getChunkSource().getChunkNow(cx0 + dx, cz0 + dz);
				if (chunk == null) {
					continue;
				}
				LevelChunkSection[] sections = chunk.getSections();
				int baseX = chunk.getPos().getMinBlockX();
				int baseZ = chunk.getPos().getMinBlockZ();
				for (int i = 0; i < sections.length && CACHED_RODS.size() < maxRods; i++) {
					LevelChunkSection section = sections[i];
					if (section.hasOnlyAir() || !section.maybeHas(s -> s.getBlock() instanceof LightningRodBlock)) {
						continue;
					}
					int baseY = level.getSectionYFromSectionIndex(i) << 4;
					for (int y = 0; y < 16 && CACHED_RODS.size() < maxRods; y++) {
						for (int z = 0; z < 16 && CACHED_RODS.size() < maxRods; z++) {
							for (int x = 0; x < 16 && CACHED_RODS.size() < maxRods; x++) {
								if (section.getBlockState(x, y, z).getBlock() instanceof LightningRodBlock) {
									CACHED_RODS.add(new BlockPos(baseX + x, baseY + y, baseZ + z));
								}
							}
						}
					}
				}
			}
		}
	}

	private static void drawAnchorMarker(final Vec3 center, final int color) {
		double s = 0.45;
		Gizmos.line(center.add(-s, 0, 0), center.add(s, 0, 0), color, 2.5F);
		Gizmos.line(center.add(0, -s, 0), center.add(0, s, 0), color, 2.5F);
		Gizmos.line(center.add(0, 0, -s), center.add(0, 0, s), color, 2.5F);
	}

	private static void drawSphere(final Vec3 center, final double radius, final int color, final RadiusStyle style, final float lineWidth) {
		drawHorizontalCircle(center, radius, color, lineWidth);
		if (style == RadiusStyle.HORIZONTAL_CIRCLE) {
			return;
		}
		drawVerticalCircle(center, radius, true, color, lineWidth);
		drawVerticalCircle(center, radius, false, color, lineWidth);
		if (style == RadiusStyle.SPHERE_GRID) {
			int subtle = ARGB.color(Math.max(20, (ARGB.alpha(color) * 2) / 3), color & 0xFFFFFF);
			for (double lat : LATITUDE_ANGLES) {
				double ringR = radius * Math.cos(lat);
				double ringY = center.y + radius * Math.sin(lat);
				drawHorizontalCircle(new Vec3(center.x, ringY, center.z), ringR, subtle, Math.max(1.0F, lineWidth - 0.5F));
			}
		}
	}

	private static void drawHorizontalCircle(final Vec3 center, final double radius, final int color, final float width) {
		boolean large = radius >= 30.0;
		double[] cos = large ? COS_LARGE : COS_SMALL;
		double[] sin = large ? SIN_LARGE : SIN_SMALL;
		int n = large ? SEGMENTS_LARGE : SEGMENTS_SMALL;
		Vec3 prev = new Vec3(center.x + radius * cos[0], center.y, center.z + radius * sin[0]);
		for (int i = 1; i <= n; i++) {
			Vec3 next = new Vec3(center.x + radius * cos[i], center.y, center.z + radius * sin[i]);
			Gizmos.line(prev, next, color, width);
			prev = next;
		}
	}

	private static void drawVerticalCircle(final Vec3 center, final double radius, final boolean xPlane, final int color, final float width) {
		boolean large = radius >= 30.0;
		double[] cos = large ? COS_LARGE : COS_SMALL;
		double[] sin = large ? SIN_LARGE : SIN_SMALL;
		int n = large ? SEGMENTS_LARGE : SEGMENTS_SMALL;
		Vec3 prev = xPlane
			? new Vec3(center.x + radius * cos[0], center.y + radius * sin[0], center.z)
			: new Vec3(center.x, center.y + radius * sin[0], center.z + radius * cos[0]);
		for (int i = 1; i <= n; i++) {
			Vec3 next = xPlane
				? new Vec3(center.x + radius * cos[i], center.y + radius * sin[i], center.z)
				: new Vec3(center.x, center.y + radius * sin[i], center.z + radius * cos[i]);
			Gizmos.line(prev, next, color, width);
			prev = next;
		}
	}

	private record WorldRadius(Vec3 center, double radius, int rgb, boolean horizontalOnly) {
	}
}
