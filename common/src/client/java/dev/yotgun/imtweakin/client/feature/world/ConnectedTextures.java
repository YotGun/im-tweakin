package dev.yotgun.imtweakin.client.feature.world;

import com.mojang.blaze3d.platform.NativeImage;
import dev.yotgun.imtweakin.client.config.Modules;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StainedGlassBlock;
import net.minecraft.world.level.block.StainedGlassPaneBlock;
import org.jspecify.annotations.Nullable;

/**
 * Connected Textures: glass blocks (and glass panes) next to each other lose the border between them, so a wall of
 * glass reads as one sheet. Each face is drawn as four quarters, and each quarter picks one of five tiles depending on its two
 * neighbours along the face and the one diagonal to it: full border, no side border, no top/bottom border, no
 * border, or no border except the corner.
 *
 * <p>The four extra tiles are made from the block's own texture (top-most resource pack first) with the
 * same rules Continuity's default glass tiles follow, so they fit whatever glass texture is loaded. They live in the
 * {@link RuntimePack}; the drawing happens in {@link TweakedBlockModel}.
 *
 * <p>With Continuity installed all of this steps aside and the module switches Continuity instead (see
 * {@link Continuity}).
 */
public final class ConnectedTextures {
	/** The tiles besides the original texture. */
	enum Tile {
		/** The left and right borders are gone (connected sideways). */
		NO_U("_ctm_u"),
		/** The top and bottom borders are gone (connected up/down). */
		NO_V("_ctm_v"),
		NONE("_ctm_none"),
		/** No border, but the corner pixels are kept (connected on both sides, not diagonally). */
		CORNER("_ctm_corner");

		final String suffix;

		Tile(final String suffix) {
			this.suffix = suffix;
		}
	}

	enum Group { GLASS, STAINED, TINTED }

	/**
	 * A block that connects, and the texture whose border is removed. Panes use their glass's texture and tiles, and
	 * only connect on their sides (like Continuity's {@code faces=sides}).
	 */
	record Connected(Identifier texture, Group group, boolean pane) {
		Identifier tiles() {
			return RuntimePack.id("block/imtweakin_ctm/" + this.texture.getPath().substring("block/".length()));
		}
	}

	/** Pixels of an image, with its size. */
	record Image(int[] pixels, int width, int height) {
	}

	private static final Map<Block, Connected> BLOCKS = new LinkedHashMap<>();

	static {
		BLOCKS.put(Blocks.GLASS, new Connected(Identifier.withDefaultNamespace("block/glass"), Group.GLASS, false));
		BLOCKS.put(Blocks.GLASS_PANE, new Connected(Identifier.withDefaultNamespace("block/glass"), Group.GLASS, true));
		BLOCKS.put(Blocks.TINTED_GLASS, new Connected(Identifier.withDefaultNamespace("block/tinted_glass"), Group.TINTED, false));
		for (Block block : BuiltInRegistries.BLOCK) {
			Identifier key = BuiltInRegistries.BLOCK.getKey(block);
			if (!key.getNamespace().equals(Identifier.DEFAULT_NAMESPACE)) {
				continue;
			}

			if (block instanceof StainedGlassBlock) {
				BLOCKS.put(block, new Connected(key.withPrefix("block/"), Group.STAINED, false));
			} else if (block instanceof StainedGlassPaneBlock && key.getPath().endsWith("_pane")) {
				String glass = key.getPath().substring(0, key.getPath().length() - "_pane".length());
				BLOCKS.put(block, new Connected(key.withPath("block/" + glass), Group.STAINED, true));
			}
		}
	}

	private ConnectedTextures() {
	}

	static @Nullable Connected connected(final Block block) {
		return BLOCKS.get(block);
	}

	/** Whether this block connects right now (checked while chunks are built). */
	static boolean connects(final Connected connected) {
		if (!Modules.CONNECTED_TEXTURES.enabled() || Continuity.loaded()) {
			return false;
		}

		return switch (connected.group()) {
			case GLASS -> Modules.CONNECTED_TEXTURES_GLASS.get();
			case STAINED -> Modules.CONNECTED_TEXTURES_STAINED.get();
			case TINTED -> Modules.CONNECTED_TEXTURES_TINTED.get();
		} && (!connected.pane() || Modules.CONNECTED_TEXTURES_PANES.get());
	}

	/** What the chunk geometry depends on; a change means chunks must be rebuilt. */
	static String key() {
		if (!Modules.CONNECTED_TEXTURES.enabled()) {
			return "";
		}
		if (Continuity.loaded()) {
			// Continuity draws the glass, and the bridge rebuilds chunks when its switch changes.
			return "continuity";
		}

		return Modules.CONNECTED_TEXTURES.enabled() + ":" + Modules.CONNECTED_TEXTURES_GLASS.get() + Modules.CONNECTED_TEXTURES_STAINED.get()
			+ Modules.CONNECTED_TEXTURES_TINTED.get() + Modules.CONNECTED_TEXTURES_PANES.get();
	}

