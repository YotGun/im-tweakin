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
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.world.level.storage.LevelResource;
import org.jspecify.annotations.Nullable;

/**
 * Data the mod remembers that is not a setting: locked inventory slots (#53), the last seen contents of
 * each world's ender chest (#49) and each world's waypoints (#63, #64). Kept in {@code config/imtweakin-data.json}, separate from the settings, so
 * resetting or sharing the settings file never touches it.
 */
public final class DataStore {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve(ImTweakin.MOD_ID + "-data.json");

	private static final Set<Integer> LOCKED_SLOTS = new TreeSet<>();
	/** World key → encoded item list, so items are only decoded once a world (and its registries) is loaded. */
	private static final Map<String, JsonArray> ENDER_CHESTS = new HashMap<>();
	/** World key → waypoint list. */
	private static final Map<String, JsonArray> WAYPOINTS = new HashMap<>();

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

	public static @Nullable JsonArray waypoints(final String world) {
		return WAYPOINTS.get(world);
	}

	public static void setWaypoints(final String world, final JsonArray waypoints) {
		if (waypoints.isEmpty()) {
			WAYPOINTS.remove(world);
		} else {
			WAYPOINTS.put(world, waypoints);
		}
	}

	/** "sp:&lt;save folder&gt;" in singleplayer, "mp:&lt;address&gt;" on a server, null when not in a world. */
	public static @Nullable String worldKey(final Minecraft minecraft) {
		IntegratedServer server = minecraft.getSingleplayerServer();
		if (server != null) {
			return "sp:" + server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().getFileName();
		}

		ServerData data = minecraft.getCurrentServer();
		return data != null ? "mp:" + data.ip.toLowerCase(Locale.ROOT) : null;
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

			if (object.get("waypoints") instanceof JsonObject waypoints) {
				for (Map.Entry<String, JsonElement> entry : waypoints.entrySet()) {
					if (entry.getValue() instanceof JsonArray list) {
						WAYPOINTS.put(entry.getKey(), list);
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
		JsonObject waypoints = new JsonObject();
		WAYPOINTS.forEach(waypoints::add);
		root.add("waypoints", waypoints);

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
