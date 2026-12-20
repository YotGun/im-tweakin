package dev.yotgun.imtweakin.client.feature.cheat;

import dev.yotgun.imtweakin.client.config.Modules;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import dev.yotgun.imtweakin.client.platform.ClientPlatform;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.boat.AbstractChestBoat;
import net.minecraft.world.entity.vehicle.minecart.MinecartChest;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.ChiseledBookShelfBlockEntity;
import net.minecraft.world.level.block.entity.CrafterBlockEntity;
import net.minecraft.world.level.block.entity.DecoratedPotBlockEntity;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.block.entity.EnderChestBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.level.block.entity.vault.VaultBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

/**
 * Block Highlights (Block ESP from Meteor Client): a box around every picked block in the loaded chunks, drawn
 * through walls, optionally with a line from the middle of the screen to each one.
 *
 * <p>Each chunk is scanned once when it loads (sections without any picked block are skipped straight away), then
 * kept up to date as blocks change, so nothing is rescanned every frame. Scanning is spread over ticks with a small
 * time budget, so turning it on or changing the list doesn't freeze the game.
 *
 * <p>Highlight Containers (what used to be the Container Highlight module, #71) boxes every chest, barrel, shulker box,
 * hopper and other container in render distance, plus chest minecarts and chest boats, in its own color. Containers
 * are found from the loaded block entities once a second, and are left out of the block list so they can't be
 * highlighted twice.
 */
public final class BlockHighlights {
	public static final String DEFAULT_BLOCKS = String.join(", ",
		"minecraft:spawner", "minecraft:trial_spawner",
		"minecraft:diamond_ore", "minecraft:deepslate_diamond_ore", "minecraft:ancient_debris"
	);

	/** At most this long is spent scanning chunks per tick. */
	private static final long SCAN_BUDGET_NANOS = 2_000_000L;
	/** Boxes past this many (the farthest chunks' first) aren't drawn, so a common block can't tank the frame rate. */
	private static final int MAX_BOXES = 2048;
	private static final int REORDER_TICKS = 20;
	private static final int CONTAINER_RESCAN_TICKS = 20;

	/** Found positions ({@link BlockPos#asLong}) per scanned chunk ({@link ChunkPos#pack}). */
	private static final Long2ObjectMap<LongSet> FOUND = new Long2ObjectOpenHashMap<>();
	/** Chunks waiting to be scanned, oldest first. */
	private static final LongLinkedOpenHashSet PENDING = new LongLinkedOpenHashSet();
	/** The scanned chunks, nearest first, so the box limit cuts off the far ones. */
	private static final LongList ORDER = new LongArrayList();
	/** Containers in render distance, from the last block entity scan. */
	private static final List<BlockPos> CONTAINERS = new ArrayList<>();
	/** Blocks whose block entity is a container, worked out once for the block picker. */
	private static @Nullable Set<Block> containerBlocks;

	private static Set<Block> picked = Set.of();
	private static @Nullable String parsedFrom;
	private static @Nullable ClientLevel trackedLevel;
	private static boolean tracking;
	private static int ticksUntilReorder;
	private static int ticksUntilContainerScan;
	private static int containerIndex;
	private static int containerScanRadius;
	private static @Nullable ChunkPos origin;
	private static final List<BlockPos> collecting = new ArrayList<>();

	private BlockHighlights() {
	}

	public static void register() {
		ClientPlatform.INSTANCE.onChunkLoad((level, chunk) -> {
			if (tracking && level == trackedLevel) {
				PENDING.add(chunk.getPos().pack());
			}
		});
		ClientPlatform.INSTANCE.onChunkUnload((level, chunk) -> {
			if (tracking && level == trackedLevel) {
				long key = chunk.getPos().pack();
				FOUND.remove(key);
				PENDING.remove(key);
			}
		});
	}

