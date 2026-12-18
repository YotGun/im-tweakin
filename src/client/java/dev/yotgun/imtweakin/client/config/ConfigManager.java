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
	private static final int VERSION = 3;
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve(ImTweakin.MOD_ID + ".json");

	private ConfigManager() {
	}

	public static void load() {
		if (!Files.exists(FILE)) {
			save();
			return;
		}

		boolean migrated = false;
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

			JsonElement version = root.getAsJsonObject().get("version");
			int fileVersion = version != null && version.isJsonPrimitive() ? version.getAsInt() : 1;
			migrated = migrate(modules) | migrateDefaults(modules, fileVersion) | migrateV3(modules, fileVersion);
		} catch (Exception e) {
			ImTweakin.LOGGER.error("Could not read {}, using default settings", FILE, e);
		}

		if (migrated) {
			save();
		}
	}

	/**
	 * Version 2 changed some defaults and merged Hide Hand When Zoomed into Zoom. Settings still on the old default
	 * move to the new one; anything changed by hand is kept.
	 */
	private static boolean migrateDefaults(final JsonObject modules, final int fileVersion) {
		if (fileVersion >= 2) {
			return false;
		}

		JsonElement hideHand = modules.has("hide_hand_zoom") ? modules.getAsJsonObject("hide_hand_zoom").get("enabled") : null;
		if (hideHand != null && hideHand.isJsonPrimitive()) {
			Modules.ZOOM_HIDE_HAND.set(hideHand.getAsBoolean());
		}

		moveDefault(Modules.LOW_FIRE_LOWER_BY, 0.5, 0.35);
		if (!Modules.LOW_FIRE_WORLD.get()) {
			Modules.LOW_FIRE_WORLD.set(true);
		}

		moveDefault(Modules.LOW_SHIELD_LOWER_BY, 0.3, 0.45);
		if (Modules.ZOOM_SMOOTH.get()) {
			Modules.ZOOM_SMOOTH.set(false);
		}

		return true;
	}

	/** Version 3: fixes Hit Color alpha default, defaults Hide Vanilla Potions on, migrates old HUD background toggle. */
	private static boolean migrateV3(final JsonObject modules, final int fileVersion) {
		if (fileVersion >= 3) {
			return false;
		}

		if (Modules.HIT_COLOR_COLOR.get() == 0xB2FF0000) {
			Modules.HIT_COLOR_COLOR.set(0x4DFF0000);
		}

		if (!Modules.INTERFACE_HUD_BACKGROUND.get()) {
			Modules.INTERFACE_HUD_STYLE.set(Choices.HudStyle.PLAIN);
		}

		if (!Modules.POTION_HUD_HIDE_VANILLA.get()) {
			Modules.POTION_HUD_HIDE_VANILLA.set(true);
		}

		return true;
	}

	private static void moveDefault(final SliderSetting setting, final double oldDefault, final double newDefault) {
		if (Math.abs(setting.get() - oldDefault) < 1.0E-6) {
			setting.set(newDefault);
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

		boolean found = false;
		boolean enabled = false;
		String[][] moves = {
			{"pumpkin_blur", "opacity", "pumpkin"}, {"powder_snow", "opacity", "powder_snow"},
			{"end_crystals", "scale", "crystal_scale"}, {"end_crystals", "no_bounce", "crystal_no_bounce"}, {"end_crystals", "no_spin", "crystal_no_spin"}
		};
		for (String[] move : moves) {
			JsonElement old = modules.get(move[0]);
			if (old == null || !old.isJsonObject()) {
				continue;
			}

			found = true;
			JsonObject object = old.getAsJsonObject();
			JsonElement on = object.get("enabled");
			enabled |= on != null && on.isJsonPrimitive() && on.getAsBoolean();
			JsonElement value = object.get(move[1]);
			if (value != null) {
				for (Setting setting : Modules.NO_RENDER.settings()) {
					if (setting.id().equals(move[2])) {
						setting.fromJson(value);
					}
				}
			}
		}

		if (enabled) {
			Modules.NO_RENDER.setEnabled(true);
		}

		return found;
	}

	private static boolean migrateSeedMap(final JsonObject modules) {
		// Chunk Borders became the Seed Map: keep the seed and whether slime chunks were shown on the ground.
		JsonElement old = modules.get("chunk_borders");
		if (old != null && old.isJsonObject() && !modules.has(Modules.SEED_MAP.id())) {
			JsonObject chunkBorders = old.getAsJsonObject();
			JsonElement seed = chunkBorders.get("seed");
			if (seed != null) {
				Modules.SEED_MAP_SEED.fromJson(seed);
			}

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
