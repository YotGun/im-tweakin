package dev.yotgun.imtweakin.client.feature.world;

import dev.yotgun.imtweakin.client.config.Modules;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.SectionPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.allay.Allay;
import net.minecraft.world.entity.animal.squid.GlowSquid;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.monster.cubemob.MagmaCube;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.SpectralArrow;
import net.minecraft.world.entity.projectile.hurtingprojectile.AbstractHurtingProjectile;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Smooth, purely client-side Dynamic Lighting: tracks continuous interpolated positions of held light sources,
 * dropped glowing items, and glowing/burning entities, and injects fractional 240-step smooth block light
 * directly through {@code LightCoordsUtilMixin} (works in both Vanilla and Sodium, never touches server light
 * or {@code BlockLightEngine}, and never pollutes {@code Light Overlay}).
 */
public final class DynamicLighting {
	private static final int MAX_TRACKED_ENTITIES = 24;
	private static final double ENTITY_RANGE = 40.0;
	/** Light drop-off per Euclidean block distance (torch 14 -> smooth ~11.2 block radius). */
	private static final float FALLOFF = 1.25F;
	/** Minimum sub-block movement before refreshing touched chunk sections (smooth ~60Hz gliding). */
	private static final double MOVE_THRESHOLD_SQ = 0.06 * 0.06;
	private static final long MIN_REBUILD_INTERVAL_NS = 16_000_000L; // ~60 Hz cap
	private static final Source[] EMPTY = new Source[0];

	public record Source(double x, double y, double z, float level, float maxDist) {
	}

	/** Lock-free immutable snapshot read by chunk meshing worker threads and entity rendering. */
	private static volatile Source[] sources = EMPTY;
	private static volatile boolean active;

	/** Last-meshed source positions and touched section bounds so vacated chunks restore to dark cleanly. */
	private static Source[] lastMeshed = EMPTY;
	private static boolean hasDirtyBounds;
	private static int prevMinSX, prevMinSY, prevMinSZ, prevMaxSX, prevMaxSY, prevMaxSZ;
	private static long lastRebuildNanos;
	private static @Nullable ClientLevel trackedLevel;
	/** Cached non-player glowing entities refreshed on client tick to keep per-frame extraction cheap. */
	private static final List<Entity> CACHED_ENTITIES = new ArrayList<>();

	private DynamicLighting() {
	}

	public static boolean active() {
		return active;
	}

	public static void clear() {
		ClientLevel level = trackedLevel;
		sources = EMPTY;
		lastMeshed = EMPTY;
		active = false;
		CACHED_ENTITIES.clear();
		if (level != null && hasDirtyBounds) {
			level.setSectionRangeDirty(prevMinSX, prevMinSY, prevMinSZ, prevMaxSX, prevMaxSY, prevMaxSZ);
		}
		hasDirtyBounds = false;
		trackedLevel = null;
	}

	/** Refreshes the bounded list of nearby non-player glowing entities once per tick. */
	public static void tick(final Minecraft minecraft) {
		ClientLevel level = minecraft.level;
		LocalPlayer player = minecraft.player;
		if (level != trackedLevel) {
			sources = EMPTY;
			lastMeshed = EMPTY;
			active = false;
			hasDirtyBounds = false;
			CACHED_ENTITIES.clear();
			trackedLevel = level;
		}

		if (level == null || player == null || !Modules.DYNAMIC_LIGHTING.enabled()) {
			if (active || hasDirtyBounds) {
				sources = EMPTY;
				lastMeshed = EMPTY;
				active = false;
				CACHED_ENTITIES.clear();
				if (level != null && hasDirtyBounds) {
					level.setSectionRangeDirty(prevMinSX, prevMinSY, prevMinSZ, prevMaxSX, prevMaxSY, prevMaxSZ);
					hasDirtyBounds = false;
				}
			}
			return;
		}

		CACHED_ENTITIES.clear();
		boolean droppedOn = Modules.DYNAMIC_LIGHTING_DROPPED.get();
		boolean entitiesOn = Modules.DYNAMIC_LIGHTING_ENTITIES.get();
		if (!droppedOn && !entitiesOn) {
			return;
		}

		boolean waterSensitive = Modules.DYNAMIC_LIGHTING_WATER.get();
		Vec3 cam = minecraft.gameRenderer.mainCamera().position();
		AABB box = new AABB(
			cam.x - ENTITY_RANGE, cam.y - ENTITY_RANGE, cam.z - ENTITY_RANGE,
			cam.x + ENTITY_RANGE, cam.y + ENTITY_RANGE, cam.z + ENTITY_RANGE
		);
		for (Entity e : level.getEntities((Entity) null, box, ent -> ent != player && ent.isAlive())) {
			if (entityLight(e, droppedOn, entitiesOn, waterSensitive) > 0) {
				CACHED_ENTITIES.add(e);
			}
		}
		if (CACHED_ENTITIES.size() > MAX_TRACKED_ENTITIES) {
			CACHED_ENTITIES.sort(Comparator.comparingDouble(e -> e.distanceToSqr(cam)));
			CACHED_ENTITIES.subList(MAX_TRACKED_ENTITIES, CACHED_ENTITIES.size()).clear();
		}
	}

