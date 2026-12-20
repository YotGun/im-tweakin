package dev.yotgun.imtweakin.client.feature.world;

import com.google.common.base.Suppliers;
import com.mojang.blaze3d.platform.NativeImage;
import dev.yotgun.imtweakin.client.config.Modules;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import org.jspecify.annotations.Nullable;

/**
 * Glowing Ores: the ore spots of every ore block are drawn a second time on top, at full brightness, so they stay
 * visible in the dark. The spots are found by comparing each ore texture with the stone it is drawn on (so
 * resource-pack ores work too) and saved as their own texture in the {@link RuntimePack}.
 *
 * <p>With Connected Textures on, each vein also gets a glowing outline: a one-pixel border in the ore's colour that
 * only runs along the outside of the vein, not between two blocks of the same ore.
 */
public final class GlowingOres {
	/** One ore block: its texture, the stone texture it is drawn on, and which vein it belongs to. */
	public record Ore(Identifier texture, Identifier base, String group, Kind kind) {
		public Identifier glow() {
			return RuntimePack.id("block/imtweakin_glow/" + this.texture.getPath().substring("block/".length()));
		}

		/** The glow with a shine that sweeps across it every few seconds (an animated texture). */
		public Identifier sheen() {
			return RuntimePack.id("block/imtweakin_glow/" + this.texture.getPath().substring("block/".length()) + "_sheen");
		}

		public Identifier edge() {
			return RuntimePack.id("block/imtweakin_glow/" + this.texture.getPath().substring("block/".length()) + "_edge");
		}
	}

	enum Kind { STONE, DEEPSLATE, NETHER }

	private static final Map<Block, Ore> ORES = new LinkedHashMap<>();

	static {
		ore(Blocks.COAL_ORE, Blocks.DEEPSLATE_COAL_ORE, "coal");
		ore(Blocks.IRON_ORE, Blocks.DEEPSLATE_IRON_ORE, "iron");
		ore(Blocks.COPPER_ORE, Blocks.DEEPSLATE_COPPER_ORE, "copper");
		ore(Blocks.GOLD_ORE, Blocks.DEEPSLATE_GOLD_ORE, "gold");
		ore(Blocks.REDSTONE_ORE, Blocks.DEEPSLATE_REDSTONE_ORE, "redstone");
		ore(Blocks.EMERALD_ORE, Blocks.DEEPSLATE_EMERALD_ORE, "emerald");
		ore(Blocks.LAPIS_ORE, Blocks.DEEPSLATE_LAPIS_ORE, "lapis");
		ore(Blocks.DIAMOND_ORE, Blocks.DEEPSLATE_DIAMOND_ORE, "diamond");
		ORES.put(Blocks.NETHER_GOLD_ORE, new Ore(block("nether_gold_ore"), block("netherrack"), "nether_gold", Kind.NETHER));
		ORES.put(Blocks.NETHER_QUARTZ_ORE, new Ore(block("nether_quartz_ore"), block("netherrack"), "quartz", Kind.NETHER));
	}

	private GlowingOres() {
	}

	private static void ore(final Block stone, final Block deepslate, final String name) {
		ORES.put(stone, new Ore(block(name + "_ore"), block("stone"), name, Kind.STONE));
		ORES.put(deepslate, new Ore(block("deepslate_" + name + "_ore"), block("deepslate"), name, Kind.DEEPSLATE));
	}

	private static Identifier block(final String name) {
		return Identifier.withDefaultNamespace("block/" + name);
	}

	public static @Nullable Ore ore(final Block block) {
		return ORES.get(block);
	}

	/** Whether this ore should glow right now (checked while chunks are built). */
	static boolean glows(final Ore ore) {
		if (!Modules.GLOWING_ORES.enabled()) {
			return false;
		}

		return switch (ore.kind()) {
			case DEEPSLATE -> Modules.GLOWING_ORES_DEEPSLATE.get();
			case NETHER -> Modules.GLOWING_ORES_NETHER.get();
			case STONE -> true;
		} && (!"coal".equals(ore.group()) || Modules.GLOWING_ORES_COAL.get());
	}

	static boolean sheen() {
		return Modules.GLOWING_ORES_SHEEN.get();
	}

	/** Ticks from one sheen to the next, from the Sheen Frequency setting. */
	private static int sheenTicks() {
		return Math.max(SHEEN_FRAMES + 1, (int) Math.round(Modules.GLOWING_ORES_SHEEN_FREQUENCY.get() * 20.0));
	}

	/** The sheen period the loaded textures were made with; changing it needs a resource reload. */
	private static volatile int appliedSheenTicks = -1;

	/**
	 * Whether the sheen textures are out of date with the Sheen Frequency setting. Only matters while the sheen
	 * shows, so changing it with the module off doesn't reload anything.
	 */
	static boolean sheenNeedsReload() {
		return Modules.GLOWING_ORES.enabled() && sheen() && appliedSheenTicks != -1 && sheenTicks() != appliedSheenTicks;
	}

