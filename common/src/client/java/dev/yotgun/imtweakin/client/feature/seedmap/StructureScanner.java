package dev.yotgun.imtweakin.client.feature.seedmap;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.placement.ConcentricRingsStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;
import org.jspecify.annotations.Nullable;

/**
 * Finds the structures of a {@link SeedWorld} with the game's own rules: the same placement grid, the same pick
 * between the structures of a set (fortress or bastion) and the same biome and terrain checks. Only the pieces of
 * a structure aren't built, which is the slow part and not needed to know where it is.
 *
 * <p>The world is scanned region by region in the background, as the map shows it; results are kept, so panning
 * back is instant.
 */
final class StructureScanner {
	record Found(StructureKind kind, ResourceKey<Structure> key, BlockPos pos) {
	}

	private enum Mode {
		/** One possible chunk per grid cell (villages, temples...). */
		SPREAD,
		/** Any chunk can have one, with a small chance (mineshafts, buried treasure): scanned 16 × 16 chunks at a time. */
		DENSE,
		/** A fixed list of positions worked out once (strongholds). */
		RINGS,
		/** Only the chunk at the dimension's origin. */
		ORIGIN
	}

	/** Caps cached regions per structure layer so panning endlessly cannot grow RAM without bound. */
	private static final int MAX_CACHED_REGIONS = 2048;

	/** One structure set, e.g. all five kinds of village, and what has been found of it so far. */
	private static final class Layer {
		private final Holder<StructureSet> set;
		private final StructurePlacement placement;
		private final Mode mode;
		private final int regionChunks;
		private final EnumSet<StructureKind> kinds;
		private final float maxBlocksPerPixel;
		private final Map<Long, List<Found>> done = Collections.synchronizedMap(new LinkedHashMap<>(256, 0.75F, true) {
			@Override
			protected boolean removeEldestEntry(final Map.Entry<Long, List<Found>> eldest) {
				return size() > MAX_CACHED_REGIONS;
			}
		});
		private final Set<Long> queued = ConcurrentHashMap.newKeySet();

		private Layer(final Holder<StructureSet> set, final Mode mode, final int regionChunks, final EnumSet<StructureKind> kinds) {
			this.set = set;
			this.placement = set.value().placement();
			this.mode = mode;
			this.regionChunks = regionChunks;
			this.kinds = kinds;
			this.maxBlocksPerPixel = (float) kinds.stream().mapToDouble(StructureKind::maxBlocksPerPixelForDots).max().orElse(0.0);
		}
	}

	private record Pending(Layer layer, long key, int regionX, int regionZ, double distance) {
	}

	private final SeedWorld world;
	private final ChunkGeneratorStructureState state;
	private final List<Layer> layers = new ArrayList<>();
	private final EnumSet<StructureKind> kinds = EnumSet.noneOf(StructureKind.class);
	private final List<Pending> pending = new ArrayList<>();
	private volatile int epoch;

	StructureScanner(final SeedWorld world) {
		this.world = world;
		this.state = world.structures;
		for (Holder<StructureSet> set : this.state.possibleStructureSets()) {
			EnumSet<StructureKind> setKinds = EnumSet.noneOf(StructureKind.class);
			for (StructureSet.StructureSelectionEntry entry : set.value().structures()) {
				StructureKind kind = StructureKind.of(entry.structure());
				if (kind != null) {
					setKinds.add(kind);
				}
			}

			if (setKinds.isEmpty()) {
				continue;
			}

			Layer layer = switch (set.value().placement()) {
				case RandomSpreadStructurePlacement spread when spread.spacing() <= 2 -> new Layer(set, Mode.DENSE, 16, setKinds);
				case RandomSpreadStructurePlacement spread -> new Layer(set, Mode.SPREAD, spread.spacing(), setKinds);
				case ConcentricRingsStructurePlacement ignored -> new Layer(set, Mode.RINGS, 0, setKinds);
				default -> new Layer(set, Mode.ORIGIN, 0, setKinds);
			};
			this.layers.add(layer);
			this.kinds.addAll(setKinds);
		}
	}

	/** The kinds of structure this dimension can have. */
	EnumSet<StructureKind> kinds() {
		return this.kinds;
	}

	/** Stops scans that haven't started; their regions are scanned again when next needed. */
	synchronized void cancel() {
		this.epoch++;
		for (Layer layer : this.layers) {
			layer.queued.clear();
		}
	}