	/** The tiles are always made, so toggling the module only has to rebuild chunks. */
	static void addFiles(final RuntimePack.Sources sources, final Map<Identifier, Supplier<byte @Nullable []>> files) {
		if (Continuity.loaded()) {
			return;
		}

		Set<Identifier> done = new HashSet<>();
		for (Connected connected : BLOCKS.values()) {
			if (!done.add(connected.texture())) {
				continue; // a pane shares its glass's tiles
			}

			Identifier texture = GlowingOres.texture(connected.texture());
			addTiles(files, connected.tiles(), false, () -> {
				NativeImage image = sources.top(texture);
				return image == null ? null : new Image(RuntimePack.pixels(image), image.getWidth(), image.getHeight());
			});
		}
	}

	/** Adds the image itself (as {@code sprite}) and its four tiles (as {@code sprite + suffix}). */
	static void addTiles(final Map<Identifier, Supplier<byte @Nullable []>> files, final Identifier sprite, final Supplier<@Nullable Image> source) {
		addTiles(files, sprite, true, source);
	}

	private static void addTiles(final Map<Identifier, Supplier<byte @Nullable []>> files, final Identifier sprite, final boolean withBase,
		final Supplier<@Nullable Image> source) {
		Supplier<@Nullable Image> image = com.google.common.base.Suppliers.memoize(() -> firstFrame(source.get()));
		if (withBase) {
			files.put(GlowingOres.texture(sprite), () -> {
				Image base = image.get();
				return base == null ? null : RuntimePack.png(base.pixels, base.width, base.height);
			});
		}

		for (Tile tile : Tile.values()) {
			files.put(GlowingOres.texture(sprite.withSuffix(tile.suffix)), () -> {
				Image base = image.get();
				return base == null ? null : RuntimePack.png(variant(base, tile), base.width, base.height);
			});
		}
	}

	/** Animated textures are a strip of frames; the tiles only use the first one. */
	private static @Nullable Image firstFrame(final @Nullable Image image) {
		if (image == null || image.height <= image.width) {
			return image;
		}

		int[] frame = new int[image.width * image.width];
		System.arraycopy(image.pixels, 0, frame, 0, frame.length);
		return new Image(frame, image.width, image.width);
	}

	/**
	 * Removes the border on the tile's connected sides, the same way Continuity's default glass tiles do: a removed
	 * top or bottom border becomes the glass's fill colour (its most common inner pixel); a removed side border takes
	 * the pixel just inside it only where that continues a streak of the pattern, and the fill colour elsewhere; and
	 * a corner keeps whichever neighbouring border is still there (or turns to fill when nothing is).
	 */
	static int[] variant(final Image image, final Tile tile) {
		int w = image.width;
		int h = image.height;
		int[] src = image.pixels;
		int[] out = src.clone();
		int b = Math.max(1, Math.min(w, h) / 16);
		if (w <= 2 * b || h <= 2 * b) {
			return out;
		}
		int fill = fill(image, b);
		boolean sides = tile != Tile.NO_V;
		boolean rows = tile != Tile.NO_U;
		for (int y = 0; y < h; y++) {
			boolean rowEdge = y < b || y >= h - b;
			int inY = y < b ? y + b : y >= h - b ? y - b : y;
			for (int x = 0; x < w; x++) {
				boolean colEdge = x < b || x >= w - b;
				int inX = x < b ? x + b : x >= w - b ? x - b : x;
				int i = y * w + x;
				if (rowEdge && colEdge) {
					if (tile == Tile.NONE) {
						out[i] = fill;
					} else if (tile == Tile.NO_U) {
						out[i] = clear(src[y * w + inX]);
					} else if (tile == Tile.NO_V) {
						out[i] = clear(src[inY * w + x]);
					}
				} else if (colEdge && sides) {
					// The pattern's streaks run "/", so the pixel that continues one sits a row up on the left edge and
					// a row down on the right edge.
					int here = clear(src[i - x + inX]);
					int prevY = Math.clamp(x < b ? y - 1 : y + 1, b, h - b - 1);
					int prev = clear(src[prevY * w + inX]);
					out[i] = here == prev ? here : fill;
				} else if (rowEdge && rows) {
					out[i] = fill;
				}
			}
		}

		return out;
	}

	/** The most common pixel inside the border, counting every see-through pixel as the same one. */
	private static int fill(final Image image, final int b) {
		Map<Integer, Integer> counts = new java.util.HashMap<>();
		int best = 0;
		int bestCount = 0;
		for (int y = b; y < image.height - b; y++) {
			for (int x = b; x < image.width - b; x++) {
				int c = clear(image.pixels[y * image.width + x]);
				int n = counts.merge(c, 1, Integer::sum);
				if (n > bestCount) {
					best = c;
					bestCount = n;
				}
			}
		}

		return best;
	}

	private static int clear(final int c) {
		return c >>> 24 == 0 ? 0 : c;
	}
}
