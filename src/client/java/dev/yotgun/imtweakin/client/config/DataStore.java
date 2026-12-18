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
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.fabricmc.loader.api.FabricLoader;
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
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve(ImTweakin.MOD_ID + "-data.json");
	private static final ExecutorService IO_EXECUTOR = Executors.newSingleThreadExecutor(r -> {
		Thread t = new Thread(r, "imtweakin-datastore");
		t.setDaemon(true);
		return t;
	});

	/** Legacy global locked slots from older versions, migrated into the first world joined if needed. */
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

	/** Locked slots for the current world/server, or an empty unmodifiable set when not in a world. */
	public static Set<Integer> lockedSlots() {
		String world = worldKey(Minecraft.getInstance());
		if (world == null) {
			// Not in a world: a throwaway set, so a stray add/remove can't throw or leak into a real world.
			return new TreeSet<>();
		}

		return lockedSlots(world);
	}

	public static Set<Integer> lockedSlots(final String world) {
		return LOCKED_SLOTS_BY_WORLD.computeIfAbsent(world, k -> {
			Set<Integer> set = new TreeSet<>();
			if (!LEGACY_LOCKED_SLOTS.isEmpty()) {
				set.addAll(LEGACY_LOCKED_SLOTS);
				LEGACY_LOCKED_SLOTS.clear();
				markDirty();
			}
			return set;
		});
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
	/**
	 * Called for every inventory slot every frame (Item Lock), so the key is cached per server/connection
	 * instead of resolving the world folder path each time.
	 */
	public static @Nullable String worldKey(final Minecraft minecraft) {
		IntegratedServer server = minecraft.getSingleplayerServer();
		Object source = server != null ? server : minecraft.getCurrentServer();
		if (source == null) {
			return null;
		}

		if (source != cachedKeySource) {
			cachedKeySource = source;
			cachedKey = server != null
				? "sp:" + server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().getFileName()
				: "mp:" + ((ServerData) source).ip.toLowerCase(Locale.ROOT);
		}

		return cachedKey;
	}

	private static @Nullable Object cachedKeySource;
	private static @Nullable String cachedKey;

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
			if (object.get("locked_slots_by_world") instanceof JsonObject worlds) {
				for (Map.Entry<String, JsonElement> entry : worlds.entrySet()) {
					if (entry.getValue() instanceof JsonArray slots) {
						Set<Integer> set = new TreeSet<>();
						for (JsonElement slot : slots) {
							if (slot.isJsonPrimitive() && slot.getAsJsonPrimitive().isNumber()) {
								set.add(slot.getAsInt());
							}
						}
						if (!set.isEmpty()) {
							LOCKED_SLOTS_BY_WORLD.put(entry.getKey(), set);
						}
					}
				}
			} else if (object.get("locked_slots") instanceof JsonArray slots) {
				for (JsonElement slot : slots) {
					if (slot.isJsonPrimitive() && slot.getAsJsonPrimitive().isNumber()) {
						LEGACY_LOCKED_SLOTS.add(slot.getAsInt());
					}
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

	/** Schedules a debounced background save so rapid slot moves don't block the main thread. */
	public static void markDirty() {
		dirty = true;
		dirtyTicks = 0;
	}

	/** Flushes pending dirty data periodically from the client tick loop without blocking the main thread. */
	public static void tick() {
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
		String json = GSON.toJson(snapshot());
		if (IO_EXECUTOR.isShutdown()) {
			writeFile(json);
		} else {
			IO_EXECUTOR.execute(() -> writeFile(json));
		}
	}

	/** On game exit: writes anything pending and waits for queued writes, since the writer thread is a daemon. */
	public static void shutdown() {
		flush();
		IO_EXECUTOR.shutdown();
		try {
			IO_EXECUTOR.awaitTermination(5, java.util.concurrent.TimeUnit.SECONDS);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}

	private static JsonObject snapshot() {
		JsonObject root = new JsonObject();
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

	private static void writeFile(final String json) {
		try {
			Files.createDirectories(FILE.getParent());
			Path temp = FILE.resolveSibling(FILE.getFileName() + ".tmp");
			try (Writer writer = Files.newBufferedWriter(temp, StandardCharsets.UTF_8)) {
				writer.write(json);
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
