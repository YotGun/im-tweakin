package dev.yotgun.imtweakin.server;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.yotgun.imtweakin.CheatModules;
import dev.yotgun.imtweakin.ImTweakin;
import dev.yotgun.imtweakin.network.CheatPermissionsPayload;
import dev.yotgun.imtweakin.platform.Platform;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;
import org.jspecify.annotations.Nullable;

/**
 * Which cheat modules the server allows, saved per world in {@code imtweakin.json} next to {@code level.dat}.
 * Nothing is allowed until an operator runs {@code /tweakin enable}.
 */
public final class CheatPermissions {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final String FILE = "imtweakin.json";
	/** In {@link CheatModules#IDS} order, so lists and the packet read the same way every time. */
	private static final Set<String> allowed = new LinkedHashSet<>();
	private static @Nullable Path file;
	private static boolean pending;
	private static int retryTicks;
	private static int backoff;

	public enum Status { UNCHANGED, COMMITTED, FLUSHED, FAILED }
	public record Result(Status status, int changed) {}

	private CheatPermissions() {
	}

	public static void load(final MinecraftServer server) {
		allowed.clear();
		pending = false;
		backoff = 20;
		file = server.getWorldPath(LevelResource.ROOT).resolve(FILE);
		if (!Files.exists(file)) {
			return;
		}

		try {
			JsonElement root = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8));
			if (root instanceof JsonObject object && object.get("allowed_cheats") instanceof JsonArray array) {
				Set<String> read = new LinkedHashSet<>();
				for (JsonElement element : array) {
					if (element.isJsonPrimitive() && element.getAsJsonPrimitive().isString()) {
						read.add(element.getAsString());
					} else {
						throw new IllegalArgumentException("Expected a cheat id string");
					}
				}

				// Keep the known ids in their usual order; unknown ones (a module removed in an update) are dropped.
				for (String id : CheatModules.IDS) {
					if (read.contains(id)) {
						allowed.add(id);
					}
				}
			} else {
				throw new IllegalArgumentException("Missing allowed_cheats array");
			}
		} catch (IOException | RuntimeException e) {
			ImTweakin.LOGGER.error("Couldn't read {}, so no cheat modules are allowed", file, e);
		}
	}

	public static void unload() {
		flush();
		pending = false;
		allowed.clear();
		file = null;
	}

	public static boolean isAllowed(final String id) {
		return allowed.contains(id);
	}

	public static boolean pending() {
		return pending;
	}

	public static Result set(MinecraftServer server, List<String> ids, boolean allow) {
		Set<String> candidate = new LinkedHashSet<>();
		for (String id : CheatModules.IDS) {
			if (ids.contains(id) ? allow : allowed.contains(id)) {
				candidate.add(id);
			}
		}
		int changed = Math.abs(candidate.size() - allowed.size());
		if (changed == 0 && !pending) {
			return new Result(Status.UNCHANGED, 0);
		}
		boolean committed = save(candidate);
		if (committed || !allow) {
			pending = !committed;
			backoff = retryTicks = 20;
			if (changed > 0) {
				allowed.clear();
				allowed.addAll(candidate);
				for (ServerPlayer player : server.getPlayerList().getPlayers()) {
					GameplayGrants.refresh(player);
					send(player);
				}
			}
		}
		return new Result(committed ? (changed == 0 ? Status.FLUSHED : Status.COMMITTED) : Status.FAILED, changed);
	}

	public static void tick(MinecraftServer server) {
		if (pending && --retryTicks <= 0) {
			flush();
			backoff = Math.min(1200, backoff * 2);
			retryTicks = backoff;
		}
	}

	public static void flush() {
		if (pending && save(allowed)) {
			pending = false;
			ImTweakin.LOGGER.info("Saved pending cheat revocations");
		}
	}

	/** Tells one player what is allowed. Players without the mod are skipped. */
	public static void send(final ServerPlayer player) {
		if (Platform.INSTANCE.canSend(player, CheatPermissionsPayload.TYPE)) {
			Platform.INSTANCE.send(player, new CheatPermissionsPayload(new ArrayList<>(allowed)));
		}
	}

	private static boolean save(Set<String> candidate) {
		if (file == null) {
			return false;
		}

		JsonObject root = new JsonObject();
		JsonArray array = new JsonArray();
		candidate.forEach(array::add);
		root.add("allowed_cheats", array);
		try {
			dev.yotgun.imtweakin.AtomicFiles.write(file, GSON.toJson(root));
			return true;
		} catch (IOException | SecurityException e) {
			ImTweakin.LOGGER.error("Couldn't save {}. Unsaved revocations may be lost on restart.", file, e);
			return false;
		}
	}
}
