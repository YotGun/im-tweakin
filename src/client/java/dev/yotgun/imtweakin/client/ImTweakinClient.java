package dev.yotgun.imtweakin.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.yotgun.imtweakin.ImTweakin;
import dev.yotgun.imtweakin.client.config.ConfigManager;
import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.feature.CombatTracker;
import dev.yotgun.imtweakin.client.feature.DurabilityWarning;
import dev.yotgun.imtweakin.client.feature.HealthIndicators;
import dev.yotgun.imtweakin.client.feature.HitColor;
import dev.yotgun.imtweakin.client.feature.TpsTracker;
import dev.yotgun.imtweakin.client.hud.HudManager;
import dev.yotgun.imtweakin.client.hud.element.PotionHud;
import dev.yotgun.imtweakin.client.gui.MainScreen;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;

public final class ImTweakinClient implements ClientModInitializer {
	/** Our section in Options → Controls → Key Binds. */
	public static final KeyMapping.Category KEY_CATEGORY = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(ImTweakin.MOD_ID, "main"));

	private static KeyMapping openMenuKey;

	@Override
	public void onInitializeClient() {
		Modules.init();
		ConfigManager.load();

		openMenuKey = KeyMappingHelper.registerKeyMapping(
			new KeyMapping("key.imtweakin.open_menu", InputConstants.KEY_RSHIFT, KEY_CATEGORY)
		);

		HudManager.init();

		ClientTickEvents.END_CLIENT_TICK.register(minecraft -> {
			while (openMenuKey.consumeClick()) {
				if (minecraft.gui.screen() == null) {
					minecraft.gui.setScreen(new MainScreen(null));
				}
			}

			HitColor.tick(minecraft);
			CombatTracker.tick(minecraft);
			TpsTracker.tick(minecraft);
			HealthIndicators.tick(minecraft);
			DurabilityWarning.tick(minecraft);
			PotionHud.tick(minecraft);
		});
	}
}