	static boolean outlines() {
		return Modules.GLOWING_ORES_OUTLINE.get() && Modules.CONNECTED_TEXTURES.enabled();
	}

	/** What the chunk geometry depends on; a change means chunks must be rebuilt. */
	static String key() {
		if (!Modules.GLOWING_ORES.enabled()) {
			return "";
		}
		return Modules.GLOWING_ORES.enabled() + ":" + Modules.GLOWING_ORES_DEEPSLATE.get() + Modules.GLOWING_ORES_NETHER.get()
			+ Modules.GLOWING_ORES_COAL.get() + outlines() + sheen();
	}

	/** The glow and edge textures are always made, so toggling the module only has to rebuild chunks. */
	static void addFiles(final RuntimePack.Sources sources, final Map<Identifier, Supplier<byte @Nullable []>> files) {
		int period = sheenTicks();
		appliedSheenTicks = period;
		for (Ore ore : ORES.values()) {
			Supplier<@Nullable Spots> spots = Suppliers.memoize(() -> spots(sources, ore));
			files.put(texture(ore.glow()), () -> {
				Spots s = spots.get();
				return s == null ? null : RuntimePack.png(s.pixels, s.width, s.height);
			});
			files.put(texture(ore.sheen()), () -> {
				Spots s = spots.get();
				return s == null ? null : sheenFrames(s);
			});
			files.put(texture(ore.sheen()).withSuffix(".mcmeta"), () -> sheenAnimation(ore, period));
			ConnectedTextures.addTiles(files, ore.edge(), () -> {
				Spots s = spots.get();
				return s == null ? null : ring(s);
			});
		}
	}

	static Identifier texture(final Identifier sprite) {
		return sprite.withPath(path -> "textures/" + path + ".png");
	}

	/** The pixels of an image, with its size. */
	record Spots(int[] pixels, int width, int height, int color) {
	}

	/** Animation frames after the resting one; the shine takes this many ticks to cross the block. */
	private static final int SHEEN_FRAMES = 14;

	/**
	 * The glow, then {@link #SHEEN_FRAMES} copies with a bright diagonal band moving from the top left corner to the
	 * bottom right one. Only the ore's spots are in the image, so only they shine.
	 */
	private static byte[] sheenFrames(final Spots spots) {
		int w = spots.width;
		int h = spots.height;
		int[] pixels = new int[w * h * (SHEEN_FRAMES + 1)];
		System.arraycopy(spots.pixels, 0, pixels, 0, w * h);
		float half = 2.5F * w / 16.0F;
		for (int frame = 1; frame <= SHEEN_FRAMES; frame++) {
			float centre = -half + (w + h - 2 + 2.0F * half) * (frame - 1) / (SHEEN_FRAMES - 1);
			for (int y = 0; y < h; y++) {
				for (int x = 0; x < w; x++) {
					int c = spots.pixels[y * w + x];
					if (c >>> 24 != 0) {
						float strength = 0.7F * Math.max(0.0F, 1.0F - Math.abs(x + y - centre) / half);
						c = towardsWhite(c, strength);
					}

					pixels[(frame * h + y) * w + x] = c;
				}
			}
		}

		return RuntimePack.png(pixels, w, h * (SHEEN_FRAMES + 1));
	}

	/**
	 * Rests on the plain glow, then plays the sweep one frame per tick, so a sheen starts every {@code period} ticks
	 * on average. The rest is a little different for each kind of ore (up to 10% either way), so they don't all
	 * flash at the same moment.
	 */
	private static byte[] sheenAnimation(final Ore ore, final int period) {
		int spread = period / 10;
		int stagger = spread == 0 ? 0 : Math.floorMod(ore.group().hashCode(), 2 * spread + 1) - spread;
		int rest = Math.max(1, period - SHEEN_FRAMES + stagger);
		StringBuilder frames = new StringBuilder("{\"index\":0,\"time\":" + rest + "}");
		for (int i = 1; i <= SHEEN_FRAMES; i++) {
			frames.append(',').append(i);
		}

		String json = "{\"animation\":{\"frametime\":1,\"frames\":[" + frames + "]}}";
		return json.getBytes(java.nio.charset.StandardCharsets.UTF_8);
	}

	private static int towardsWhite(final int c, final float amount) {
		int r = c >> 16 & 0xFF;
		int g = c >> 8 & 0xFF;
		int b = c & 0xFF;
		r += Math.round((255 - r) * amount);
		g += Math.round((255 - g) * amount);
		b += Math.round((255 - b) * amount);
		return c & 0xFF000000 | r << 16 | g << 8 | b;
	}

