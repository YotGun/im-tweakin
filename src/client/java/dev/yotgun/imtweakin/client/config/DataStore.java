package dev.yotgun.imtweakin.client.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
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
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Data the mod remembers that is not a setting: locked inventory slots (#53) and the last seen contents of
 * each world's ender chest (#49). Kept in {@code config/imtweakin-data.json}, separate from the settings, so
 * resetting or sharing the settings file never touches it.
 */
public final class DataStore {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve(ImTweakin.MOD_ID + "-data.json");

	private static final Set<Integer> LOCKED_SLOTS = new TreeSet<>();
	/** World key → encoded item list, so items are only decoded once a world (and its registries) is loaded. */
	private static final Map<String, JsonArray> ENDER_CHESTS = new HashMap<>();

	private DataStore() {
	}

	public static Set<Integer> lockedSlots() {
		return LOCKED_SLOTS;
	}

	public static JsonArray enderChest(final String world) {
		return ENDER_CHESTS.get(world);
	}

	public static void setEnderChest(final String world, final JsonArray items) {
		ENDER_CHESTS.put(world, items);
	}

	public static void load() {
		if (!Files.exists(FILE)) {
			return;
		}

		try (Reader reader = Files.newBufferedReader(FILE, StandardCharsets.UTF_8)) {
			JsonElement root = JsonParser.parseReader(reader);
			if (!root.isJsonObject()) {
				return;
			}

			JsonObject object = root.getAsJsonObject();
			if (object.get("locked_slots") instanceof JsonArray slots) {
				for (JsonElement slot : slots) {
					LOCKED_SLOTS.add(slot.getAsInt());
				}
			}

			if (object.get("ender_chests") instanceof JsonObject chests) {
				for (Map.Entry<String, JsonElement> entry : chests.entrySet()) {
					if (entry.getValue() instanceof JsonArray items) {
						ENDER_CHESTS.put(entry.getKey(), items);
					}
				}
			}
		} catch (Exception e) {
			ImTweakin.LOGGER.error("Could not read {}", FILE, e);
		}
	}

	public static void save() {
		JsonObject root = new JsonObject();
		JsonArray slots = new JsonArray();
		LOCKED_SLOTS.forEach(slots::add);
		root.add("locked_slots", slots);
		JsonObject chests = new JsonObject();
		ENDER_CHESTS.forEach(chests::add);
		root.add("ender_chests", chests);

		try {
			Files.createDirectories(FILE.getParent());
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
