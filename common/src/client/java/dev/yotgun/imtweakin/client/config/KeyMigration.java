package dev.yotgun.imtweakin.client.config;

import com.mojang.blaze3d.platform.InputConstants;
import dev.yotgun.imtweakin.ImTweakin;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

/**
 * 1.0.x gave modules like Freecam and Zoom a separate "Toggle ..." key next to their own key. Those toggle keys are
 * gone (one key per module), so a bind the player set on one moves to the module's own key, if that is still
 * unbound. Minecraft drops unknown keys the next time it saves options.txt, so this only finds anything once.
 */
public final class KeyMigration {
	private static final String PREFIX = "key_key.imtweakin.module.";

	private KeyMigration() {
	}

	/** Called once, on the first client tick (options.txt has been read by then). */
	public static void run(final Minecraft minecraft) {
		Path file = minecraft.gameDirectory.toPath().resolve("options.txt");
		boolean changed = false;
		try {
			if (!Files.isRegularFile(file)) {
				return;
			}
			for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
				if (!line.startsWith(PREFIX)) {
					continue;
				}
				int colon = line.indexOf(':');
				if (colon < 0) {
					continue;
				}
				String id = line.substring(PREFIX.length(), colon);
				// NeoForge writes "key.keyboard.g:NONE" (key and modifier); only the key matters here.
				String value = line.substring(colon + 1);
				int modifier = value.indexOf(':');
				if (modifier >= 0) {
					value = value.substring(0, modifier);
				}
				Module module = Modules.all().stream().filter(m -> m.id().equals(id)).findFirst().orElse(null);
				if (module == null || !module.hasOwnKey() || value.equals(InputConstants.UNKNOWN.getName())) {
					continue;
				}
				KeyMapping own = KeyMapping.get(module.shortcut());
				if (own != null && own.isUnbound()) {
					own.setKey(InputConstants.getKey(value));
					changed = true;
				}
			}
		} catch (Exception e) {
			ImTweakin.LOGGER.warn("Could not carry over old I'm Tweakin key binds", e);
			return;
		}

		if (changed) {
			KeyMapping.resetMapping();
			minecraft.options.save();
		}
	}
}