	/**
	 * Hands every structure found inside the block rectangle to {@code consumer}, and starts scanning the parts that
	 * haven't been scanned yet, nearest to the middle first. Render thread only.
	 */
	void forEachIn(
		final int minX, final int minZ, final int maxX, final int maxZ, final float blocksPerPixel, final Set<StructureKind> shown, final Consumer<Found> consumer
	) {
		double centerChunkX = (minX + maxX) / 32.0;
		double centerChunkZ = (minZ + maxZ) / 32.0;
		// Structures sit up to a few dozen blocks from their chunk, so look a little past the edges.
		int minChunkX = Math.floorDiv(minX, 16) - 3;
		int minChunkZ = Math.floorDiv(minZ, 16) - 3;
		int maxChunkX = Math.floorDiv(maxX, 16) + 3;
		int maxChunkZ = Math.floorDiv(maxZ, 16) + 3;
		for (Layer layer : this.layers) {
			if (blocksPerPixel > layer.maxBlocksPerPixel || !containsAny(shown, layer.kinds)) {
				continue;
			}

			if (layer.mode == Mode.RINGS || layer.mode == Mode.ORIGIN) {
				this.visit(layer, 0L, 0, 0, 0.0, minX, minZ, maxX, maxZ, blocksPerPixel, shown, consumer);
				continue;
			}

			int size = layer.regionChunks;
			for (int regionX = Math.floorDiv(minChunkX, size); regionX <= Math.floorDiv(maxChunkX, size); regionX++) {
				for (int regionZ = Math.floorDiv(minChunkZ, size); regionZ <= Math.floorDiv(maxChunkZ, size); regionZ++) {
					double dx = (regionX + 0.5) * size - centerChunkX;
					double dz = (regionZ + 0.5) * size - centerChunkZ;
					this.visit(layer, ChunkPos.pack(regionX, regionZ), regionX, regionZ, dx * dx + dz * dz, minX, minZ, maxX, maxZ, blocksPerPixel, shown, consumer);
				}
			}
		}

		this.submitPending();
	}

	private void visit(
		final Layer layer, final long key, final int regionX, final int regionZ, final double distance,
		final int minX, final int minZ, final int maxX, final int maxZ, final float blocksPerPixel, final Set<StructureKind> shown, final Consumer<Found> consumer
	) {
		List<Found> found = layer.done.get(key);
		if (found == null) {
			if (!layer.queued.contains(key)) {
				this.pending.add(new Pending(layer, key, regionX, regionZ, distance));
			}

			return;
		}

		for (Found structure : found) {
			BlockPos pos = structure.pos();
			if (shown.contains(structure.kind()) && blocksPerPixel <= structure.kind().maxBlocksPerPixelForDots()
				&& pos.getX() >= minX && pos.getX() <= maxX && pos.getZ() >= minZ && pos.getZ() <= maxZ) {
				consumer.accept(structure);
			}
		}
	}

	/** The workers take the newest job first, so the farthest regions go in first and the nearest last. */
	private void submitPending() {
		if (this.pending.isEmpty()) {
			return;
		}

		this.pending.sort(Comparator.comparingDouble(Pending::distance).reversed());
		int skip = Math.max(0, this.pending.size() - 400);
		int jobEpoch = this.epoch;
		for (int i = skip; i < this.pending.size(); i++) {
			Pending job = this.pending.get(i);
			if (job.layer().queued.add(job.key())) {
				if (!MapWorkers.submit(() -> this.scan(job.layer(), job.key(), job.regionX(), job.regionZ(), jobEpoch))) {
					job.layer().queued.remove(job.key());
				}
			}
		}

		this.pending.clear();
	}

