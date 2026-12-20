package dev.yotgun.imtweakin.client.feature.world;

import com.mojang.blaze3d.platform.NativeImage;
import dev.yotgun.imtweakin.ImTweakin;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import java.util.zip.CRC32;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.metadata.MetadataSectionType;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.resources.IoSupplier;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * A resource pack that only exists in memory. Every resource reload builds a new one from the packs the player has
 * selected and slots it in just above the vanilla pack, so the player's own resource packs still win.
 *
 * <p>It holds textures made from the loaded ones: dark GUI textures (Dark Mode), the glowing parts of ores
 * (Glowing Ores) and the border-less tiles that Connected Textures stitches together. The images are only made when
 * the game asks for them, on the reload's worker threads, and nothing is written to disk.
 */
public final class RuntimePack implements PackResources {
	private static final Logger LOGGER = LoggerFactory.getLogger("imtweakin/runtime-pack");
	private static final String ID = "imtweakin_runtime";

	private final PackLocationInfo location = new PackLocationInfo(ID, Component.literal("I'm Tweakin"), PackSource.BUILT_IN, Optional.empty());
	private final Map<Identifier, Supplier<byte @Nullable []>> files = new LinkedHashMap<>();
	private final Map<Identifier, Optional<byte[]>> made = new ConcurrentHashMap<>();
	private final Set<String> namespaces;

	private RuntimePack(final Map<Identifier, Supplier<byte @Nullable []>> files) {
		this.files.putAll(files);
		this.namespaces = Set.copyOf(files.keySet().stream().map(Identifier::getNamespace).toList());
	}

	/**
	 * Called with the packs of a client resource reload, lowest priority first. Returns the same list with the
	 * runtime pack after the vanilla one (or the list as it is when there is nothing to add).
	 */
	public static List<PackResources> install(final List<PackResources> packs) {
		int vanilla = -1;
		for (int i = 0; i < packs.size(); i++) {
			if ("vanilla".equals(packs.get(i).packId())) {
				vanilla = i;
				break;
			}
		}

		try {
			List<PackResources> below = vanilla < 0 ? List.of() : packs.subList(0, vanilla + 1);
			Map<Identifier, Supplier<byte @Nullable []>> files = new LinkedHashMap<>();
			Sources sources = new Sources(packs, below, packs.subList(vanilla + 1, packs.size()));
			DarkMode.addFiles(sources, files);
			GlowingOres.addFiles(sources, files);
			ConnectedTextures.addFiles(sources, files);
			if (files.isEmpty()) {
				return packs;
			}

			List<PackResources> result = new ArrayList<>(packs);
			result.add(vanilla + 1, new RuntimePack(files));
			return result;
		} catch (RuntimeException e) {
			DarkMode.resetApplied();
			LOGGER.error("Could not build the runtime resource pack", e);
			return packs;
		}
	}

	@Override
	public @Nullable IoSupplier<InputStream> getResource(final PackType type, final Identifier id) {
		if (type != PackType.CLIENT_RESOURCES || !this.files.containsKey(id)) {
			return null;
		}

		byte[] bytes = this.bytes(id);
		return bytes == null ? null : () -> new ByteArrayInputStream(bytes);
	}

	private byte @Nullable [] bytes(final Identifier id) {
		return this.made.computeIfAbsent(id, key -> {
			try {
				return Optional.ofNullable(this.files.get(key).get());
			} catch (RuntimeException e) {
				LOGGER.warn("Could not make {}", key, e);
				return Optional.empty();
			}
		}).orElse(null);
	}

	@Override
	public void listResources(final PackType type, final String namespace, final String directory, final ResourceOutput output) {
		if (type != PackType.CLIENT_RESOURCES) {
			return;
		}

		String prefix = directory.endsWith("/") ? directory : directory + "/";
		for (Identifier id : this.files.keySet()) {
			if (id.getNamespace().equals(namespace) && id.getPath().startsWith(prefix)) {
				byte[] bytes = this.bytes(id);
				if (bytes != null) {
					output.accept(id, () -> new ByteArrayInputStream(bytes));
				}
			}
		}
	}

	@Override
	public Set<String> getNamespaces(final PackType type) {
		return type == PackType.CLIENT_RESOURCES ? this.namespaces : Set.of();
	}

	@Override
	public PackLocationInfo location() {
		return this.location;
	}

	@Override
	public @Nullable IoSupplier<InputStream> getRootResource(final String... path) {
		return null;
	}

	@Override
	public <T> @Nullable T getMetadataSection(final MetadataSectionType<T> type) {
		return null;
	}

	@Override
	public void close() {
	}

