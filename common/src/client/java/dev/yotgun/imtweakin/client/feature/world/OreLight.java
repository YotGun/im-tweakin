package dev.yotgun.imtweakin.client.feature.world;

import dev.yotgun.imtweakin.client.config.Modules;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongList;
import dev.yotgun.imtweakin.client.platform.ClientPlatform;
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
	private static final it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet pending = new it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet();
	/** {@link GlowingOres#key()} when the world was last lit, or {@code null} if it hasn't been yet. */
	private static @Nullable String appliedKey;
	/** The ore light level the world is lit with. Changes to the setting wait while the menu is open. */
	private static volatile int appliedLevel;

	private OreLight() {
	}

	public static void register() {
		ClientPlatform.INSTANCE.onChunkUnload((level, chunk) -> {
			if (level == trackedLevel) {
				ORES.remove(chunk.getPos().pack());
			}
		});
	}

	/** The light a block gives off in the client's light engine: its own, or the ore light if more. */
	public static int emission(final BlockState state) {
		int level = appliedLevel;
		if (level <= 0) {
			return 0;
		}

		GlowingOres.Ore ore = GlowingOres.ore(state.getBlock());
		return ore != null && GlowingOres.glows(ore) ? level : 0;
	}

	private static int level() {
		return Modules.GLOWING_ORES.enabled() && !Modules.LIGHT_OVERLAY.enabled() ? Modules.GLOWING_ORES_LIGHT.getInt() : 0;
	}

	private static boolean active() {
		return appliedLevel > 0;
	}

	/**
	 * Re-lights the world when the setting (or which ores glow) changes. Called every client tick. A new light level
	 * waits until the menu is closed, as re-lighting for every step of the slider while it's dragged would lag.
	 */
	public static void tick(final Minecraft minecraft) {
		ClientLevel level = minecraft.level;
		if (level != trackedLevel) {
			ORES.clear();
			pending.clear();
			trackedLevel = level;
			appliedKey = null;
			appliedLevel = 0;
		}

		if (level == null) {
			return;
		}

		drain(level);
		String key = Modules.GLOWING_ORES.enabled() + "|" + Modules.GLOWING_ORES_DEEPSLATE.get()
			+ "|" + Modules.GLOWING_ORES_NETHER.get() + "|" + Modules.GLOWING_ORES_COAL.get();
		int wanted = level();
		boolean sameOres = key.equals(appliedKey);
		if (sameOres && wanted == appliedLevel || sameOres && !Modules.LIGHT_OVERLAY.enabled() && ResourceWatcher.inMenu(minecraft.gui.screen())) {
			return;
		}

		boolean first = appliedKey == null;
		if (!first && !active() && wanted <= 0) {
			// Off before and after: nothing is lit, so there is nothing to redo.
			appliedKey = key;
			return;
		}

		appliedKey = key;
		appliedLevel = wanted;
		if (active()) {
			scanLoaded(minecraft, level);
		}

		pending.addAll(ORES.keySet());
	}

	/** The server's light for chunk {@code x, z} was just applied, replacing any ore light in it. */
	public static void lightApplied(final ClientLevel level, final int x, final int z) {
		if (!active() || level != trackedLevel) {
			return;
		}

		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				pending.add(ChunkPos.pack(x + dx, z + dz));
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
			if (wasOre && emission(before) != emission(after)) {
				level.getLightEngine().checkBlock(pos);
			}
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
				pending.add(ChunkPos.pack(x, z));
			}
		}
	}

	/** Do not present estimates until cosmetic light has drained from the client engine. */
	public static boolean diagnosticsReady(ClientLevel level) {
		return trackedLevel == level && !active() && pending.isEmpty() && !level.getLightEngine().hasLightWork();
	}

	private static void drain(ClientLevel level) {
		long deadline = System.nanoTime() + 1_500_000;
		while (!pending.isEmpty() && System.nanoTime() < deadline) {
			long key = pending.removeFirstLong();
			LevelChunk chunk = level.getChunkSource().getChunkNow(ChunkPos.getX(key), ChunkPos.getZ(key));
			if (chunk == null) {
				ORES.remove(key);
				continue;
			}
			LongList ores = ORES.get(key);
			if (ores == null && active()) {
				ores = scan(level, chunk);
				ORES.put(key, ores);
			}
			if (ores != null) {
				check(level, ores);
				if (!active()) {
					ORES.remove(key);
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
