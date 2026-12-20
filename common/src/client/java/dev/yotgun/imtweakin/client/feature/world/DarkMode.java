package dev.yotgun.imtweakin.client.feature.world;

import com.mojang.blaze3d.platform.NativeImage;
import dev.yotgun.imtweakin.client.config.Modules;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackResources;
import org.jspecify.annotations.Nullable;

/**
 * Dark Mode: dark versions of the bright GUI textures (inventories and other containers, the recipe book,
 * advancements and toasts), made from the vanilla textures every time resources load. Only grey pixels change, so
 * coloured details (arrows, flames, bars, icons) keep their colours. Resource packs that have their own copy of one
 * of these textures win over it, which is why the module page lists them.
 *
 * <p>Toggling it needs a resource reload, which {@link ResourceWatcher} starts once the menu is closed.
 */
public final class DarkMode {
	/** The label colour vanilla uses in containers (CommonColors.DARK_GRAY). */
	private static final int LABEL = 0xFF404040;
	private static final int LIGHT_LABEL = 0xFFE0E0E0;
	/** Grey levels in, grey levels out. Panels (C6) go dark, slots (8B) darker, highlights (FF) stay lighter. */
	private static final int[][] CURVE = {{0x00, 0x00}, {0x37, 0x13}, {0x55, 0x1B}, {0x8B, 0x24}, {0xC6, 0x33}, {0xFF, 0x58}};
	private static final Set<String> TOASTS = Set.of("advancement", "recipe", "system", "tutorial", "now_playing");

	private static volatile boolean applied;
	private static volatile String appliedKey = "";
	private static volatile List<Component> conflicts = List.of();

	private DarkMode() {
	}

	static void resetApplied() {
		applied = false;
		appliedKey = "";
		conflicts = List.of();
	}

	/** Adds the dark textures to the runtime pack, if the module is on. */
	static void addFiles(final RuntimePack.Sources sources, final Map<Identifier, Supplier<byte @Nullable []>> files) {
		appliedKey = key();
		applied = Modules.DARK_MODE.enabled();
		if (!applied) {
			conflicts = List.of();
			return;
		}

		Set<String> conflicting = new LinkedHashSet<>();
		List<Component> titles = new ArrayList<>();
		for (Identifier id : sources.listVanilla(Identifier.DEFAULT_NAMESPACE, "textures/gui")) {
			if (!id.getPath().endsWith(".png") || !included(id.getPath())) {
				continue;
			}

			for (PackResources pack : sources.overriding(id)) {
				if (conflicting.add(pack.packId())) {
					titles.add(pack.location().title());
				}
			}

			files.put(id, () -> {
				NativeImage image = sources.vanilla(id);
				if (image == null) {
					return null;
				}

				int w = image.getWidth();
				int h = image.getHeight();
				int[] pixels = RuntimePack.pixels(image);
				for (int i = 0; i < pixels.length; i++) {
					pixels[i] = darken(pixels[i]);
				}

				return RuntimePack.png(pixels, w, h);
			});
		}

		conflicts = List.copyOf(titles);
	}

	private static boolean included(final String path) {
		String p = path.substring("textures/gui/".length());
		if (p.startsWith("container/")) {
			return true;
		}

		if (p.startsWith("sprites/container/")) {
			// Slot icons are light outlines meant for dark slots already; the hover highlight must stay light.
			return !p.startsWith("sprites/container/slot/") && !p.contains("slot_highlight");
		}

		if (p.equals("recipe_book.png") || p.startsWith("sprites/recipe_book/")) {
			return Modules.DARK_MODE_RECIPE_BOOK.get();
		}

		if (p.equals("advancements/window.png") || p.startsWith("sprites/advancements/")) {
			return Modules.DARK_MODE_ADVANCEMENTS.get();
		}

		if (p.startsWith("sprites/toast/")) {
			String name = p.substring("sprites/toast/".length(), p.length() - ".png".length());
			return Modules.DARK_MODE_TOASTS.get() && TOASTS.contains(name);
		}

		return false;
	}

	/** Maps a grey (or nearly grey) pixel onto the dark curve. Coloured and see-through pixels stay as they are. */
	public static int darken(final int argb) {
		int a = argb >>> 24;
		if (a == 0) {
			return argb;
		}

		int r = argb >> 16 & 0xFF;
		int g = argb >> 8 & 0xFF;
		int b = argb & 0xFF;
		int max = Math.max(r, Math.max(g, b));
		int min = Math.min(r, Math.min(g, b));
		if (max - min > 24) {
			return argb;
		}

		float avg = (r + g + b) / 3.0F;
		float mapped = curve(avg);
		return a << 24 | channel(mapped + (r - avg) * 0.5F) << 16 | channel(mapped + (g - avg) * 0.5F) << 8 | channel(mapped + (b - avg) * 0.5F);
	}

	private static float curve(final float value) {
		for (int i = 1; i < CURVE.length; i++) {
			if (value <= CURVE[i][0]) {
				float t = (value - CURVE[i - 1][0]) / (CURVE[i][0] - CURVE[i - 1][0]);
				return CURVE[i - 1][1] + t * (CURVE[i][1] - CURVE[i - 1][1]);
			}
		}

		return CURVE[CURVE.length - 1][1];
	}

	private static int channel(final float value) {
		return Math.clamp(Math.round(value), 0, 255);
	}

	/** Container titles are dark grey on a light panel; on a dark panel they become light grey. */
	public static int labelColor(final int color, final boolean shadow) {
		if (!applied || shadow || color != LABEL || !Modules.DARK_MODE_TEXT.get()) {
			return color;
		}

		Screen screen = Minecraft.getInstance().gui.screen();
		boolean dark = screen instanceof AbstractContainerScreen<?>
			|| screen instanceof AdvancementsScreen && Modules.DARK_MODE_ADVANCEMENTS.get();
		return dark ? LIGHT_LABEL : color;
	}

	/** Whether the loaded GUI textures are the dark ones (Dark Mode was on at the last resource reload). */
	public static boolean applied() {
		return applied;
	}

	/** What the dark textures depend on; a change means resources must reload. */
	static String key() {
		return Modules.DARK_MODE.enabled()
			? "on:" + Modules.DARK_MODE_RECIPE_BOOK.get() + Modules.DARK_MODE_ADVANCEMENTS.get() + Modules.DARK_MODE_TOASTS.get()
			: "off";
	}

	static boolean needsReload() {
		return !key().equals(appliedKey);
	}

	/** The resource packs (by title) that have their own copy of at least one texture Dark Mode changes. */
	public static List<Component> conflicts() {
		return conflicts;
	}
}