	private void scan(final Layer layer, final long key, final int regionX, final int regionZ, final int jobEpoch) {
		if (jobEpoch != this.epoch) {
			return;
		}

		try {
			Climate.Sampler sampler = this.world.newSampler();
			List<Found> found = new ArrayList<>(1);
			switch (layer.mode) {
				case SPREAD -> {
					RandomSpreadStructurePlacement spread = (RandomSpreadStructurePlacement) layer.placement;
					ChunkPos chunk = spread.getPotentialStructureChunk(this.state.getLevelSeed(), regionX * layer.regionChunks, regionZ * layer.regionChunks);
					if (spread.isStructureChunk(this.state, chunk.x(), chunk.z())) {
						this.addIfGenerates(layer, chunk, sampler, found);
					}
				}
				case DENSE -> {
					for (int x = 0; x < layer.regionChunks; x++) {
						for (int z = 0; z < layer.regionChunks; z++) {
							int chunkX = regionX * layer.regionChunks + x;
							int chunkZ = regionZ * layer.regionChunks + z;
							if (layer.placement.isStructureChunk(this.state, chunkX, chunkZ)) {
								this.addIfGenerates(layer, new ChunkPos(chunkX, chunkZ), sampler, found);
							}
						}
					}
				}
				case RINGS -> {
					List<ChunkPos> positions = this.state.getRingPositionsFor((ConcentricRingsStructurePlacement) layer.placement);
					if (positions != null) {
						for (ChunkPos chunk : positions) {
							this.addIfGenerates(layer, chunk, sampler, found);
						}
					}
				}
				case ORIGIN -> {
					ChunkPos origin = this.state.getDimensionOrigin();
					if (layer.placement.isStructureChunk(this.state, origin.x(), origin.z())) {
						this.addIfGenerates(layer, origin, sampler, found);
					}
				}
			}

			if (jobEpoch == this.epoch) {
				layer.done.put(key, found.isEmpty() ? List.of() : List.copyOf(found));
			}
		} finally {
			synchronized (this) {
				if (jobEpoch == this.epoch) {
					layer.queued.remove(key);
				}
			}
		}
	}

	/** Picks between the structures of the set like vanilla: at random by weight, trying the next if one can't generate here. */
	private void addIfGenerates(final Layer layer, final ChunkPos chunk, final Climate.Sampler sampler, final List<Found> out) {
		List<StructureSet.StructureSelectionEntry> entries = layer.set.value().structures();
		if (entries.size() == 1) {
			this.attempt(entries.getFirst().structure(), chunk, sampler, out);
			return;
		}

		List<StructureSet.StructureSelectionEntry> options = new ArrayList<>(entries);
		WorldgenRandom random = new WorldgenRandom(new LegacyRandomSource(0L));
		random.setLargeFeatureSeed(this.state.getLevelSeed(), chunk.x(), chunk.z());
		int total = 0;
		for (StructureSet.StructureSelectionEntry option : options) {
			total += option.weight();
		}

		while (!options.isEmpty()) {
			int choice = random.nextInt(total);
			int index = 0;
			for (StructureSet.StructureSelectionEntry option : options) {
				choice -= option.weight();
				if (choice < 0) {
					break;
				}

				index++;
			}

			StructureSet.StructureSelectionEntry selected = options.get(index);
			if (this.attempt(selected.structure(), chunk, sampler, out)) {
				return;
			}

			options.remove(index);
			total -= selected.weight();
		}
	}

	/** Whether {@code structure} generates in {@code chunk}; if so (and the map shows its kind) it's added to {@code out}. */
	private boolean attempt(final Holder<Structure> structure, final ChunkPos chunk, final Climate.Sampler sampler, final List<Found> out) {
		Structure value = structure.value();
		Structure.GenerationContext context = new Structure.GenerationContext(
			this.world.registries, this.world.generator, this.world.biomeSource, sampler, this.world.randomState, this.world.templates,
			this.state.getLevelSeed(), chunk, this.world.height, value.biomes()::contains
		);
		// Monuments check every biome within 29 blocks before anything else; rule out most chunks cheaply first.
		if (value.type() == StructureType.OCEAN_MONUMENT && !context.couldValidBiomeExistOnTopOfChunkCenter()) {
			return false;
		}

		Optional<Structure.GenerationStub> stub = value.findValidGenerationPoint(context);
		if (stub.isEmpty()) {
			return false;
		}

		StructureKind kind = StructureKind.of(structure);
		ResourceKey<Structure> key = structure.unwrapKey().orElse(null);
		if (kind != null && key != null) {
			out.add(new Found(kind, key, stub.get().position()));
		}

		return true;
	}

	private static boolean containsAny(final Set<StructureKind> shown, final Set<StructureKind> kinds) {
		for (StructureKind kind : kinds) {
			if (shown.contains(kind)) {
				return true;
			}
		}

		return false;
	}

	/** The nearest found structure to a block position within {@code radius} blocks, among what was handed out last. */
	static @Nullable Found nearest(final List<Found> candidates, final double x, final double z, final double radius) {
		Found best = null;
		double bestDistance = radius * radius;
		for (Found found : candidates) {
			double dx = found.pos().getX() + 0.5 - x;
			double dz = found.pos().getZ() + 0.5 - z;
			double distance = dx * dx + dz * dz;
			if (distance <= bestDistance) {
				bestDistance = distance;
				best = found;
			}
		}

		return best;
	}
}
