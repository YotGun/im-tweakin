package dev.yotgun.imtweakin.client.feature.seedmap;

import dev.yotgun.imtweakin.ImTweakin;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.LayeredRegistryAccess;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.RegistryDataLoader;
import net.minecraft.server.RegistryLayer;
import net.minecraft.server.WorldLoader;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.server.packs.repository.ServerPacksSource;
import net.minecraft.server.packs.resources.CloseableResourceManager;
import net.minecraft.tags.TagLoader;
import net.minecraft.util.Util;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldDimensions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.minecraft.world.level.storage.LevelStorageSource;
import org.jspecify.annotations.Nullable;

/**
 * Vanilla world generation without a world: the same registries "Create New World" loads from the built-in data
 * pack (biomes, noise, structures, their tags) plus a structure template manager, so a typed-in seed can be
 * mapped on the title screen or on a server. Loaded once, the first time it's needed, on its own thread.
 */
final class VanillaWorldgen {
	record Data(RegistryAccess.Frozen worldgen, WorldDimensions dimensions, StructureTemplateManager templates) {
	}

	private static @Nullable CompletableFuture<Data> loading;

	private VanillaWorldgen() {
	}

	static CompletableFuture<Data> get() {
		if (loading == null || loading.isCompletedExceptionally()) {
			loading = CompletableFuture.supplyAsync(VanillaWorldgen::load, task -> {
				Thread thread = new Thread(task, "I'm Tweakin worldgen loader");
				thread.setDaemon(true);
				thread.start();
			});
		}

		return loading;
	}

	private static Data load() {
		long start = Util.getMillis();
		// The resource manager stays open: structure templates are read from it when first needed.
		PackRepository packs = new PackRepository(new ServerPacksSource(Minecraft.getInstance().directoryValidator()));
		CloseableResourceManager resources = new WorldLoader.PackConfig(packs, WorldDataConfiguration.DEFAULT, false, true).createResourceManager().getSecond();
		try {
			LayeredRegistryAccess<RegistryLayer> layers = RegistryLayer.createRegistryAccess();
			// Tags of the built-in registries (blocks, items...) are only used while loading here, never bound globally.
			List<Registry.PendingTags<?>> staticTags = TagLoader.loadTagsForExistingRegistries(resources, layers.getLayer(RegistryLayer.STATIC));
			List<HolderLookup.RegistryLookup<?>> context = TagLoader.buildUpdatedLookups(layers.getAccessForLoading(RegistryLayer.WORLD), staticTags);
			RegistryAccess.Frozen worldgen = RegistryDataLoader.load(resources, context, RegistryDataLoader.WORLD_REGISTRIES, Util.backgroundExecutor()).join();
			// The dimensions of a default ("Normal") world, as Create New World makes them.
			WorldDimensions dimensions = WorldPresets.createNormalWorldDimensions(worldgen);
			StructureTemplateManager templates = new StructureTemplateManager(resources, storage(), Minecraft.getInstance().getFixerUpper(), BuiltInRegistries.BLOCK);
			ImTweakin.LOGGER.info("Loaded world generation for the seed map in {} ms", Util.getMillis() - start);
			return new Data(worldgen, dimensions, templates);
		} catch (RuntimeException | Error e) {
			resources.close();
			throw e;
		}
	}

	/**
	 * The template manager also looks for saved structures of a world; give it an empty folder of its own
	 * (outside the saves folder, so it never shows up as a world).
	 */
	private static LevelStorageSource.LevelStorageAccess storage() {
		try {
			Path folder = Path.of(System.getProperty("java.io.tmpdir"), "imtweakin-seed-map");
			try {
				return LevelStorageSource.createDefault(folder).createAccess("templates");
			} catch (IOException e) {
				// Another game instance holds the lock on the shared folder.
				Path temp = Files.createTempDirectory("imtweakin-seed-map");
				LevelStorageSource.LevelStorageAccess access = LevelStorageSource.createDefault(temp).createAccess("templates");
				registerCleanup(temp, access);
				return access;
			}
		} catch (IOException e) {
			throw new IllegalStateException("No folder for the seed map's structure templates", e);
		}
	}

	private static void registerCleanup(final Path dir, final LevelStorageSource.LevelStorageAccess access) {
		Runtime.getRuntime().addShutdownHook(new Thread(() -> {
			try {
				access.close();
			} catch (IOException ignored) {
			}
			try (var stream = Files.walk(dir)) {
				stream.sorted(java.util.Comparator.reverseOrder()).forEach(path -> {
					try {
						Files.deleteIfExists(path);
					} catch (IOException ignored) {
					}
				});
			} catch (IOException ignored) {
			}
		}, "imtweakin-seedmap-cleanup"));
	}
}