	/** Where a generated file gets its source images from. */
	public static final class Sources {
		private final List<PackResources> all;
		private final List<PackResources> vanilla;
		private final List<PackResources> above;

		Sources(final List<PackResources> all, final List<PackResources> vanilla, final List<PackResources> above) {
			this.all = all;
			this.vanilla = vanilla;
			this.above = above;
		}

		/** The image the game would load for this id (from the top-most pack that has it), or null. */
		public @Nullable NativeImage top(final Identifier id) {
			return read(this.all, id);
		}

		/** The image from the vanilla pack (and anything below it), ignoring resource packs. */
		public @Nullable NativeImage vanilla(final Identifier id) {
			return read(this.vanilla, id);
		}

		/** The packs above vanilla that have their own copy of this file. */
		public List<PackResources> overriding(final Identifier id) {
			List<PackResources> result = new ArrayList<>();
			for (PackResources pack : this.above) {
				if (pack.getResource(PackType.CLIENT_RESOURCES, id) != null) {
					result.add(pack);
				}
			}

			return result;
		}

		/** Every file under a directory in the vanilla pack. */
		public List<Identifier> listVanilla(final String namespace, final String directory) {
			List<Identifier> ids = new ArrayList<>();
			for (PackResources pack : this.vanilla) {
				pack.listResources(PackType.CLIENT_RESOURCES, namespace, directory, (id, supplier) -> ids.add(id));
			}

			return ids;
		}

		private static @Nullable NativeImage read(final List<PackResources> packs, final Identifier id) {
			for (int i = packs.size() - 1; i >= 0; i--) {
				IoSupplier<InputStream> supplier = packs.get(i).getResource(PackType.CLIENT_RESOURCES, id);
				if (supplier != null) {
					try (InputStream in = supplier.get()) {
						return NativeImage.read(in);
					} catch (IOException | RuntimeException e) {
						LOGGER.warn("Could not read {}", id, e);
						return null;
					}
				}
			}

			return null;
		}
	}

	/** An id in this mod's namespace. */
	public static Identifier id(final String path) {
		return Identifier.fromNamespaceAndPath(ImTweakin.MOD_ID, path);
	}

	/** Encodes ARGB pixels as an RGBA PNG. */
	public static byte[] png(final int[] argb, final int width, final int height) {
		try {
			byte[] raw = new byte[(width * 4 + 1) * height];
			int i = 0;
			for (int y = 0; y < height; y++) {
				raw[i++] = 0;
				for (int x = 0; x < width; x++) {
					int c = argb[y * width + x];
					raw[i++] = (byte) (c >> 16);
					raw[i++] = (byte) (c >> 8);
					raw[i++] = (byte) c;
					raw[i++] = (byte) (c >>> 24);
				}
			}

			ByteArrayOutputStream compressed = new ByteArrayOutputStream();
			try (DeflaterOutputStream deflate = new DeflaterOutputStream(compressed, new Deflater(Deflater.BEST_SPEED))) {
				deflate.write(raw);
			}

			ByteArrayOutputStream out = new ByteArrayOutputStream();
			out.write(new byte[] {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'});
			byte[] header = new byte[13];
			putInt(header, 0, width);
			putInt(header, 4, height);
			header[8] = 8;
			header[9] = 6;
			chunk(out, "IHDR", header);
			chunk(out, "IDAT", compressed.toByteArray());
			chunk(out, "IEND", new byte[0]);
			return out.toByteArray();
		} catch (IOException e) {
			throw new IllegalStateException(e);
		}
	}

	/** Reads every pixel of an image as ARGB, and closes it. */
	public static int[] pixels(final NativeImage image) {
		try (image) {
			int w = image.getWidth();
			int h = image.getHeight();
			int[] result = new int[w * h];
			for (int y = 0; y < h; y++) {
				for (int x = 0; x < w; x++) {
					result[y * w + x] = image.getPixel(x, y);
				}
			}

			return result;
		}
	}

	private static void chunk(final ByteArrayOutputStream out, final String type, final byte[] data) throws IOException {
		byte[] length = new byte[4];
		putInt(length, 0, data.length);
		out.write(length);
		byte[] name = type.getBytes(StandardCharsets.US_ASCII);
		out.write(name);
		out.write(data);
		CRC32 crc = new CRC32();
		crc.update(name);
		crc.update(data);
		byte[] sum = new byte[4];
		putInt(sum, 0, (int) crc.getValue());
		out.write(sum);
	}

	private static void putInt(final byte[] target, final int offset, final int value) {
		target[offset] = (byte) (value >>> 24);
		target[offset + 1] = (byte) (value >>> 16);
		target[offset + 2] = (byte) (value >>> 8);
		target[offset + 3] = (byte) value;
	}
}
