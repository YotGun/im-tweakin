package dev.yotgun.imtweakin.client.feature.survival;

import com.mojang.blaze3d.platform.NativeImage;
import dev.yotgun.imtweakin.ImTweakin;
import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.gui.ScreenshotManagerScreen;
import dev.yotgun.imtweakin.client.gui.ui.TweakinToast;
import java.awt.GraphicsEnvironment;
import java.awt.Image;
import java.awt.Toolkit;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.Transferable;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Stream;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/**
 * Screenshot Manager backend: discovers screenshots in {@code screenshots/}, handles atomic saves,
 * performs asynchronous cross-platform OS clipboard image copying (including Windows headless fallback),
 * and reacts to newly taken F2 screenshots.
 */
public final class ScreenshotManager {
	private static final ExecutorService IO = Executors.newSingleThreadExecutor(r -> {
		Thread t = new Thread(r, "imtweakin-screenshot-io");
		t.setDaemon(true);
		return t;
	});

	private static volatile @Nullable Path lastSaved;

	private ScreenshotManager() {
	}

	public static Path directory(final Minecraft minecraft) {
		return minecraft.gameDirectory.toPath().resolve("screenshots");
	}

	public static @Nullable Path lastSaved() {
		return lastSaved;
	}

	public static void open(final Minecraft minecraft, final @Nullable Screen parent, final @Nullable Path initialFile) {
		minecraft.gui.setScreen(new ScreenshotManagerScreen(parent, initialFile != null ? initialFile : lastSaved));
	}

	/** Called from {@code ScreenshotMixin} after vanilla finishes writing a screenshot to disk. */
	public static void onSaved(final File file) {
		if (file == null || !file.isFile()) {
			return;
		}
		Path path = file.toPath();
		lastSaved = path;
		// Screenshots is always on, like Seed Map; each automatic action has its own setting.

		boolean copy = Modules.SCREENSHOT_COPY_CLIPBOARD.get();
		boolean toast = Modules.SCREENSHOT_SHOW_TOAST.get();
		boolean openEditor = Modules.SCREENSHOT_OPEN_EDITOR.get();

		if (copy) {
			copyFileToClipboard(path, ok -> {
				if (toast) {
					Minecraft.getInstance().execute(() -> TweakinToast.show(
						"imtweakin.screenshot",
						Component.translatable("imtweakin.screenshots.toast.title"),
						Component.translatable(ok ? "imtweakin.screenshots.toast.copied" : "imtweakin.screenshots.toast.saved"),
						3000L
					));
				}
			});
		} else if (toast) {
			Minecraft.getInstance().execute(() -> TweakinToast.show(
				"imtweakin.screenshot",
				Component.translatable("imtweakin.screenshots.toast.title"),
				Component.translatable("imtweakin.screenshots.toast.saved"),
				3000L
			));
		}

		if (openEditor) {
			Minecraft mc = Minecraft.getInstance();
			mc.execute(() -> open(mc, mc.gui.screen(), path));
		}
	}

