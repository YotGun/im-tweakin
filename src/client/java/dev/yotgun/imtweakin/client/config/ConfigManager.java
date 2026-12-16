package dev.yotgun.imtweakin.client.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.yotgun.imtweakin.ImTweakin;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Reads and writes {@code config/imtweakin.json}.
 *
 * <pre>
 * {
 *   "version": 1,
 *   "modules": {
 *     "low_fire": { "enabled": true, "lower_by": 0.5, "hide": false, ... },
 *     ...
 *   }
 * }
 * </pre>
 *
 * Unknown keys are ignored and missing keys keep their defaults, so adding or removing settings in later
 * versions never breaks an existing file.
 */
public final class ConfigManager {
	private static final int VERSION = 1;
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve(ImTweakin.MOD_ID + ".json");

	private ConfigManager() {
	}

	public static void load() {
		if (!Files.exists(FILE)) {
			save();
			return;
		}

		try (Reader reader = Files.newBufferedReader(FILE, StandardCharsets.UTF_8)) {
			JsonElement root = JsonParser.parseReader(reader);
			if (!root.isJsonObject() || !root.getAsJsonObject().has("modules")) {
				return;
			}

			JsonObject modules = root.getAsJsonObject().getAsJsonObject("modules");
			for (Module module : Modules.all()) {
				JsonElement element = modules.get(module.id());
				if (element == null || !element.isJsonObject()) {
					continue;
				}

				JsonObject object = element.getAsJsonObject();
				JsonElement enabled = object.get("enabled");
				if (module.hasToggle() && enabled != null && enabled.isJsonPrimitive()) {
					module.setEnabled(enabled.getAsBoolean());
				}

				for (Setting setting : module.settings()) {
					JsonElement value = object.get(setting.id());
					if (value != null) {
						setting.fromJson(value);
					}
				}
			}
		} catch (Exception e) {
			ImTweakin.LOGGER.error("Could not read {}, using default settings", FILE, e);
		}
	}

	public static void save() {
		JsonObject modules = new JsonObject();
		for (Module module : Modules.all()) {
			JsonObject object = new JsonObject();
			if (module.hasToggle()) {
				object.addProperty("enabled", module.enabled());
			}

			for (Setting setting : module.settings()) {
				JsonElement value = setting.toJson();
				if (value != null) {
					object.add(setting.id(), value);
				}
			}

			if (!object.isEmpty()) {
				modules.add(module.id(), object);
			}
		}

		JsonObject root = new JsonObject();
		root.addProperty("version", VERSION);
		root.add("modules", modules);

		try {
			Files.createDirectories(FILE.getParent());
			// Write to a temporary file first so a crash mid-write never leaves a broken config behind.
			Path temp = FILE.resolveSibling(FILE.getFileName() + ".tmp");
			try (Writer writer = Files.newBufferedWriter(temp, StandardCharsets.UTF_8)) {
				GSON.toJson(root, writer);
			}

			try {
				Files.move(temp, FILE, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
			} catch (AtomicMoveNotSupportedException e) {
				Files.move(temp, FILE, StandardCopyOption.REPLACE_EXISTING);
			}
		} catch (IOException e) {
			ImTweakin.LOGGER.error("Could not save {}", FILE, e);
		}
	}
}
