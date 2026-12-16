package dev.yotgun.imtweakin.client.compat;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import dev.yotgun.imtweakin.client.gui.MainScreen;

/**
 * Adds the config button to Mod Menu's mod list. Only loaded by Mod Menu itself (through the "modmenu"
 * entrypoint), so the mod works fine without Mod Menu installed.
 */
public final class ModMenuIntegration implements ModMenuApi {
	@Override
	public ConfigScreenFactory<?> getModConfigScreenFactory() {
		return MainScreen::new;
	}
}
