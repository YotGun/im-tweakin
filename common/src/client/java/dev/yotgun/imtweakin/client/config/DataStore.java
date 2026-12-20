package dev.yotgun.imtweakin.client.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.yotgun.imtweakin.ImTweakin;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import dev.yotgun.imtweakin.platform.Platform;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.world.level.storage.LevelResource;
import org.jspecify.annotations.Nullable;

/**
 * Data the mod remembers that is not a setting: per-world locked inventory slots (#53), the last seen contents of
 * each world's ender chest (#49) and each world's waypoints (#63, #64). Kept in {@code config/imtweakin-data.json}, separate from the settings, so
 * resetting or sharing the settings file never touches it.
 */
public final class DataStore {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path FILE = Platform.INSTANCE.configDir().resolve(ImTweakin.MOD_ID + "-data.json");
	private static final SnapshotWriter writer = new SnapshotWriter(FILE);
	private static final Set<Integer> sessionLocks = new TreeSet<>();
	private static final Map<String, String> signs = new HashMap<>();
	private static final Map<String, String> seeds = new HashMap<>();
	private static int retry;
	private static final JsonObject extra = new JsonObject();
	private static boolean readOnly;

	public static boolean hasSaveProblem() {
		return readOnly || writer.failed();
	}

	private static final Set<Integer> LEGACY_LOCKED_SLOTS = new TreeSet<>();
	/** World key → locked slot indices. */
	private static final Map<String, Set<Integer>> LOCKED_SLOTS_BY_WORLD = new HashMap<>();
	/** World key → encoded item list, so items are only decoded once a world (and its registries) is loaded. */
	private static final Map<String, JsonArray> ENDER_CHESTS = new HashMap<>();
	/** World key → waypoint list. */
	private static final Map<String, JsonArray> WAYPOINTS = new HashMap<>();
	private static boolean dirty;
	private static int dirtyTicks;

	private DataStore() {
	}

	/** Locked slots for the current world/server, or a throwaway set when not in a world. */
	public static Set<Integer> lockedSlots() {
		String world = worldKey(Minecraft.getInstance());
		if (world == null) {
			// Not in a world: a throwaway set, so a stray add/remove can't throw or leak into a real world.
			return sessionLocks;
		}

		return lockedSlots(world);
	}

	public static Set<Integer> lockedSlots(final String world) {
		return LOCKED_SLOTS_BY_WORLD.computeIfAbsent(world, k -> new TreeSet<>());
	}

	public static String sign() {
		return signs.getOrDefault(worldKey(Minecraft.getInstance()), "");
	}

	public static void rememberSign(String value) {
		String key = worldKey(Minecraft.getInstance());
		if (key != null && !value.equals(sign())) {
			if (value.isEmpty()) {
				signs.remove(key);
			} else {
				signs.put(key, value);
			}
			markDirty();
		}
	}