	public static void tick(final Minecraft minecraft) {
		ClientLevel level = minecraft.level;
		if (!Modules.BLOCK_HIGHLIGHTS.enabled() || level == null || minecraft.player == null) {
			if (tracking) {
				clear();
			}

			trackedLevel = null;
			return;
		}

		String list = Modules.BLOCK_HIGHLIGHTS_BLOCKS.get();
		if (!tracking || level != trackedLevel || !list.equals(parsedFrom)) {
			clear();
			parse(list);
			trackedLevel = level;
			tracking = true;
			queueLoaded(minecraft, level);
		}

		long deadline = System.nanoTime() + SCAN_BUDGET_NANOS;
		while (!PENDING.isEmpty()) {
			long key = PENDING.removeFirstLong();
			LevelChunk chunk = level.getChunkSource().getChunk(ChunkPos.getX(key), ChunkPos.getZ(key), false);
			if (chunk != null) {
				FOUND.put(key, scan(level, chunk));
				ticksUntilReorder = 0;
			}

			if (System.nanoTime() >= deadline) {
				break;
			}
		}

		if (--ticksUntilReorder <= 0) {
			ticksUntilReorder = REORDER_TICKS;
			reorder(minecraft.player.chunkPosition());
		}

		if (!Modules.BLOCK_HIGHLIGHTS_CONTAINERS.get()) {
			CONTAINERS.clear();
			collecting.clear();
			containerIndex = 0;
			origin = null;
			ticksUntilContainerScan = 0;
		} else if (--ticksUntilContainerScan <= 0) {
			if (System.nanoTime() < deadline && scanContainers(level, minecraft.player.blockPosition(), minecraft.options.getEffectiveRenderDistance(), deadline)) {
				ticksUntilContainerScan = CONTAINER_RESCAN_TICKS;
			}
		}
	}

	/** A block in a client chunk changed. */
	public static void blockChanged(final ClientLevel level, final BlockPos pos, final BlockState before, final BlockState after) {
		if (!tracking || level != trackedLevel || before.getBlock() == after.getBlock()) {
			return;
		}

		// A chunk that isn't scanned yet will see the new block when it is.
		LongSet found = FOUND.get(ChunkPos.pack(pos.getX() >> 4, pos.getZ() >> 4));
		if (found != null) {
			if (picked.contains(after.getBlock())) {
				found.add(pos.asLong());
			} else {
				found.remove(pos.asLong());
			}
		}
	}

