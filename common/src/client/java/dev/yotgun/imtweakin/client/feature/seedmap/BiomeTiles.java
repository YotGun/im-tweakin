package dev.yotgun.imtweakin.client.feature.seedmap;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.core.Holder;
import net.minecraft.util.Util;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import org.jspecify.annotations.Nullable;

/**
 * The biome picture of the map, cut into square tiles that are worked out in the background and kept on the GPU.
 * Each zoom level has its own tiles, one sample per pixel or so. While a tile is still being worked out, a coarser
 * one that's ready stands in for it, so zooming never shows holes.
 */
final class BiomeTiles {
	/** Samples along each side of a tile. */
	static final int SIZE = 64;
	/** Biomes only change every 4 blocks, so the finest level has one sample per 4 blocks. */
	private static final int MIN_STEP = 4;
	private static final int LEVELS = 9;
	private static final int MAX_TILES = 600;
	private static final int UPLOADS_PER_FRAME = 8;
	private static final long RELEASE_DELAY_MS = 1000L;
	/** The void between End islands. */
	private static final int VOID = 0xFF14111C;
	/** Textures still in use by a frame on its way to the screen are only freed a little later. */
	private static final Deque<Release> RELEASES = new ArrayDeque<>();

	private record Release(TextureResources texture, long at) {
	}

	private static final class Tile {
		private final int level;
		private final int x;
		private final int z;
		private volatile Holder<Biome> @Nullable [] biomes;
		private volatile @Nullable NativeImage pixels;
		private @Nullable TextureResources texture;
		private volatile boolean queued;
		private volatile boolean evicted;
		private long lastUsed;

		private Tile(final int level, final int x, final int z) {
			this.level = level;
			this.x = x;
			this.z = z;
		}
	}

	private final SeedWorld world;
	@SuppressWarnings("unchecked")
	private final Long2ObjectOpenHashMap<Tile>[] levels = new Long2ObjectOpenHashMap[LEVELS];
	private final List<Tile> requests = new ArrayList<>();
	private final List<Tile> ready = new ArrayList<>();
	private long frame;
	private int tileCount;
	private boolean complete;
	private volatile int epoch;

	BiomeTiles(final SeedWorld world) {
		this.world = world;
		for (int i = 0; i < LEVELS; i++) {
			this.levels[i] = new Long2ObjectOpenHashMap<>();
		}
	}

	private static int step(final int level) {
		return MIN_STEP << level;
	}

	/** The coarsest level that still has at least one sample per pixel. */
	static int levelFor(final double blocksPerPixel) {
		int level = 0;
		while (level < LEVELS - 1 && step(level) < blocksPerPixel) {
			level++;
		}

		return level;
	}

	/**
	 * Draws the biomes in the rectangle {@code left..right × top..bottom} (screen pixels) with block {@code centerX},
	 * {@code centerZ} in its middle, and asks for the tiles that are missing.
	 */
	void draw(
		final GuiGraphicsExtractor graphics, final int left, final int top, final int right, final int bottom,
		final double centerX, final double centerZ, final double blocksPerPixel
	) {
		this.frame++;
		processReleases();
		int level = levelFor(blocksPerPixel);
		int span = SIZE * step(level);
		double screenCenterX = (left + right) / 2.0;
		double screenCenterY = (top + bottom) / 2.0;
		double minBlockX = centerX - (screenCenterX - left) * blocksPerPixel;
		double minBlockZ = centerZ - (screenCenterY - top) * blocksPerPixel;
		double maxBlockX = centerX + (right - screenCenterX) * blocksPerPixel;
		double maxBlockZ = centerZ + (bottom - screenCenterY) * blocksPerPixel;
		int firstX = Math.floorDiv((int) Math.floor(minBlockX), span);
		int firstZ = Math.floorDiv((int) Math.floor(minBlockZ), span);
		int lastX = Math.floorDiv((int) Math.floor(maxBlockX), span);
		int lastZ = Math.floorDiv((int) Math.floor(maxBlockZ), span);
		this.complete = true;
		for (int tileX = firstX; tileX <= lastX; tileX++) {
			int x0 = (int) Math.floor(screenCenterX + (tileX * (double) span - centerX) / blocksPerPixel);
			int x1 = (int) Math.floor(screenCenterX + ((tileX + 1) * (double) span - centerX) / blocksPerPixel);
			for (int tileZ = firstZ; tileZ <= lastZ; tileZ++) {
				int y0 = (int) Math.floor(screenCenterY + (tileZ * (double) span - centerZ) / blocksPerPixel);
				int y1 = (int) Math.floor(screenCenterY + ((tileZ + 1) * (double) span - centerZ) / blocksPerPixel);
				Tile tile = this.use(level, tileX, tileZ);
				if (tile.texture != null) {
					graphics.blit(tile.texture.textureView(), tile.texture.sampler(), x0, y0, x1, y1, 0.0F, 1.0F, 0.0F, 1.0F);
					continue;
				}

				this.complete = false;
				this.request(tile);
				this.drawStandIn(graphics, tile, x0, y0, x1, y1);
			}
		}

		this.submitRequests(level, (firstX + lastX) / 2.0, (firstZ + lastZ) / 2.0);
		this.upload();
		this.evict();
	}

