package dev.yotgun.imtweakin.client.config;

import java.util.List;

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
		for (Module module : Modules.all()) {
			if (module.hasToggle()) {
				module.setEnabled(false);
			}
		}

		ConfigManager.save();
	}

	/** Turns on every module marked as PvP. Other modules are left as they are. */
	public static void applyPvp() {
		for (Module module : pvpModules()) {
			module.setEnabled(true);
		}

		ConfigManager.save();
	}

	public static List<Module> pvpModules() {
		return Modules.all().stream().filter(Module::isPvp).toList();
	}
}
