package dev.yotgun.imtweakin.client.feature.world;

import dev.yotgun.imtweakin.client.feature.cheat.Xray;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.jspecify.annotations.Nullable;

/**
 * Applies changes to the texture modules. Glowing Ores, Connected Textures and Xray only change how chunks are built, so
 * chunks are rebuilt straight away. Dark Mode and Glowing Ores' sheen frequency change textures, which needs a full
 * resource reload; that waits until the mod's menu is closed so flipping a few settings (or dragging a slider) only
 * reloads once.
 */
public final class ResourceWatcher {
	private static @Nullable String oreKey, textureKey, xrayKey;

	private ResourceWatcher() {
	}

	public static void tick(final Minecraft minecraft) {
		Continuity.tick(minecraft);
		OreLight.tick(minecraft);
		String ores = GlowingOres.key();
		String textures = ConnectedTextures.key();
		String xray = Xray.key();
		boolean changed = oreKey != null && (!ores.equals(oreKey) || !textures.equals(textureKey) || !xray.equals(xrayKey));
		oreKey = ores;
		textureKey = textures;
		xrayKey = xray;
		if (changed && minecraft.level != null) {
			minecraft.levelExtractor.allChanged();
		}

		if ((DarkMode.needsReload() || GlowingOres.sheenNeedsReload()) && minecraft.gui.overlay() == null && !inMenu(minecraft.gui.screen())) {
			minecraft.reloadResourcePacks();
		}
	}

	/** Whether the screen is one of the mod's own (the menu and its sub screens). */
	static boolean inMenu(final @Nullable Screen screen) {
		return screen != null && screen.getClass().getName().startsWith("dev.yotgun.imtweakin.");
	}
}
