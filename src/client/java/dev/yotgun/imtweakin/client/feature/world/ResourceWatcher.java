package dev.yotgun.imtweakin.client.feature.world;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.jspecify.annotations.Nullable;

/**
 * Applies changes to the texture modules. Glowing Ores and Connected Textures only change how chunks are built, so
 * chunks are rebuilt straight away. Dark Mode changes textures, which needs a full resource reload; that waits
 * until the mod's menu is closed so flipping a few settings only reloads once.
 */
public final class ResourceWatcher {
	private static @Nullable String chunkKey;

	private ResourceWatcher() {
	}

	public static void tick(final Minecraft minecraft) {
		Continuity.tick(minecraft);
		OreLight.tick(minecraft);
		String key = GlowingOres.key() + "|" + ConnectedTextures.key();
		if (chunkKey == null) {
			chunkKey = key;
		} else if (!key.equals(chunkKey)) {
			chunkKey = key;
			minecraft.levelExtractor.allChanged();
		}

		if (DarkMode.needsReload() && minecraft.gui.overlay() == null && !inMenu(minecraft.gui.screen())) {
			minecraft.reloadResourcePacks();
		}
	}

	private static boolean inMenu(final @Nullable Screen screen) {
		return screen != null && screen.getClass().getName().startsWith("dev.yotgun.imtweakin.");
	}
}
