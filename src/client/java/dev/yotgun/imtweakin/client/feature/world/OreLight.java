package dev.yotgun.imtweakin.client.feature.world;

import dev.yotgun.imtweakin.client.config.Modules;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongList;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.lighting.LevelLightEngine;
import org.jspecify.annotations.Nullable;

/**
 * Glowing Ores' light: glowing ores give off block light, but only in the client's own light engine, so the world,
 * the server and mob spawning are not affected.
 *
 * <p>The client gets its light from the server, already worked out, so the ores' light has to be added on top:
 * every ore in a chunk is re-checked when the chunk's light arrives (and its neighbours' ores, whose light reaches
 * into it), when an ore is placed or broken, and when the setting changes. The ore positions of each loaded chunk
 * are kept so that doesn't mean scanning the chunk every time.
 */
public final class OreLight {
	/** Ore positions ({@link BlockPos#asLong}) per loaded chunk ({@link ChunkPos#pack}). */
	private static final Long2ObjectMap<LongList> ORES = new Long2ObjectOpenHashMap<>();
	private static @Nullable ClientLevel trackedLevel;
	private static @Nullable String appliedKey;

	private OreLight() {
	}

	public static void register() {
		ClientChunkEvents.CHUNK_UNLOAD.register((level, chunk) -> ORES.remove(chunk.getPos().pack()));
	}

	/** The light a block gives off in the client's light engine: its own, or the ore light if more. */
	public static int emission(final BlockState state) {
		int level = level();
		if (level <= 0) {
			return 0;
		}

		GlowingOres.Ore ore = GlowingOres.ore(state.getBlock());
		return ore != null && GlowingOres.glows(ore) ? level : 0;
	}

	private static int level() {
		return Modules.GLOWING_ORES.enabled() ? Modules.GLOWING_ORES_LIGHT.getInt() : 0;
	}

	private static boolean active() {
		return level() > 0;
	}

	/** Re-lights the world when the setting (or which ores glow) changes. Called every client tick. */
	public static void tick(final Minecraft minecraft) {
		ClientLevel level = minecraft.level;
		if (level != trackedLevel) {
			ORES.clear();
			trackedLevel = level;
			appliedKey = null;
		}

		if (level == null) {
			return;
		}

		String key = active() ? GlowingOres.key() + level() : "off";
		if (key.equals(appliedKey)) {
			return;
		}

		boolean first = appliedKey == null;
		appliedKey = key;
		if (active()) {
			scanLoaded(minecraft, level);
		}

		if (!first || active()) {
			// Adds the new light, or takes away the old (vanilla light comes back as the ores are re-checked).
			ORES.values().forEach(list -> check(level, list));
		}

		if (!active()) {
			ORES.clear();
		}
	}

	/** The server's light for chunk {@code x, z} was just applied, replacing any ore light in it. */
	public static void lightApplied(final ClientLevel level, final int x, final int z) {
		if (!active() || level != trackedLevel) {
			return;
		}

		LevelChunk chunk = level.getChunkSource().getChunk(x, z, false);
		long key = ChunkPos.pack(x, z);
		if (chunk != null && !ORES.containsKey(key)) {
			ORES.put(key, scan(level, chunk));
		}

		// Ore light reaches at most 15 blocks, so only this chunk's ores and its neighbours' can light it.
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				LongList ores = ORES.get(ChunkPos.pack(x + dx, z + dz));
				if (ores != null) {
					check(level, ores);
				}
			}
		}
	}

	/** A block in a client chunk changed. */
	public static void blockChanged(final ClientLevel level, final BlockPos pos, final BlockState before, final BlockState after) {
		if (!active() || level != trackedLevel) {
			return;
		}

		boolean wasOre = GlowingOres.ore(before.getBlock()) != null;
		boolean isOre = GlowingOres.ore(after.getBlock()) != null;
		if (wasOre == isOre) {
			return;
		}

		LongList ores = ORES.get(ChunkPos.pack(pos.getX() >> 4, pos.getZ() >> 4));
		if (ores != null) {
			if (isOre) {
				ores.add(pos.asLong());
			} else {
				ores.rem(pos.asLong());
			}
		}

		level.getLightEngine().checkBlock(pos);
	}

	private static void check(final ClientLevel level, final LongList ores) {
		LevelLightEngine light = level.getLightEngine();
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int i = 0; i < ores.size(); i++) {
			light.checkBlock(pos.set(ores.getLong(i)));
		}
	}

	private static void scanLoaded(final Minecraft minecraft, final ClientLevel level) {
		int radius = minecraft.options.getEffectiveRenderDistance() + 2;
		ChunkPos centre = minecraft.player == null ? ChunkPos.ZERO : minecraft.player.chunkPosition();
		for (int x = centre.x() - radius; x <= centre.x() + radius; x++) {
			for (int z = centre.z() - radius; z <= centre.z() + radius; z++) {
				LevelChunk chunk = level.getChunkSource().getChunk(x, z, false);
				if (chunk != null && !ORES.containsKey(ChunkPos.pack(x, z))) {
					ORES.put(ChunkPos.pack(x, z), scan(level, chunk));
				}
			}
		}
	}

	private static LongList scan(final ClientLevel level, final LevelChunk chunk) {
		LongList ores = new LongArrayList();
		LevelChunkSection[] sections = chunk.getSections();
		int baseX = chunk.getPos().getMinBlockX();
		int baseZ = chunk.getPos().getMinBlockZ();
		for (int i = 0; i < sections.length; i++) {
			LevelChunkSection section = sections[i];
			if (section.hasOnlyAir() || !section.maybeHas(state -> GlowingOres.ore(state.getBlock()) != null)) {
				continue;
			}

			int baseY = level.getSectionYFromSectionIndex(i) << 4;
			for (int y = 0; y < 16; y++) {
				for (int z = 0; z < 16; z++) {
					for (int x = 0; x < 16; x++) {
						if (GlowingOres.ore(section.getBlockState(x, y, z).getBlock()) != null) {
							ores.add(BlockPos.asLong(baseX + x, baseY + y, baseZ + z));
						}
					}
				}
			}
		}

		return ores;
	}
}