	/** Lists all PNG screenshots in {@code screenshots/}, newest modified first. */
	public static List<Path> list(final Minecraft minecraft) {
		Path dir = directory(minecraft);
		if (!Files.isDirectory(dir)) {
			return List.of();
		}
		List<Path> files = new ArrayList<>();
		try (Stream<Path> stream = Files.list(dir)) {
			stream.filter(p -> Files.isRegularFile(p) && p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".png"))
				.forEach(files::add);
		} catch (IOException e) {
			ImTweakin.LOGGER.warn("Couldn't list screenshots in {}", dir, e);
			return List.of();
		}
		files.sort(Comparator.comparingLong(ScreenshotManager::lastModified).reversed());
		return files;
	}

	private static long lastModified(final Path path) {
		try {
			return Files.getLastModifiedTime(path).toMillis();
		} catch (IOException e) {
			return 0L;
		}
	}

	/** Atomically writes a {@link NativeImage} to {@code target} via a sibling temp file. */
	public static void saveAtomic(final NativeImage image, final Path target) throws IOException {
		Path parent = target.getParent();
		if (parent != null) {
			Files.createDirectories(parent);
		}
		Path tmp = Files.createTempFile(parent != null ? parent : Path.of("."), ".imt-shot-", ".png.tmp");
		try {
			image.writeToFile(tmp);
			try {
				Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
			} catch (IOException atomicFallback) {
				Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
			}
		} finally {
			Files.deleteIfExists(tmp);
		}
	}

	/** Builds a non-colliding sibling path like {@code 2026-12-19_06.54.15-edited.png}. */
	public static Path editedCopyPath(final Path original) {
		Path parent = original.getParent();
		String name = original.getFileName().toString();
		String stem = name.toLowerCase(Locale.ROOT).endsWith(".png") ? name.substring(0, name.length() - 4) : name;
		if (stem.endsWith("-edited")) {
			stem = stem.substring(0, stem.length() - "-edited".length());
		}
		Path candidate = (parent != null ? parent : Path.of(".")).resolve(stem + "-edited.png");
		for (int i = 2; Files.exists(candidate) && i < 1000; i++) {
			candidate = (parent != null ? parent : Path.of(".")).resolve(stem + "-edited-" + i + ".png");
		}
		return candidate;
	}

	public static void openFolder(final Minecraft minecraft) {
		Path dir = directory(minecraft);
		IO.execute(() -> {
			try {
				Files.createDirectories(dir);
				String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
				if (os.contains("win")) {
					new ProcessBuilder("explorer.exe", dir.toAbsolutePath().toString()).start();
				} else if (os.contains("mac")) {
					new ProcessBuilder("open", dir.toAbsolutePath().toString()).start();
				} else {
					new ProcessBuilder("xdg-open", dir.toAbsolutePath().toString()).start();
				}
			} catch (Exception e) {
				ImTweakin.LOGGER.warn("Couldn't open screenshots folder {}", dir, e);
			}
		});
	}

	/** Copies an in-memory edited {@link NativeImage} to the OS clipboard asynchronously. */
	public static void copyImageToClipboard(final NativeImage snapshot, final java.util.function.Consumer<Boolean> onDone) {
		// Copy pixels before moving off the render thread so the caller can keep editing safely.
		NativeImage copy = new NativeImage(snapshot.getWidth(), snapshot.getHeight(), false);
		copy.copyFrom(snapshot);
		IO.execute(() -> {
			Path tmp = null;
			try {
				tmp = Files.createTempFile("imtweakin-clip-", ".png");
				copy.writeToFile(tmp);
				boolean ok = copyPngSync(tmp);
				if (onDone != null) {
					onDone.accept(ok);
				}
			} catch (Exception e) {
				ImTweakin.LOGGER.warn("Failed to copy screenshot to clipboard", e);
				if (onDone != null) {
					onDone.accept(false);
				}
			} finally {
				copy.close();
				if (tmp != null) {
					try {
						Files.deleteIfExists(tmp);
					} catch (IOException ignored) {
					}
				}
			}
		});
	}

	public static void copyFileToClipboard(final Path png, final java.util.function.Consumer<Boolean> onDone) {
		IO.execute(() -> {
			boolean ok = false;
			try {
				ok = copyPngSync(png);
			} catch (Exception e) {
				ImTweakin.LOGGER.warn("Failed to copy screenshot {} to clipboard", png, e);
			}
			if (onDone != null) {
				onDone.accept(ok);
			}
		});
	}

	private static boolean copyPngSync(final Path png) throws Exception {
		if (!GraphicsEnvironment.isHeadless()) {
			BufferedImage image = ImageIO.read(png.toFile());
			if (image != null) {
				Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new ImageTransferable(image), null);
				return true;
			}
		}

		// Headless fallback: on Windows (where LWJGL/Minecraft sets java.awt.headless=true), use PowerShell STA clipboard.
		String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
		if (os.contains("win")) {
			ProcessBuilder pb = new ProcessBuilder(
				"powershell", "-NoProfile", "-NonInteractive", "-STA", "-Command",
				"Add-Type -AssemblyName System.Windows.Forms; Add-Type -AssemblyName System.Drawing; "
					+ "$img = [System.Drawing.Image]::FromFile($env:IMT_CLIP_PATH); "
					+ "try { [System.Windows.Forms.Clipboard]::SetImage($img) } finally { $img.Dispose() }"
			);
			pb.environment().put("IMT_CLIP_PATH", png.toAbsolutePath().toString());
			Process p = pb.start();
			return p.waitFor() == 0;
		}
		if (os.contains("mac")) {
			ProcessBuilder pb = new ProcessBuilder(
				"osascript", "-e",
				"set the clipboard to (read (POSIX file (system attribute \"IMT_CLIP_PATH\")) as «class PNGf»)"
			);
			pb.environment().put("IMT_CLIP_PATH", png.toAbsolutePath().toString());
			return pb.start().waitFor() == 0;
		}
		// Linux Wayland/X11 fallback
		ProcessBuilder wl = new ProcessBuilder("wl-copy", "--type", "image/png");
		wl.redirectInput(png.toFile());
		try {
			if (wl.start().waitFor() == 0) {
				return true;
			}
		} catch (IOException ignored) {
		}
		ProcessBuilder xclip = new ProcessBuilder("xclip", "-selection", "clipboard", "-t", "image/png", "-i", png.toAbsolutePath().toString());
		try {
			return xclip.start().waitFor() == 0;
		} catch (IOException ignored) {
			return false;
		}
	}

	private record ImageTransferable(Image image) implements Transferable {
		@Override
		public DataFlavor[] getTransferDataFlavors() {
			return new DataFlavor[] { DataFlavor.imageFlavor };
		}

		@Override
		public boolean isDataFlavorSupported(final DataFlavor flavor) {
			return DataFlavor.imageFlavor.equals(flavor);
		}

		@Override
		public Object getTransferData(final DataFlavor flavor) throws UnsupportedFlavorException {
			if (!isDataFlavorSupported(flavor)) {
				throw new UnsupportedFlavorException(flavor);
			}
			return this.image;
		}
	}
}