	/**
	 * Called every render frame (from {@code LevelExtractorMixin}) with {@code partialTicks} so light
	 * positions glide smoothly between ticks instead of snapping to integer blocks.
	 */
	public static void onFrame(final Minecraft minecraft, final float partialTicks) {
		ClientLevel level = minecraft.level;
		LocalPlayer player = minecraft.player;
		if (level == null || player == null || !Modules.DYNAMIC_LIGHTING.enabled()) {
			if (active || hasDirtyBounds) {
				sources = EMPTY;
				lastMeshed = EMPTY;
				active = false;
				if (level != null && hasDirtyBounds) {
					level.setSectionRangeDirty(prevMinSX, prevMinSY, prevMinSZ, prevMaxSX, prevMaxSY, prevMaxSZ);
					hasDirtyBounds = false;
				}
			}
			return;
		}

		float intensity = Modules.DYNAMIC_LIGHTING_INTENSITY.getFloat();
		boolean waterSensitive = Modules.DYNAMIC_LIGHTING_WATER.get();
		List<Source> next = new ArrayList<>(1 + CACHED_ENTITIES.size());

		if (Modules.DYNAMIC_LIGHTING_HELD.get()) {
			boolean underwater = waterSensitive && player.isUnderWater();
			int handLight = Math.max(
				itemLight(player.getMainHandItem(), underwater),
				itemLight(player.getOffhandItem(), underwater)
			);
			if (player.isOnFire() && !underwater) {
				handLight = Math.max(handLight, 14);
			}
			if (handLight > 0) {
				Vec3 pos = player.getPosition(partialTicks);
				float lvl = Math.clamp(handLight * intensity, 0.5F, 15.0F);
				next.add(new Source(pos.x, pos.y + player.getEyeHeight() * 0.85, pos.z, lvl, lvl / FALLOFF));
			}
		}

		boolean droppedOn = Modules.DYNAMIC_LIGHTING_DROPPED.get();
		boolean entitiesOn = Modules.DYNAMIC_LIGHTING_ENTITIES.get();
		if (droppedOn || entitiesOn) {
			for (int i = 0; i < CACHED_ENTITIES.size(); i++) {
				Entity e = CACHED_ENTITIES.get(i);
				if (!e.isAlive() || e.level() != level) {
					continue;
				}
				int base = entityLight(e, droppedOn, entitiesOn, waterSensitive);
				if (base > 0) {
					Vec3 pos = e.getPosition(partialTicks);
					float lvl = Math.clamp(base * intensity, 0.5F, 15.0F);
					next.add(new Source(pos.x, pos.y + e.getBbHeight() * 0.5, pos.z, lvl, lvl / FALLOFF));
				}
			}
		}

		Source[] nextArr = next.isEmpty() ? EMPTY : next.toArray(Source[]::new);
		sources = nextArr;
		active = nextArr.length > 0;

		long now = System.nanoTime();
		if (!movedSignificantly(lastMeshed, nextArr)) {
			return;
		}
		if (now - lastRebuildNanos < MIN_REBUILD_INTERVAL_NS && nextArr.length > 0 && lastMeshed.length > 0) {
			return;
		}
		lastRebuildNanos = now;
		lastMeshed = nextArr;

		int minSX = Integer.MAX_VALUE;
		int minSY = Integer.MAX_VALUE;
		int minSZ = Integer.MAX_VALUE;
		int maxSX = Integer.MIN_VALUE;
		int maxSY = Integer.MIN_VALUE;
		int maxSZ = Integer.MIN_VALUE;

		for (Source s : nextArr) {
			int r = (int) Math.ceil(s.maxDist) + 1;
			minSX = Math.min(minSX, SectionPos.blockToSectionCoord((int) Math.floor(s.x) - r));
			minSY = Math.min(minSY, SectionPos.blockToSectionCoord((int) Math.floor(s.y) - r));
			minSZ = Math.min(minSZ, SectionPos.blockToSectionCoord((int) Math.floor(s.z) - r));
			maxSX = Math.max(maxSX, SectionPos.blockToSectionCoord((int) Math.floor(s.x) + r));
			maxSY = Math.max(maxSY, SectionPos.blockToSectionCoord((int) Math.floor(s.y) + r));
			maxSZ = Math.max(maxSZ, SectionPos.blockToSectionCoord((int) Math.floor(s.z) + r));
		}

		if (hasDirtyBounds) {
			if (nextArr.length == 0) {
				level.setSectionRangeDirty(prevMinSX, prevMinSY, prevMinSZ, prevMaxSX, prevMaxSY, prevMaxSZ);
				hasDirtyBounds = false;
				return;
			}
			int uMinX = Math.min(prevMinSX, minSX);
			int uMinY = Math.min(prevMinSY, minSY);
			int uMinZ = Math.min(prevMinSZ, minSZ);
			int uMaxX = Math.max(prevMaxSX, maxSX);
			int uMaxY = Math.max(prevMaxSY, maxSY);
			int uMaxZ = Math.max(prevMaxSZ, maxSZ);
			// If sources jumped far away (e.g. teleport), dirty old and new boxes separately to avoid huge spans.
			if ((uMaxX - uMinX) > 6 || (uMaxY - uMinY) > 6 || (uMaxZ - uMinZ) > 6) {
				level.setSectionRangeDirty(prevMinSX, prevMinSY, prevMinSZ, prevMaxSX, prevMaxSY, prevMaxSZ);
				level.setSectionRangeDirty(minSX, minSY, minSZ, maxSX, maxSY, maxSZ);
			} else {
				level.setSectionRangeDirty(uMinX, uMinY, uMinZ, uMaxX, uMaxY, uMaxZ);
			}
		} else if (nextArr.length > 0) {
			level.setSectionRangeDirty(minSX, minSY, minSZ, maxSX, maxSY, maxSZ);
		}

		if (nextArr.length > 0) {
			prevMinSX = minSX;
			prevMinSY = minSY;
			prevMinSZ = minSZ;
			prevMaxSX = maxSX;
			prevMaxSY = maxSY;
			prevMaxSZ = maxSZ;
			hasDirtyBounds = true;
		} else {
			hasDirtyBounds = false;
		}
	}