	/** Called while the level is extracted for rendering, with the other world overlays. */
	public static void emit(final Minecraft minecraft) {
		ClientLevel level = minecraft.level;
		if (!tracking || level == null || level != trackedLevel || !Modules.BLOCK_HIGHLIGHTS.enabled()) {
			return;
		}

		int color = Modules.BLOCK_HIGHLIGHTS_COLOR.get();
		int stroke = ARGB.opaque(color);
		GizmoStyle style = Modules.BLOCK_HIGHLIGHTS_FILL.get() ? GizmoStyle.strokeAndFill(stroke, 2.0F, color) : GizmoStyle.stroke(stroke, 2.0F);
		boolean tracers = Modules.BLOCK_HIGHLIGHTS_TRACERS.get();
		Vec3 tracerStart = null;
		if (tracers) {
			// Just in front of the camera, so the lines come out of the middle of the screen.
			Camera camera = minecraft.gameRenderer.mainCamera();
			Vector3fc forward = camera.forwardVector();
			tracerStart = camera.position().add(forward.x(), forward.y(), forward.z());
		}

		int drawn = Modules.BLOCK_HIGHLIGHTS_CONTAINERS.get() ? emitContainers(level, tracerStart) : 0;

		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int i = 0; i < ORDER.size() && drawn < MAX_BOXES; i++) {
			LongSet found = FOUND.get(ORDER.getLong(i));
			if (found == null) {
				continue;
			}

			for (LongIterator it = found.iterator(); it.hasNext() && drawn < MAX_BOXES; ) {
				pos.set(it.nextLong());
				BlockState state = level.getBlockState(pos);
				VoxelShape shape = state.getShape(level, pos);
				box(shape.isEmpty() ? new AABB(pos) : shape.bounds().move(pos), style, stroke, tracerStart);
				drawn++;
			}
		}
	}

	private static int emitContainers(final ClientLevel level, final @Nullable Vec3 tracerStart) {
		int color = Modules.BLOCK_HIGHLIGHTS_CONTAINER_COLOR.get();
		int stroke = ARGB.opaque(color);
		GizmoStyle style = Modules.BLOCK_HIGHLIGHTS_FILL.get() ? GizmoStyle.strokeAndFill(stroke, 2.0F, color) : GizmoStyle.stroke(stroke, 2.0F);
		int drawn = 0;
		for (BlockPos pos : CONTAINERS) {
			if (drawn >= MAX_BOXES) {
				return drawn;
			}
			// From the last scan, so skip anything broken since.
			BlockState state = level.getBlockState(pos);
			if (!state.hasBlockEntity()) {
				continue;
			}

			VoxelShape shape = state.getShape(level, pos);
			drawn++;
			box(shape.isEmpty() ? new AABB(pos) : shape.bounds().move(pos), style, stroke, tracerStart);
		}

		for (Entity entity : level.entitiesForRendering()) {
			if (drawn >= MAX_BOXES) {
				break;
			}
			if (entity instanceof MinecartChest || entity instanceof AbstractChestBoat) {
				box(entity.getBoundingBox(), style, stroke, tracerStart);
				drawn++;
			}
		}
		return drawn;
	}

	private static void box(final AABB box, final GizmoStyle style, final int stroke, final @Nullable Vec3 tracerStart) {
		Gizmos.cuboid(box, style).setAlwaysOnTop();
		if (tracerStart != null) {
			Gizmos.line(tracerStart, box.getCenter(), stroke, 1.5F).setAlwaysOnTop();
		}
	}

	/** Containers are found in every loaded chunk within render distance. */
	private static boolean scanContainers(ClientLevel level, BlockPos center, int radius, long deadline) {
		if (containerIndex == 0 || origin == null || containerScanRadius != radius) {
			containerIndex = 0;
			containerScanRadius = radius;
			origin = new ChunkPos(center.getX() >> 4, center.getZ() >> 4);
			collecting.clear();
		}
		int width = 2 * radius + 1;
		while (containerIndex < width * width) {
			int i = containerIndex++;
			LevelChunk chunk = level.getChunkSource().getChunkNow(origin.x() - radius + i % width, origin.z() - radius + i / width);
			if (chunk != null) {
				for (BlockEntity entity : chunk.getBlockEntities().values()) {
					if (isContainer(entity)) {
						collecting.add(entity.getBlockPos());
					}
				}
			}
			if (System.nanoTime() >= deadline) {
				return false;
			}
		}
		collecting.sort(java.util.Comparator.comparingDouble(pos -> pos.distSqr(center)));
		CONTAINERS.clear();
		CONTAINERS.addAll(collecting.subList(0, Math.min(MAX_BOXES, collecting.size())));
		containerIndex = 0;
		return true;
	}

	private static boolean isContainer(final BlockEntity blockEntity) {
		return blockEntity instanceof ChestBlockEntity // also trapped and copper chests
			|| blockEntity instanceof BarrelBlockEntity
			|| blockEntity instanceof ShulkerBoxBlockEntity
			|| blockEntity instanceof EnderChestBlockEntity
			|| blockEntity instanceof HopperBlockEntity
			|| blockEntity instanceof DispenserBlockEntity // also droppers
			|| blockEntity instanceof AbstractFurnaceBlockEntity // furnace, smoker, blast furnace
			|| blockEntity instanceof CrafterBlockEntity
			|| blockEntity instanceof BrewingStandBlockEntity
			|| blockEntity instanceof ChiseledBookShelfBlockEntity
			|| blockEntity instanceof DecoratedPotBlockEntity
			|| blockEntity instanceof VaultBlockEntity;
	}

	/** Whether a block is a container, so Highlight Containers covers it instead of the block list. */
	private static boolean isContainer(final Block block) {
		Set<Block> containers = containerBlocks;
		if (containers == null) {
			containers = new HashSet<>();
			for (Block candidate : BuiltInRegistries.BLOCK) {
				if (candidate instanceof EntityBlock entityBlock) {
					try {
						BlockEntity blockEntity = entityBlock.newBlockEntity(BlockPos.ZERO, candidate.defaultBlockState());
						if (blockEntity != null && isContainer(blockEntity)) {
							containers.add(candidate);
						}
					} catch (RuntimeException ignored) {
						// A modded block entity that needs a level to be made can't be a vanilla container.
					}
				}
			}

			containerBlocks = containers = Set.copyOf(containers);
		}

		return containers.contains(block);
	}

	/** Every block except containers, for the block picker. */
	public static List<String> blockChoices() {
		List<String> ids = new ArrayList<>();
		for (String id : Xray.blockChoices()) {
			Identifier parsed = Identifier.tryParse(id);
			Block block = parsed == null ? null : BuiltInRegistries.BLOCK.getOptional(parsed).orElse(null);
			if (block == null || !isContainer(block)) {
				ids.add(id);
			}
		}

		return ids;
	}

	public static void reset() {
		clear();
		trackedLevel = null;
	}

	private static void clear() {
		containerIndex = 0;
		containerScanRadius = 0;
		origin = null;
		collecting.clear();
		FOUND.clear();
		PENDING.clear();
		ORDER.clear();
		CONTAINERS.clear();
		ticksUntilContainerScan = 0;
		tracking = false;
		parsedFrom = null;
	}

	private static void parse(final String list) {
		parsedFrom = list;
		Set<Block> blocks = new HashSet<>();
		for (String entry : Modules.BLOCK_HIGHLIGHTS_BLOCKS.picked()) {
			Identifier id = Identifier.tryParse(entry);
			if (id != null) {
				// Containers picked before they had their own setting are left to Highlight Containers.
				BuiltInRegistries.BLOCK.getOptional(id).filter(block -> block != Blocks.AIR && !isContainer(block)).ifPresent(blocks::add);
			}
		}

		picked = Set.copyOf(blocks);
	}

	/** Queues every loaded chunk, nearest first. */
	private static void queueLoaded(final Minecraft minecraft, final ClientLevel level) {
		if (picked.isEmpty()) {
			return;
		}

		int radius = minecraft.options.getEffectiveRenderDistance() + 2;
		ChunkPos centre = minecraft.player == null ? ChunkPos.ZERO : minecraft.player.chunkPosition();
		for (int ring = 0; ring <= radius; ring++) {
			for (int x = centre.x() - ring; x <= centre.x() + ring; x++) {
				for (int z = centre.z() - ring; z <= centre.z() + ring; z++) {
					if (Math.max(Math.abs(x - centre.x()), Math.abs(z - centre.z())) == ring
						&& level.getChunkSource().getChunk(x, z, false) != null) {
						PENDING.add(ChunkPos.pack(x, z));
					}
				}
			}
		}
	}

	private static void reorder(final ChunkPos centre) {
		ORDER.clear();
		for (Long2ObjectMap.Entry<LongSet> entry : FOUND.long2ObjectEntrySet()) {
			if (!entry.getValue().isEmpty()) {
				ORDER.add(entry.getLongKey());
			}
		}

		ORDER.sort((a, b) -> Long.compare(distanceSqr(a, centre), distanceSqr(b, centre)));
	}

	private static long distanceSqr(final long key, final ChunkPos centre) {
		long dx = ChunkPos.getX(key) - centre.x();
		long dz = ChunkPos.getZ(key) - centre.z();
		return dx * dx + dz * dz;
	}

	private static LongSet scan(final ClientLevel level, final LevelChunk chunk) {
		LongSet found = new LongOpenHashSet();
		Set<Block> blocks = picked;
		if (blocks.isEmpty()) {
			return found;
		}

		LevelChunkSection[] sections = chunk.getSections();
		int baseX = chunk.getPos().getMinBlockX();
		int baseZ = chunk.getPos().getMinBlockZ();
		for (int i = 0; i < sections.length; i++) {
			LevelChunkSection section = sections[i];
			if (section.hasOnlyAir() || !section.maybeHas(state -> blocks.contains(state.getBlock()))) {
				continue;
			}

			int baseY = level.getSectionYFromSectionIndex(i) << 4;
			for (int y = 0; y < 16; y++) {
				for (int z = 0; z < 16; z++) {
					for (int x = 0; x < 16; x++) {
						if (blocks.contains(section.getBlockState(x, y, z).getBlock())) {
							found.add(BlockPos.asLong(baseX + x, baseY + y, baseZ + z));
						}
					}
				}
			}
		}

		return found;
	}
}