	/** Draws the matching part of the nearest coarser tile that's ready, and makes sure a quick preview is on its way. */
	private void drawStandIn(final GuiGraphicsExtractor graphics, final Tile tile, final int x0, final int y0, final int x1, final int y1) {
		for (int level = tile.level + 1; level < LEVELS; level++) {
			int factor = 1 << (level - tile.level);
			int parentX = Math.floorDiv(tile.x, factor);
			int parentZ = Math.floorDiv(tile.z, factor);
			Tile parent = this.levels[level].get(ChunkPos.pack(parentX, parentZ));
			if (level == tile.level + 2 && (parent == null || parent.texture == null)) {
				parent = this.use(level, parentX, parentZ);
				this.request(parent);
			}

			if (parent != null && parent.texture != null) {
				parent.lastUsed = this.frame;
				float u0 = (tile.x - parentX * factor) / (float) factor;
				float v0 = (tile.z - parentZ * factor) / (float) factor;
				float size = 1.0F / factor;
				graphics.blit(parent.texture.textureView(), parent.texture.sampler(), x0, y0, x1, y1, u0, u0 + size, v0, v0 + size);
				return;
			}
		}
	}

	private Tile use(final int level, final int x, final int z) {
		Tile tile = this.levels[level].computeIfAbsent(ChunkPos.pack(x, z), key -> {
			this.tileCount++;
			return new Tile(level, x, z);
		});
		tile.lastUsed = this.frame;
		return tile;
	}

	private void request(final Tile tile) {
		if (!tile.queued && tile.biomes == null) {
			this.requests.add(tile);
		}
	}

	/** Coarse tiles first (they cover more and are as quick), then from the middle out. */
	private void submitRequests(final int currentLevel, final double centerTileX, final double centerTileZ) {
		if (this.requests.isEmpty()) {
			return;
		}

		// The workers take the newest job first, so submit in reverse order of importance.
		this.requests.sort(Comparator.<Tile>comparingInt(tile -> tile.level).thenComparingDouble(tile -> {
			double scale = Math.scalb(1.0, currentLevel - tile.level);
			double dx = tile.x - centerTileX * scale;
			double dz = tile.z - centerTileZ * scale;
			return -(dx * dx + dz * dz);
		}));
		int jobEpoch = this.epoch;
		for (Tile tile : this.requests) {
			if (!tile.queued) {
				tile.queued = true;
				if (!MapWorkers.submit(() -> this.compute(tile, jobEpoch))) {
					tile.queued = false;
				}
			}
		}

		this.requests.clear();
	}

	private void compute(final Tile tile, final int jobEpoch) {
		try {
			if (jobEpoch != this.epoch || tile.evicted) {
				return;
			}

			int step = step(tile.level);
			// Each sample stands for a square of blocks, so take it from the middle of the square (on the 4-block biome grid).
			int middle = (step / 2) & ~3;
			@SuppressWarnings("unchecked")
			Holder<Biome>[] biomes = new Holder[SIZE * SIZE];
			this.world.sampleBiomes(tile.x * SIZE * step + middle, tile.z * SIZE * step + middle, step, SIZE, biomes);
			float[] islands = null;
			if (this.world.hasIslands()) {
				islands = new float[SIZE * SIZE];
				this.world.sampleIslands(tile.x * SIZE * step + middle, tile.z * SIZE * step + middle, step, SIZE, islands);
			}

			NativeImage image = new NativeImage(SIZE, SIZE, false);
			for (int i = 0; i < biomes.length; i++) {
				image.setPixel(i % SIZE, i / SIZE, islands != null && islands[i] < 0.0F ? VOID : BiomeColors.color(biomes[i]));
			}

			synchronized (tile) {
				if (jobEpoch != this.epoch || tile.evicted || tile.pixels != null || tile.texture != null) {
					image.close();
				} else {
					tile.pixels = image;
					tile.biomes = biomes;
				}
			}
		} finally {
			synchronized (this) {
				if (jobEpoch == this.epoch) {
					tile.queued = false;
				}
			}
		}
	}