	/**
	 * Returns smooth fractional block light in {@code 0..240} (16 sub-levels per vanilla light level)
	 * at world position {@code (x, y, z)}. Safe to call from chunk meshing worker threads.
	 */
	public static int smoothBlockLightAt(final double x, final double y, final double z) {
		Source[] list = sources;
		if (list.length == 0) {
			return 0;
		}
		float best = 0.0F;
		for (int i = 0; i < list.length; i++) {
			Source s = list[i];
			double dx = x - s.x;
			if (dx >= s.maxDist || dx <= -s.maxDist) {
				continue;
			}
			double dy = y - s.y;
			if (dy >= s.maxDist || dy <= -s.maxDist) {
				continue;
			}
			double dz = z - s.z;
			if (dz >= s.maxDist || dz <= -s.maxDist) {
				continue;
			}
			double d2 = dx * dx + dy * dy + dz * dz;
			double max2 = (double) s.maxDist * s.maxDist;
			if (d2 >= max2) {
				continue;
			}
			float dist = (float) Math.sqrt(d2);
			// Linear core with gentle smoothstep feather at the outer edge so the light fades naturally
			float linear = s.level - dist * FALLOFF;
			if (linear > best) {
				best = linear;
			}
		}
		return best <= 0.0F ? 0 : Math.clamp(Math.round(best * 16.0F), 0, 240);
	}

