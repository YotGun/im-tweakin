package dev.yotgun.imtweakin.client.feature.seedmap;

import dev.yotgun.imtweakin.ImTweakin;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import dev.yotgun.imtweakin.client.platform.ClientPlatform;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Util;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import org.jspecify.annotations.Nullable;

/**
 * The seed map's content: one dimension of one seed, with its biome tiles and structure scan. The last one is
 * kept when the map closes, so opening it again picks up where it was.
 */
public final class SeedMaps {
	public enum Status {
		READY,
		/** World generation is still being loaded or set up. */
		LOADING,
		FAILED
	}

	private record Key(@Nullable IntegratedServer server, long seed, ResourceKey<Level> dimension) {
	}

	/** One dimension of one seed, ready to draw. */
	public static final class Content {
		private final Key key;
		private final SeedWorld world;
		private final BiomeTiles tiles;
		private final StructureScanner structures;

		private Content(final Key key, final SeedWorld world) {
			this.key = key;
			this.world = world;
			this.tiles = new BiomeTiles(world);
			this.structures = new StructureScanner(world);
		}

		public long seed() {
			return this.world.seed;
		}

		public ResourceKey<Level> dimension() {
			return this.world.dimension;
		}

		/** Whether this is the player's own singleplayer world (so its real spawn point and data packs are used). */
		public boolean isOwnWorld() {
			return this.world.server != null;
		}

		public @Nullable BlockPos spawn() {
			return this.world.spawn;
		}

		public boolean exactSpawn() {
			return this.world.exactSpawn;
		}

		public Set<StructureKind> structureKinds() {
			return this.structures.kinds();
		}

		public void drawBiomes(
			final GuiGraphicsExtractor graphics, final int left, final int top, final int right, final int bottom,
			final double centerX, final double centerZ, final double blocksPerPixel
		) {
			this.tiles.draw(graphics, left, top, right, bottom, centerX, centerZ, blocksPerPixel);
		}

		public void forEachStructure(
			final int minX, final int minZ, final int maxX, final int maxZ, final double blocksPerPixel, final Set<StructureKind> shown, final Consumer<Found> consumer
		) {
			this.structures.forEachIn(minX, minZ, maxX, maxZ, (float) blocksPerPixel, shown, found -> consumer.accept(
				new Found(found.kind(), StructureKind.nameOf(found.key(), found.kind()), found.pos())
			));
		}

		/** The biome shown at a block (computed directly if its tile isn't ready yet). */
		public Holder<Biome> biomeAt(final int x, final int z) {
			Holder<Biome> shown = this.tiles.shownBiomeAt(x, z);
			return shown != null ? shown : this.world.biomeAt(x, z);
		}

		/** Whether the biomes on screen are final and no structures are still being looked for. */
		public boolean idle() {
			return this.tiles.complete() && !MapWorkers.busy();
		}

		private void close() {
			this.structures.cancel();
			this.tiles.close();
		}
	}

	/** A structure as the map shows it. */
	public record Found(StructureKind kind, Component name, BlockPos pos) {
	}

	private static @Nullable Content current;
	private static @Nullable Key loadingKey;
	private static long startAfter;
	private static @Nullable CompletableFuture<Content> loading;

	private SeedMaps() {
	}

	public static void init() {
		// Content made from a singleplayer world holds on to its server; let go of it when leaving the world.
		ClientPlatform.INSTANCE.onDisconnect((handler, minecraft) -> minecraft.execute(() -> {
			if (current != null && current.key.server() != null || loadingKey != null) {
				release();
			}
		}));
		ClientPlatform.INSTANCE.onTickEnd(minecraft -> BiomeTiles.processReleases());
	}

	/**
	 * The content for {@code seed} in {@code dimension}, or {@code null} while it's being set up. With {@code server}
	 * the running world's own generator is used; without, a default world with that seed.
	 */
	public static @Nullable Content get(final @Nullable IntegratedServer server, final long seed, final ResourceKey<Level> dimension) {
		Key key = new Key(server, seed, dimension);
		if (!key.equals(loadingKey)) {
			stopLoading();
		}
		if (current != null && current.key.equals(key)) {
			return current;
		}

		if (server != null) {
			SeedWorld world = SeedWorld.fromServer(server, dimension);
			return world == null ? null : replace(new Content(key, world));
		}

		if (loadingKey == null) {
			loadingKey = key;
			startAfter = Util.getMillis() + 180;
		}
		if (Util.getMillis() < startAfter) {
			return null;
		}
		if (loading == null) {
			// Setting up the noise for a seed takes a moment, so it's done off the render thread too.
			loading = VanillaWorldgen.get().thenApplyAsync(data -> {
				SeedWorld world = SeedWorld.fromVanilla(data, seed, dimension);
				if (world == null) {
					throw new IllegalStateException("Unsupported seed map dimension " + dimension.identifier());
				}
				return new Content(key, world);
			}, Util.backgroundExecutor());
			loading.whenComplete((content, error) -> {
				if (error != null && !(error instanceof java.util.concurrent.CancellationException)) {
					ImTweakin.LOGGER.error("Could not set up the seed map", error);
				}
			});
		}

		if (loading.isDone() && !loading.isCompletedExceptionally()) {
			Content content = loading.join();
			loading = null;
			loadingKey = null;
			return content == null ? null : replace(content);
		}

		return null;
	}

	/** Whether biomes or structures are still being worked out. */
	public static boolean busy() {
		return MapWorkers.busy();
	}

	/** Why {@link #get} returned {@code null}: still loading, or it went wrong. */
	public static Status status() {
		return loading != null && loading.isCompletedExceptionally() ? Status.FAILED : Status.LOADING;
	}

	private static Content replace(final Content content) {
		if (current != null && current != content) {
			current.close();
			MapWorkers.cancelQueued();
		}

		current = content;
		return content;
	}

	/** Stops all work and frees the textures; the next {@link #get} starts over. */
	private static void stopLoading() {
		loadingKey = null;
		if (loading != null) {
			loading.cancel(false);
			loading = null;
		}
	}

	public static void release() {
		stopLoading();
		if (current != null) {
			current.close();
			current = null;
		}

		MapWorkers.cancelQueued();
	}

	/** Stops scans that haven't started yet, e.g. when the map closes. Done work is kept. */
	public static void pause() {
		stopLoading();
		if (current != null) {
			current.structures.cancel();
			current.tiles.cancelQueued();
		}

		MapWorkers.cancelQueued();
	}
}
