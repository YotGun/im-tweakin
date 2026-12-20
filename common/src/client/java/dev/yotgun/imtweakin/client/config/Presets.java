package dev.yotgun.imtweakin.client.config;

import java.util.List;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

/** One-click presets from the main settings screen. */
public final class Presets {
	private Presets() {
	}

	/**
	 * Turns every module off so the game behaves exactly like vanilla. Settings are kept, so turning a module
	 * back on restores how it was configured. Vanilla's own options (FOV Effects, Toggle Sprint, ...) are left
	 * alone because they already are vanilla.
	 */
	public static void applyVanilla() {
		Modules.COUNTER_ONLY.set(false);
		for (Module module : Modules.all()) {
			if (module.hasToggle()) {
				module.setEnabled(false);
			}
		}

		// The Seed Map is a tool without a switch, but its slime chunk outline changes the world view.
		Modules.SEED_MAP_SLIME.set(false);
		Modules.TOGGLE_SPRINT_INSTANT_STOP.set(false);
		ConfigManager.save();
	}

	/** Turns on every module marked as PvP. Other modules are left as they are. */
	public static void applyPvp() {
		for (Module module : pvpModules()) {
			module.setEnabled(true);
		}

		ConfigManager.save();
	}

	/**
	 * Back to a fresh install: every module switch, every setting (including HUD positions) at its default and every
	 * I'm Tweakin key back to its default (unbound). Saved data is kept: the Seed Map seed, waypoints and the menu's
	 * own bookkeeping. Vanilla options shown in the menu (FOV Effects, Toggle Sprint, ...) belong to the game and
	 * are left alone.
	 */
	public static void resetEverything() {
		Modules.COUNTER_ONLY.set(false);
		for (Module module : Modules.all()) {
			if (module.hasToggle()) {
				module.setEnabled(module.enabledByDefault());
			}

			for (Setting setting : module.settings()) {
				boolean keep = setting == Modules.INTERFACE_MENU_OPENED
					|| setting == Modules.SEED_MAP_SEED
					|| setting == Modules.SIGN_COPY_LAST_TEXT
					|| setting instanceof VanillaOptionSetting
					|| setting instanceof VanillaToggleSetting;
				if (!keep) {
					setting.reset();
				}
			}
		}

		Minecraft minecraft = Minecraft.getInstance();
		for (KeyMapping key : minecraft.options.keyMappings) {
			if (key.getName().startsWith("key.imtweakin.")) {
				key.setKey(key.getDefaultKey());
			}
		}

		KeyMapping.resetMapping();
		minecraft.options.save();
		ConfigManager.save();
	}

	public static List<Module> pvpModules() {
		return Modules.all().stream().filter(Module::isPvp).filter(m -> m != Modules.BETTER_TOTEM || !Modules.AUTO_TOTEM.get()).toList();
	}
}
