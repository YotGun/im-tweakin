package dev.yotgun.imtweakin.client.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.yotgun.imtweakin.ImTweakin;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import dev.yotgun.imtweakin.platform.Platform;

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
	private static final int VERSION = 3;
	private static final Path FILE = Platform.INSTANCE.configDir().resolve(ImTweakin.MOD_ID + ".json");

	private ConfigManager() {
	}

	private static final SnapshotWriter writer = new SnapshotWriter(FILE);
	private static JsonObject original = new JsonObject();
	private static boolean readOnly;

	public static boolean hasSaveProblem() {
		return readOnly || writer.failed();
	}
	private static int pending;
	private static int retry;

	public static void load() {
		if (!Files.exists(FILE)) {
			save();
			return;
		}
		try (Reader reader = Files.newBufferedReader(FILE, StandardCharsets.UTF_8)) {
			JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
			JsonElement version = root.get("version");
			int fileVersion = version == null ? 1 : version.getAsBigDecimal().intValueExact();
			if (fileVersion < 1 || fileVersion > VERSION || version != null && !version.getAsJsonPrimitive().isNumber()) {
				throw new IllegalArgumentException("Unsupported config version " + version);
			}
			JsonObject modules = root.getAsJsonObject("modules");
			if (modules == null) {
				throw new IllegalArgumentException("Missing modules");
			}
			validate(modules);
			boolean upgrade = fileVersion < VERSION
				|| modules.has("sign_copy") && modules.getAsJsonObject("sign_copy").has("last_text")
				|| modules.has("seed_map") && modules.getAsJsonObject("seed_map").has(Modules.SEED_MAP_SEED.id());
			if (upgrade) {
				Path backup = FILE.resolveSibling(FILE.getFileName() + ".v" + fileVersion + ".bak");
				if (!Files.exists(backup)) {
					Files.copy(FILE, backup);
				}
			}
			original = root;
			for (Module module : Modules.all()) {
				if (!(modules.get(module.id()) instanceof JsonObject object)) {
					continue;
				}
				// Session modules (Freecam, Autoclicker) always start off; older files may have them saved as on.
				if (module.hasToggle() && !module.isSession() && object.has("enabled")) {
					module.setEnabled(object.get("enabled").getAsBoolean());
				}
				for (Setting setting : module.settings()) {
					if (object.has(setting.id()) && setting != Modules.SIGN_COPY_LAST_TEXT && setting != Modules.SEED_MAP_SEED) {
						setting.fromJson(object.get(setting.id()));
					}
				}
			}
			if (fileVersion < 2 && modules.get("hide_hand_zoom") instanceof JsonObject old && old.has("enabled")
				&& !(modules.get("zoom") instanceof JsonObject zoom && zoom.has(Modules.ZOOM_HIDE_HAND.id()))) {
				Modules.ZOOM_HIDE_HAND.set(isOn(old));
			}
			if (fileVersion < 3 && modules.get("interface") instanceof JsonObject ui && !ui.has(Modules.INTERFACE_HUD_STYLE.id())
				&& !Modules.INTERFACE_HUD_BACKGROUND.get()) {
				Modules.INTERFACE_HUD_STYLE.set(Choices.HudStyle.PLAIN);
			}
			if (migrate(modules) || upgrade) {
				save();
			}
		} catch (Exception e) {
			readOnly = true;
			ImTweakin.LOGGER.error("Cannot load {}. Settings are read-only until the file is repaired and the game restarts.", FILE, e);
		}
	}

	private static void validate(JsonObject modules) {
		for (String id : java.util.List.of("pumpkin_blur", "powder_snow", "end_crystals", "hide_hand_zoom",
				"chunk_borders", "totem_animation", "totem_counter")) {
			if (!modules.has(id)) {
				continue;
			}
			JsonObject legacy = modules.getAsJsonObject(id);
			for (String field : java.util.List.of("enabled", "slime_chunks", "no_bounce", "no_spin")) {
				if (legacy.has(field) && !legacy.getAsJsonPrimitive(field).isBoolean()) {
					throw new IllegalArgumentException(id + "." + field);
				}
			}
			for (String field : java.util.List.of("opacity", "scale")) {
				if (legacy.has(field) && (!legacy.getAsJsonPrimitive(field).isNumber()
					|| !Double.isFinite(legacy.get(field).getAsDouble()))) {
					throw new IllegalArgumentException(id + "." + field);
				}
			}
		}
		for (Module module : Modules.all()) {
			if (!modules.has(module.id())) {
				continue;
			}
			JsonObject object = modules.getAsJsonObject(module.id());
			if (object.has("enabled") && !object.getAsJsonPrimitive("enabled").isBoolean()) {
				throw new IllegalArgumentException(module.id() + ".enabled");
			}
			for (Setting setting : module.settings()) {
				JsonElement value = object.get(setting.id());
				JsonElement schema = setting.toJson();
				if (value == null || schema == null) {
					continue;
				}
				if (setting instanceof TextSetting text && text.multi() && value.getAsString().length() > text.maxLength()) {
					throw new IllegalArgumentException("Selection too long for " + module.id() + "." + setting.id());
				}
				if (schema.isJsonObject()) {
					JsonObject position = value.getAsJsonObject();
					if (position.has("anchor")) {
						if (!position.get("anchor").isJsonPrimitive() || !position.getAsJsonPrimitive("anchor").isString()) {
							throw new IllegalArgumentException("Invalid position anchor");
						}
						HudPosition.Anchor.valueOf(position.get("anchor").getAsString());
					}
					for (String field : java.util.List.of("ox", "oy", "scale")) {
						if (position.has(field) && (!position.getAsJsonPrimitive(field).isNumber()
							|| !Double.isFinite(position.get(field).getAsDouble()))) {
							throw new IllegalArgumentException("Invalid position " + field);
						}
					}
				} else {
					var expected = schema.getAsJsonPrimitive();
					var actual = value.getAsJsonPrimitive();
					if (expected.isBoolean() != actual.isBoolean() || expected.isString() != actual.isString()
						|| actual.isNumber() && !Double.isFinite(actual.getAsDouble())) {
						throw new IllegalArgumentException(module.id() + "." + setting.id());
					}
					if (setting instanceof ChoiceSetting<?> choice) {
						String name = actual.getAsString().toUpperCase(java.util.Locale.ROOT);
						boolean known = choice.values().stream().anyMatch(v -> v.name().equals(name));
						if (!known) {
							throw new IllegalArgumentException("Unknown choice " + module.id() + "." + setting.id() + "=" + actual.getAsString());
						}
					} else if (setting instanceof ColorSetting && ColorSetting.parseHex(actual.getAsString(), 0xFF) == null) {
						throw new IllegalArgumentException("Invalid color " + module.id() + "." + setting.id() + "=" + actual.getAsString());
					}
				}
			}
		}
	}

	/** Carries settings over from modules that were replaced, so nothing typed in before is lost. */
	private static boolean migrate(final JsonObject modules) {
		return migrateSeedMap(modules) | migrateNoRender(modules) | migrateBetterTotem(modules);
	}

	/**
	 * Totem Animation and Totem Counter became Better Totem. Their settings keep their ids (the counter's position
	 * included), the module is on if either was, and each part is on if its old module was.
	 */
	private static boolean migrateBetterTotem(final JsonObject modules) {
		if (modules.has(Modules.BETTER_TOTEM.id())) {
			return false;
		}

		JsonObject animation = modules.get("totem_animation") instanceof JsonObject object ? object : null;
		JsonObject counter = modules.get("totem_counter") instanceof JsonObject object ? object : null;
		if (animation == null && counter == null) {
			return false;
		}

		boolean animationOn = animation != null && isOn(animation);
		boolean counterOn = counter != null && isOn(counter);
		for (JsonObject old : new JsonObject[] {animation, counter}) {
			if (old == null) {
				continue;
			}

			for (Setting setting : Modules.BETTER_TOTEM.settings()) {
				JsonElement value = old.get(setting.id());
				if (value != null) {
					setting.fromJson(value);
				}
			}
		}

		Modules.BETTER_TOTEM.setEnabled(animationOn || counterOn);
		Modules.TOTEM_ANIMATION.set(animationOn || !counterOn);
		Modules.TOTEM_COUNTER.set(counterOn || !animationOn);
		return true;
	}

	private static boolean isOn(final JsonObject module) {
		JsonElement enabled = module.get("enabled");
		return enabled != null && enabled.isJsonPrimitive() && enabled.getAsBoolean();
	}

	/** Pumpkin Blur, Powder Snow and End Crystals became part of No Render, which is on if any of them was. */
	private static boolean migrateNoRender(final JsonObject modules) {
		if (modules.has(Modules.NO_RENDER.id())) {
			return false;
		}

		if (!modules.has("pumpkin_blur") && !modules.has("powder_snow") && !modules.has("end_crystals")) {
			return false;
		}
		boolean found = false;
		boolean anyEnabled = false;
		for (String legacyId : java.util.List.of("pumpkin_blur", "powder_snow", "end_crystals")) {
			if (modules.get(legacyId) instanceof JsonObject object) {
				found = true;
				if (isOn(object)) {
					anyEnabled = true;
				}
			}
		}
		if (!anyEnabled) {
			return found;
		}
		Modules.PUMPKIN_BLUR_OPACITY.set(1);
		Modules.POWDER_SNOW_OPACITY.set(1);
		Modules.END_CRYSTALS_SCALE.set(1);
		Modules.END_CRYSTALS_NO_BOUNCE.set(false);
		Modules.END_CRYSTALS_NO_SPIN.set(false);
		String[][] moves = {
			{"pumpkin_blur", "opacity", "pumpkin"}, {"powder_snow", "opacity", "powder_snow"},
			{"end_crystals", "scale", "crystal_scale"}, {"end_crystals", "no_bounce", "crystal_no_bounce"}, {"end_crystals", "no_spin", "crystal_no_spin"}
		};
		for (String[] move : moves) {
			JsonElement old = modules.get(move[0]);
			if (old == null || !old.isJsonObject()) {
				continue;
			}

			JsonObject object = old.getAsJsonObject();
			if (!isOn(object)) {
				continue;
			}
			JsonElement value = object.get(move[1]);
			if (value != null) {
				for (Setting setting : Modules.NO_RENDER.settings()) {
					if (setting.id().equals(move[2])) {
						setting.fromJson(value);
					}
				}
			}
		}

		Modules.NO_RENDER.setEnabled(true);
		return true;
	}

	private static boolean migrateSeedMap(final JsonObject modules) {
		// Only carry display preferences forward. Old global seeds have no trusted world identity.
		JsonElement old = modules.get("chunk_borders");
		if (old != null && old.isJsonObject() && !modules.has(Modules.SEED_MAP.id())) {
			JsonObject chunkBorders = old.getAsJsonObject();
			JsonElement enabled = chunkBorders.get("enabled");
			JsonElement slime = chunkBorders.get("slime_chunks");
			if (enabled != null && enabled.isJsonPrimitive() && enabled.getAsBoolean() && slime != null && slime.isJsonPrimitive()) {
				Modules.SEED_MAP_SLIME.set(slime.getAsBoolean());
			}

			return true;
		}

		return false;
	}

	public static void save() {
		if (!readOnly && pending == 0) {
			pending = 4;
		}
	}

	public static void tick() {
		if (pending > 0 && --pending == 0) {
			flush();
		}
		if (++retry >= 100) {
			retry = 0;
			writer.retry();
		}
	}

	public static void shutdown() {
		if (pending > 0) {
			flush();
		}
		writer.shutdown();
	}

	private static void flush() {
		JsonObject root = original.deepCopy();
		JsonObject modules = root.get("modules") instanceof JsonObject saved ? saved : new JsonObject();
		for (Module module : Modules.all()) {
			JsonObject object = modules.get(module.id()) instanceof JsonObject saved ? saved : new JsonObject();
			if (module.hasToggle()) {
				object.addProperty("enabled", module.switchedOn() && !module.isSession());
			}

			for (Setting setting : module.settings()) {
				if (setting == Modules.SIGN_COPY_LAST_TEXT || setting == Modules.SEED_MAP_SEED) {
					object.remove(setting.id());
					continue;
				}
				JsonElement value = setting.toJson();
				if (value != null) {
					object.add(setting.id(), value);
				}
			}

			if (!object.isEmpty()) {
				modules.add(module.id(), object);
			}
		}

		root.addProperty("version", VERSION);
		root.add("modules", modules);
		writer.submit(root);
	}
}