	/** The ore's pixels that differ from the stone it is drawn on; everything else is see-through. */
	private static @Nullable Spots spots(final RuntimePack.Sources sources, final Ore ore) {
		NativeImage oreImage = sources.top(texture(ore.texture()));
		if (oreImage == null) {
			return null;
		}

		int w = oreImage.getWidth();
		int h = Math.min(oreImage.getHeight(), w);
		int[] orePixels = RuntimePack.pixels(oreImage);
		NativeImage baseImage = sources.top(texture(ore.base()));
		int bw = baseImage == null ? 0 : baseImage.getWidth();
		int bh = baseImage == null ? 0 : Math.min(baseImage.getHeight(), bw);
		int[] basePixels = baseImage == null ? null : RuntimePack.pixels(baseImage);
		if (basePixels != null && basePixels.length > bw * bh) {
			basePixels = java.util.Arrays.copyOf(basePixels, bw * bh);
		}

		// Ore textures shuffle their stone pixels around, so a pixel is stone if it is close to any colour of the stone
		// texture, not only to the stone pixel at the same spot.
		int[] palette = basePixels == null ? new int[0] : java.util.Arrays.stream(basePixels)
			.filter(c -> c >>> 24 > 0).map(c -> c & 0xFFFFFF).distinct().limit(256).toArray();
		boolean[] spots = new boolean[w * h];
		boolean colourful = false;
		int maxSaturation = 0;
		for (int y = 0; y < h; y++) {
			for (int x = 0; x < w; x++) {
				int c = orePixels[y * w + x];
				boolean spot;
				if (basePixels == null) {
					spot = saturation(c) > 40;
				} else {
					int base = basePixels[(y * bh / h) * bw + x * bw / w];
					spot = distance(c, base) > 28 && nearest(c, palette) > 20;
				}

				spots[y * w + x] = spot && c >>> 24 > 0;
				colourful |= spots[y * w + x] && saturation(c) > 30;
				if (spots[y * w + x]) {
					maxSaturation = Math.max(maxSaturation, saturation(c));
				}
			}
		}

		int[] result = new int[w * h];
		long r = 0;
		long g = 0;
		long b = 0;
		long weight = 0;
		for (int y = 0; y < h; y++) {
			for (int x = 0; x < w; x++) {
				int c = orePixels[y * w + x];
				// Dull pixels around coloured spots are the ore's shading rim (the grey-teal around diamonds, the dark
				// green around emeralds); at full brightness they stand out more than the gem itself. Only the clearly
				// coloured pixels and the bright highlights glow. Ores whose spots are grey themselves (coal) keep them.
				boolean dull = colourful && saturation(c) * 100 < maxSaturation * 35 && luminance(c) < 200;
				if (spots[y * w + x] && !dull) {
					result[y * w + x] = c | 0xFF000000;
					int lum = luminance(c);
					r += (long) (c >> 16 & 0xFF) * lum;
					g += (long) (c >> 8 & 0xFF) * lum;
					b += (long) (c & 0xFF) * lum;
					weight += lum;
				}
			}
		}

		int color = weight == 0 ? 0xFFFFFFFF : 0xFF000000 | (int) (r / weight) << 16 | (int) (g / weight) << 8 | (int) (b / weight);
		if (luminance(color) < 70) {
			color = 0xFF6A6A6A;
		}

		return new Spots(result, w, h, color);
	}

	/** A border, one texture pixel thick, in the ore's colour. */
	private static ConnectedTextures.Image ring(final Spots spots) {
		int w = spots.width;
		int h = spots.height;
		int border = Math.max(1, w / 16);
		int[] pixels = new int[w * h];
		for (int y = 0; y < h; y++) {
			for (int x = 0; x < w; x++) {
				if (x < border || y < border || x >= w - border || y >= h - border) {
					pixels[y * w + x] = spots.color;
				}
			}
		}

		return new ConnectedTextures.Image(pixels, w, h);
	}

	private static int distance(final int a, final int b) {
		return Math.abs((a >> 16 & 0xFF) - (b >> 16 & 0xFF)) + Math.abs((a >> 8 & 0xFF) - (b >> 8 & 0xFF)) + Math.abs((a & 0xFF) - (b & 0xFF));
	}

	/** The distance from {@code c} to the closest colour of {@code palette}. */
	private static int nearest(final int c, final int[] palette) {
		int best = Integer.MAX_VALUE;
		for (int p : palette) {
			best = Math.min(best, distance(c, p));
		}

		return best;
	}

	private static int saturation(final int c) {
		int r = c >> 16 & 0xFF;
		int g = c >> 8 & 0xFF;
		int b = c & 0xFF;
		return Math.max(r, Math.max(g, b)) - Math.min(r, Math.min(g, b));
	}

	private static int luminance(final int c) {
		return ((c >> 16 & 0xFF) * 3 + (c >> 8 & 0xFF) * 6 + (c & 0xFF)) / 10;
	}
}
