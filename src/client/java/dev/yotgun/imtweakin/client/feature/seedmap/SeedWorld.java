package dev.yotgun.imtweakin.client.feature.seedmap;

import java.util.Optional;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.biome.NoiseBiomeResolver;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.densityfunction.DensityBuffer;
import net.minecraft.world.level.levelgen.densityfunction.DensityVolume;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import org.jspecify.annotations.Nullable;

/**
 * One dimension of one seed, as the game itself would generate it: the chunk generator, its noise and the
 * structure placement state.
 *
 * <p>In singleplayer this is the running world's own generator (so data packs, world types and Large Biomes are
 * all accounted for). For a typed-in seed it's built from the vanilla data, exactly as a new default world would be.
 * Everything here is safe to use from several threads at once, like the game's own world generation threads do.
 */
public final class SeedWorld {
	final long seed;
	final ResourceKey<Level> dimension;
	final HolderGetter.Provider registries;
	final ChunkGenerator generator;
	final BiomeSource biomeSource;
	final RandomState randomState;
	final ChunkGeneratorStructureState structures;
	final StructureTemplateManager templates;
	final LevelHeightAccessor height;
	/** Where new players spawn, or {@code null} outside the Overworld. */
	final @Nullable BlockPos spawn;
	/** Whether {@link #spawn} is the real spawn point rather than the game's first guess. */
	final boolean exactSpawn;
	/** The integrated server this came from, or {@code null} for a typed-in seed. */
	final @Nullable IntegratedServer server;
	/**
	 * Overworld biomes depend on depth (caves are biomes too). The map shows what's on the surface, which is what
	 * vanilla picks at depth 0, so the 2D map needs no terrain height.
	 */
	private final boolean surfaceBiomes;
	private final int sampleY;
	private @Nullable NoiseBiomeResolver renderThreadResolver;
	private Climate.@Nullable Sampler renderThreadSampler;

	private SeedWorld(
		final long seed,
		final ResourceKey<Level> dimension,
		final HolderGetter.Provider registries,
		final ChunkGenerator generator,
		final RandomState randomState,
		final ChunkGeneratorStructureState structures,
		final StructureTemplateManager templates,
		final LevelHeightAccessor height,
		final @Nullable BlockPos spawn,
		final boolean exactSpawn,
		final @Nullable IntegratedServer server
	) {
		this.seed = seed;
		this.dimension = dimension;
		this.registries = registries;
		this.generator = generator;
		this.biomeSource = generator.getBiomeSource();
		this.randomState = randomState;
		this.structures = structures;
		this.templates = templates;
		this.height = height;
		this.spawn = spawn;
		this.exactSpawn = exactSpawn;
		this.server = server;
		this.surfaceBiomes = dimension == Level.OVERWORLD && this.biomeSource instanceof MultiNoiseBiomeSource;
		this.sampleY = dimension == Level.OVERWORLD ? generator.getSeaLevel() : Math.max(height.getMinY(), 64);
	}

	/** The running singleplayer world's own generator for {@code dimension}, if that dimension exists. */
	static @Nullable SeedWorld fromServer(final IntegratedServer server, final ResourceKey<Level> dimension) {
		ServerLevel level = server.getLevel(dimension);
		if (level == null) {
			return null;
		}

		ServerChunkCache chunks = level.getChunkSource();
		BlockPos spawn = dimension == Level.OVERWORLD ? level.getRespawnData().pos() : null;
		return new SeedWorld(level.getSeed(), dimension, server.registryAccess(), chunks.getGenerator(), chunks.randomState(),
			chunks.getGeneratorState(), server.getStructureTemplateManager(), level, spawn, true, server);
	}

	/** {@code dimension} of a new default world with {@code seed}. */
	static @Nullable SeedWorld fromVanilla(final VanillaWorldgen.Data data, final long seed, final ResourceKey<Level> dimension) {
		ResourceKey<LevelStem> stemKey = ResourceKey.create(Registries.LEVEL_STEM, dimension.identifier());
		LevelStem stem = data.dimensions().get(stemKey).orElse(null);
		if (stem == null) {
			return null;
		}

		DimensionType type = stem.type().value();
		LevelHeightAccessor height = LevelHeightAccessor.create(type.minY(), type.height());
		ChunkGenerator generator = stem.generator();
		RandomState randomState = RandomState.createForGenerator(data.worldgen().lookupOrThrow(Registries.NOISE), seed, generator, height);
		ChunkGeneratorStructureState structures = generator.createState(data.worldgen().lookupOrThrow(Registries.STRUCTURE_SET), randomState, seed);
		structures.ensureStructuresGenerated();
		BlockPos spawn = null;
		if (dimension == Level.OVERWORLD) {
			ChunkPos origin = structures.getDimensionOrigin();
			spawn = new BlockPos(origin.getMiddleBlockX(), generator.getSeaLevel(), origin.getMiddleBlockZ());
		}

		return new SeedWorld(seed, dimension, data.worldgen(), generator, randomState, structures, data.templates(), height, spawn, false, null);
	}