	private void upload() {
		this.ready.clear();
		for (Long2ObjectOpenHashMap<Tile> tiles : this.levels) {
			for (Tile tile : tiles.values()) {
				if (tile.pixels != null && tile.texture == null && tile.lastUsed == this.frame) {
					this.ready.add(tile);
				}
			}
		}

		this.ready.sort(Comparator.comparingInt(tile -> -tile.level));
		int uploads = 0;
		for (Tile tile : this.ready) {
			if (uploads++ >= UPLOADS_PER_FRAME) {
				break;
			}

			synchronized (tile) {
				NativeImage pixels = tile.pixels;
				if (pixels != null) {
					tile.texture = TextureResources.from2dImage(() -> "I'm Tweakin seed map", pixels, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
					pixels.close();
					tile.pixels = null;
				}
			}
		}
	}

	/** Forgets the tiles that were used longest ago once there are too many. */
	private void evict() {
		if (this.tileCount <= MAX_TILES) {
			return;
		}

		List<Tile> all = new ArrayList<>(this.tileCount);
		for (Long2ObjectOpenHashMap<Tile> tiles : this.levels) {
			all.addAll(tiles.values());
		}

		all.sort(Comparator.comparingLong(tile -> tile.lastUsed));
		int remove = this.tileCount - MAX_TILES * 3 / 4;
		for (int i = 0; i < remove && i < all.size(); i++) {
			Tile tile = all.get(i);
			if (tile.lastUsed == this.frame) {
				break;
			}

			this.levels[tile.level].remove(ChunkPos.pack(tile.x, tile.z));
			this.tileCount--;
			this.free(tile);
		}
	}

	private void free(final Tile tile) {
		synchronized (tile) {
			tile.evicted = true;
			if (tile.pixels != null) {
				tile.pixels.close();
				tile.pixels = null;
			}
		}

		if (tile.texture != null) {
			RELEASES.add(new Release(tile.texture, Util.getMillis() + RELEASE_DELAY_MS));
			tile.texture = null;
		}
	}

	/** The biome shown at a block, from the finest tile that has it, or {@code null} if none does yet. */
	@Nullable Holder<Biome> shownBiomeAt(final int blockX, final int blockZ) {
		for (int level = 0; level < LEVELS; level++) {
			int step = step(level);
			int span = SIZE * step;
			Tile tile = this.levels[level].get(ChunkPos.pack(Math.floorDiv(blockX, span), Math.floorDiv(blockZ, span)));
			Holder<Biome>[] biomes = tile == null ? null : tile.biomes;
			if (biomes != null) {
				int x = Math.floorMod(blockX, span) / step;
				int z = Math.floorMod(blockZ, span) / step;
				return biomes[z * SIZE + x];
			}
		}

		return null;
	}

	/** Whether every tile drawn last frame was the right one, not a stand-in. */
	boolean complete() {
		return this.complete;
	}

	/** Forgets tiles waiting to be worked out (their jobs were dropped), so they're asked for again when next drawn. */
	synchronized void cancelQueued() {
		this.epoch++;
		for (Long2ObjectOpenHashMap<Tile> tiles : this.levels) {
			for (Tile tile : tiles.values()) {
				tile.queued = false;
			}
		}
	}

	/** Stops work that hasn't started and frees every texture. */
	void close() {
		this.epoch++;
		for (Long2ObjectOpenHashMap<Tile> tiles : this.levels) {
			for (Tile tile : tiles.values()) {
				this.free(tile);
			}

			tiles.clear();
		}

		this.tileCount = 0;
	}

	/** Frees textures whose last frame has surely been drawn. Called every frame the map is open and every tick. */
	static void processReleases() {
		long now = Util.getMillis();
		while (!RELEASES.isEmpty() && RELEASES.peekFirst().at() <= now) {
			RELEASES.pollFirst().texture().close();
		}
	}
}