	public static void forgetChest() {
		if (ENDER_CHESTS.remove(worldKey(Minecraft.getInstance())) != null) {
			markDirty();
		}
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

	/**
	 * Called for every inventory slot every frame (Item Lock), so the key is cached per server/connection
	 * instead of resolving the world folder path each time.
	 */
	public static @Nullable String worldKey(final Minecraft minecraft) {
		if (minecraft.player == null) {
			return null;
		}
		var connection = minecraft.player.connection;
		var playerId = minecraft.player.getUUID();
		if (cachedKey != null && cachedConnection == connection && playerId.equals(cachedPlayerId)) {
			return cachedKey;
		}
		if (cachedKey != null) {
			saveSeed();
			cachedKey = legacyKey = null;
			cachedConnection = null;
			cachedPlayerId = null;
		}
		IntegratedServer server = minecraft.getSingleplayerServer();
		ServerData remote = minecraft.getCurrentServer();
		if (server == null && remote == null) {
			return null;
		}
		legacyKey = server != null
			? "sp:" + server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().getFileName()
			: "mp:" + remote.ip.toLowerCase(Locale.ROOT);
		String source = server == null ? legacyKey : legacyKey + ":" + server.getWorldGenSettings().options().seed();
		cachedKey = playerId + ":" + java.util.UUID.nameUUIDFromBytes(source.getBytes(StandardCharsets.UTF_8));
		cachedConnection = connection;
		cachedPlayerId = playerId;
		Modules.SEED_MAP_SEED.set(seeds.getOrDefault(cachedKey, ""));
		return cachedKey;
	}

	private static @Nullable String cachedKey;
	private static @Nullable String legacyKey;
	private static net.minecraft.client.multiplayer.@Nullable ClientPacketListener cachedConnection;
	private static java.util.@Nullable UUID cachedPlayerId;

	public static void disconnect() {
		saveSeed();
		cachedKey = legacyKey = null;
		cachedConnection = null;
		cachedPlayerId = null;
		Modules.SEED_MAP_SEED.reset();
		sessionLocks.clear();
		flush();
	}

	private static void saveSeed() {
		if (cachedKey != null) {
			String current = Modules.SEED_MAP_SEED.get();
			if (!current.equals(seeds.getOrDefault(cachedKey, ""))) {
				if (current.isEmpty()) {
					seeds.remove(cachedKey);
				} else {
					seeds.put(cachedKey, current);
				}
				markDirty();
			}
		}
	}

	public static boolean hasLegacy() {
		return worldKey(Minecraft.getInstance()) != null && (!LEGACY_LOCKED_SLOTS.isEmpty()
			|| LOCKED_SLOTS_BY_WORLD.containsKey(legacyKey) || WAYPOINTS.containsKey(legacyKey));
	}

	/** Explicit one-time claim. Never silently copy another account's chest or sign text. */
	public static void importLegacy() {
		if (!hasLegacy()) {
			return;
		}
		Set<Integer> old = LOCKED_SLOTS_BY_WORLD.remove(legacyKey);
		if (old != null) {
			lockedSlots().addAll(old);
		}
		lockedSlots().addAll(LEGACY_LOCKED_SLOTS);
		LEGACY_LOCKED_SLOTS.clear();
		JsonArray points = WAYPOINTS.remove(legacyKey);
		if (points != null) {
			WAYPOINTS.computeIfAbsent(cachedKey, k -> new JsonArray()).addAll(points);
			dev.yotgun.imtweakin.client.feature.survival.Waypoints.invalidate();
		}
		save();
	}

	public static void load() {
		if (!Files.exists(FILE)) {
			return;
		}

		try (Reader reader = Files.newBufferedReader(FILE, StandardCharsets.UTF_8)) {
			JsonElement root = JsonParser.parseReader(reader);
			if (!root.isJsonObject()) {
				throw new IllegalArgumentException("Expected data object");
			}

			JsonObject object = root.getAsJsonObject();
			// Validate every collection before applying any part of a potentially newer data file.
			for (var field : object.entrySet()) {
				switch (field.getKey()) {
					case "last_signs", "map_seeds" -> {
						for (var value : field.getValue().getAsJsonObject().entrySet()) {
							if (!value.getValue().getAsJsonPrimitive().isString()) {
								throw new IllegalArgumentException(field.getKey());
							}
						}
					}
					case "locked_slots" -> validateSlots(field.getValue().getAsJsonArray());
					case "locked_slots_by_world", "waypoints", "ender_chests" -> {
						for (var entry : field.getValue().getAsJsonObject().entrySet()) {
							JsonArray array = entry.getValue().getAsJsonArray();
							if (field.getKey().equals("locked_slots_by_world")) {
								validateSlots(array);
							}
						}
					}
					default -> extra.add(field.getKey(), field.getValue());
				}
			}
			readStrings(object, "last_signs", signs);
			readStrings(object, "map_seeds", seeds);
			if (object.get("locked_slots_by_world") instanceof JsonObject worlds) {
				worlds.entrySet().forEach(entry -> {
					Set<Integer> set = new TreeSet<>();
					entry.getValue().getAsJsonArray().forEach(slot -> set.add(slot.getAsInt()));
					if (!set.isEmpty()) {
						LOCKED_SLOTS_BY_WORLD.put(entry.getKey(), set);
					}
				});
			}
			if (object.get("locked_slots") instanceof JsonArray slots) {
				slots.forEach(slot -> LEGACY_LOCKED_SLOTS.add(slot.getAsInt()));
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
			readOnly = true;
			ImTweakin.LOGGER.error("Could not read {}", FILE, e);
		}
	}

	/** Schedules a debounced background save so rapid slot moves don't block the main thread. */
	public static void markDirty() {
		dirty = true;
		dirtyTicks = 0;
	}

	/** Flushes pending dirty data periodically from the client tick loop without blocking the main thread. */
	public static void tick() {
		if (++retry >= 100) {
			retry = 0;
			writer.retry();
		}
		saveSeed();
		if (!dirty) {
			return;
		}

		dirtyTicks++;
		if (dirtyTicks >= 20) {
			dirty = false;
			dirtyTicks = 0;
			saveAsync();
		}
	}

	/** Immediately flushes any pending dirty data (e.g. on disconnect). */
	public static void flush() {
		if (dirty) {
			dirty = false;
			dirtyTicks = 0;
			saveAsync();
		}
	}

	public static void save() {
		dirty = false;
		dirtyTicks = 0;
		saveAsync();
	}

	private static void saveAsync() {
		if (!readOnly) {
			writer.submit(snapshot());
		}
	}

	public static void shutdown() {
		disconnect();
		writer.shutdown();
	}

	private static void readStrings(JsonObject root, String key, Map<String, String> target) {
		if (root.get(key) instanceof JsonObject entries) {
			entries.entrySet().forEach(entry -> target.put(entry.getKey(), entry.getValue().getAsString()));
		}
	}

	private static void validateSlots(JsonArray slots) {
		for (JsonElement slot : slots) {
			if (!slot.getAsJsonPrimitive().isNumber() || slot.getAsDouble() < 0 || slot.getAsDouble() > 40
				|| slot.getAsBigDecimal().intValueExact() != slot.getAsInt()) {
				throw new IllegalArgumentException("Invalid locked slot");
			}
		}
	}

	private static JsonObject snapshot() {
		JsonObject root = extra.deepCopy();
		root.add("last_signs", GSON.toJsonTree(signs));
		root.add("map_seeds", GSON.toJsonTree(seeds));
		JsonObject lockedWorlds = new JsonObject();
		LOCKED_SLOTS_BY_WORLD.forEach((world, set) -> {
			if (!set.isEmpty()) {
				JsonArray slots = new JsonArray();
				set.forEach(slots::add);
				lockedWorlds.add(world, slots);
			}
		});
		root.add("locked_slots_by_world", lockedWorlds);
		if (!LEGACY_LOCKED_SLOTS.isEmpty()) {
			JsonArray legacy = new JsonArray();
			LEGACY_LOCKED_SLOTS.forEach(legacy::add);
			root.add("locked_slots", legacy);
		}

		JsonObject chests = new JsonObject();
		ENDER_CHESTS.forEach((world, arr) -> chests.add(world, arr.deepCopy()));
		root.add("ender_chests", chests);
		JsonObject waypoints = new JsonObject();
		WAYPOINTS.forEach((world, arr) -> waypoints.add(world, arr.deepCopy()));
		root.add("waypoints", waypoints);
		return root;
	}
}