	/** A climate sampler for one thread; vanilla makes one per task the same way. */
	Climate.Sampler newSampler() {
		return this.randomState.createClimateSampler(SamplerContext.builder().enableCaches().build());
	}

	/**
	 * Fills {@code out} (row by row, {@code size} × {@code size}) with the surface biomes of a square of the map
	 * that starts at block {@code minX}, {@code minZ} and has one sample every {@code step} blocks.
	 */
	void sampleBiomes(final int minX, final int minZ, final int step, final int size, final Holder<Biome>[] out) {
		Climate.Sampler sampler = this.newSampler();
		if (this.biomeSource instanceof MultiNoiseBiomeSource multiNoise) {
			// The whole square in one go, the way vanilla fills a chunk's biomes, instead of point by point.
			DensityVolume volume = new DensityVolume(size, 1, size, minX, QuartPos.toBlock(QuartPos.fromBlock(this.sampleY)), minZ, step, 4, step);
			DensityBuffer temperature = DensityBuffer.createUnpooled(volume.size());
			DensityBuffer humidity = DensityBuffer.createUnpooled(volume.size());
			DensityBuffer continentalness = DensityBuffer.createUnpooled(volume.size());
			DensityBuffer erosion = DensityBuffer.createUnpooled(volume.size());
			DensityBuffer weirdness = DensityBuffer.createUnpooled(volume.size());
			DensityBuffer depth = this.surfaceBiomes ? null : DensityBuffer.createUnpooled(volume.size());
			sampler.temperature().sampleVolume(temperature, volume);
			sampler.humidity().sampleVolume(humidity, volume);
			sampler.continentalness().sampleVolume(continentalness, volume);
			sampler.erosion().sampleVolume(erosion, volume);
			sampler.weirdness().sampleVolume(weirdness, volume);
			if (depth != null) {
				sampler.depth().sampleVolume(depth, volume);
			}

			for (int x = 0; x < size; x++) {
				for (int z = 0; z < size; z++) {
					int i = volume.indexUnchecked(x, 0, z);
					out[z * size + x] = multiNoise.getNoiseBiome(Climate.target(
						temperature.get(i), humidity.get(i), continentalness.get(i), erosion.get(i), depth == null ? 0.0F : depth.get(i), weirdness.get(i)
					));
				}
			}
		} else {
			NoiseBiomeResolver resolver = this.biomeSource.createResolver(sampler);
			int quartY = QuartPos.fromBlock(this.sampleY);
			for (int z = 0; z < size; z++) {
				for (int x = 0; x < size; x++) {
					out[z * size + x] = resolver.getNoiseBiome(QuartPos.fromBlock(minX + x * step), quartY, QuartPos.fromBlock(minZ + z * step));
				}
			}
		}
	}

	/** Whether this is the End: mostly void, so the map shows where the islands are rather than only biomes. */
	boolean hasIslands() {
		return this.dimension == Level.END;
	}

	/**
	 * End only: how solid the ground is at each sample, in the same layout as {@link #sampleBiomes}. Above 0 is an
	 * island. It's the same island noise the End's biomes are picked from.
	 */
	void sampleIslands(final int minX, final int minZ, final int step, final int size, final float[] out) {
		DensityVolume volume = new DensityVolume(size, 1, size, minX, 0, minZ, step, 4, step);
		DensityBuffer islands = DensityBuffer.createUnpooled(volume.size());
		this.newSampler().erosion().sampleVolume(islands, volume);
		for (int x = 0; x < size; x++) {
			for (int z = 0; z < size; z++) {
				out[z * size + x] = islands.get(volume.indexUnchecked(x, 0, z));
			}
		}
	}

	/** The surface biome at one block, for the pointer. Render thread only. */
	Holder<Biome> biomeAt(final int x, final int z) {
		if (this.renderThreadSampler == null) {
			this.renderThreadSampler = this.newSampler();
			this.renderThreadResolver = this.biomeSource.createResolver(this.renderThreadSampler);
		}

		int quartX = QuartPos.fromBlock(x);
		int quartY = QuartPos.fromBlock(this.sampleY);
		int quartZ = QuartPos.fromBlock(z);
		if (this.surfaceBiomes && this.biomeSource instanceof MultiNoiseBiomeSource multiNoise) {
			Climate.TargetPoint point = this.renderThreadSampler.sample(quartX, quartY, quartZ);
			return multiNoise.getNoiseBiome(new Climate.TargetPoint(
				point.temperature(), point.humidity(), point.continentalness(), point.erosion(), 0L, point.weirdness()
			));
		}

		return this.renderThreadResolver.getNoiseBiome(quartX, quartY, quartZ);
	}

	/** Whether this is the dimension and seed of the world the player is in right now. */
	boolean isWorld(final long worldSeed, final ResourceKey<Level> worldDimension) {
		return this.seed == worldSeed && this.dimension == worldDimension;
	}

	static Optional<ResourceKey<Level>> vanillaDimension(final ResourceKey<Level> dimension) {
		return dimension == Level.OVERWORLD || dimension == Level.NETHER || dimension == Level.END ? Optional.of(dimension) : Optional.empty();
	}
}