	private static boolean movedSignificantly(final Source[] prev, final Source[] next) {
		if (prev.length != next.length) {
			return true;
		}
		for (int i = 0; i < next.length; i++) {
			Source a = prev[i];
			Source b = next[i];
			if (Math.abs(a.level - b.level) > 0.05F) {
				return true;
			}
			double dx = a.x - b.x;
			double dy = a.y - b.y;
			double dz = a.z - b.z;
			if (dx * dx + dy * dy + dz * dz >= MOVE_THRESHOLD_SQ) {
				return true;
			}
		}
		return false;
	}

	private static int entityLight(final Entity entity, final boolean droppedOn, final boolean entitiesOn, final boolean waterSensitive) {
		boolean underwater = waterSensitive && entity.isUnderWater();
		if (entity instanceof ItemEntity itemEntity) {
			if (!droppedOn) {
				return 0;
			}
			int lvl = itemLight(itemEntity.getItem(), underwater);
			if (entity.isOnFire() && !underwater) {
				lvl = Math.max(lvl, 14);
			}
			return lvl;
		}
		if (!entitiesOn) {
			return 0;
		}

		int lvl = 0;
		if (entity.isOnFire() && !underwater) {
			lvl = 14;
		}
		if (entity instanceof Player other) {
			lvl = Math.max(lvl, itemLight(other.getMainHandItem(), underwater));
			lvl = Math.max(lvl, itemLight(other.getOffhandItem(), underwater));
		} else if (entity instanceof LivingEntity living) {
			if (entity instanceof Blaze) {
				lvl = Math.max(lvl, 12);
			} else if (entity instanceof MagmaCube) {
				lvl = Math.max(lvl, 8);
			} else if (entity instanceof GlowSquid) {
				lvl = Math.max(lvl, 10);
			} else if (entity instanceof Allay || entity instanceof Vex) {
				lvl = Math.max(lvl, 6);
			} else {
				lvl = Math.max(lvl, itemLight(living.getMainHandItem(), underwater));
				lvl = Math.max(lvl, itemLight(living.getOffhandItem(), underwater));
			}
		} else if (entity instanceof SpectralArrow) {
			lvl = Math.max(lvl, 10);
		} else if (entity instanceof AbstractHurtingProjectile) {
			lvl = Math.max(lvl, 14);
		} else if (entity instanceof EndCrystal) {
			lvl = Math.max(lvl, 10);
		}
		return lvl;
	}

	/** Light level for an item stack (0–15), honoring underwater extinguishment for flame-based lights. */
	public static int itemLight(final ItemStack stack, final boolean underwater) {
		if (stack.isEmpty()) {
			return 0;
		}
		Item item = stack.getItem();
		if (item == Items.LAVA_BUCKET) {
			return 15;
		}
		if (item == Items.BLAZE_ROD) {
			return underwater ? 0 : 10;
		}
		if (item == Items.BLAZE_POWDER || item == Items.FIRE_CHARGE) {
			return underwater ? 0 : 8;
		}
		if (item == Items.GLOWSTONE_DUST || item == Items.GLOW_INK_SAC || item == Items.SPECTRAL_ARROW) {
			return 8;
		}
		if (item == Items.GLOW_BERRIES) {
			return 10;
		}
		if (item == Items.NETHER_STAR) {
			return 12;
		}
		if (item == Items.ENCHANTED_GOLDEN_APPLE || item == Items.MAGMA_CREAM || item == Items.PRISMARINE_CRYSTALS) {
			return 6;
		}
		if (item instanceof BlockItem blockItem) {
			Block block = blockItem.getBlock();
			int emission = block.defaultBlockState().getLightEmission();
			if (emission <= 0) {
				return 0;
			}
			if (underwater && isFlameBlock(block)) {
				return 0;
			}
			return emission;
		}
		return 0;
	}

	private static boolean isFlameBlock(final Block block) {
		return block == Blocks.TORCH
			|| block == Blocks.SOUL_TORCH
			|| block == Blocks.REDSTONE_TORCH
			|| block == Blocks.COPPER_TORCH
			|| block == Blocks.CAMPFIRE
			|| block == Blocks.SOUL_CAMPFIRE
			|| block == Blocks.CANDLE;
	}
}
