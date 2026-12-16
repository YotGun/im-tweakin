package dev.yotgun.imtweakin.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.yotgun.imtweakin.ImTweakin;
import dev.yotgun.imtweakin.client.config.ConfigManager;
import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.feature.AutoReplant;
import dev.yotgun.imtweakin.client.feature.Autoclicker;
import dev.yotgun.imtweakin.client.feature.CameraControl;
import dev.yotgun.imtweakin.client.feature.CombatTracker;
import dev.yotgun.imtweakin.client.feature.DurabilityWarning;
import dev.yotgun.imtweakin.client.feature.HealthIndicators;
import dev.yotgun.imtweakin.client.feature.HitColor;
import dev.yotgun.imtweakin.client.feature.TpsTracker;
import dev.yotgun.imtweakin.client.feature.VillagerRefresh;
import dev.yotgun.imtweakin.client.feature.WorldOverlays;
import dev.yotgun.imtweakin.client.gui.SeedMapScreen;
import dev.yotgun.imtweakin.client.hud.element.SpeedHud;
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
	private static KeyMapping autoclickerKey;
	private static KeyMapping villagerRefreshKey;
	private static KeyMapping seedMapKey;

	@Override
	public void onInitializeClient() {
		Modules.init();
		ConfigManager.load();

		openMenuKey = KeyMappingHelper.registerKeyMapping(
			new KeyMapping("key.imtweakin.open_menu", InputConstants.KEY_RSHIFT, KEY_CATEGORY)
		);
		// Unbound by default: these start automation, so they should never be pressed by accident.
		autoclickerKey = KeyMappingHelper.registerKeyMapping(
			new KeyMapping("key.imtweakin.autoclicker", InputConstants.UNKNOWN.getValue(), KEY_CATEGORY)
		);
		villagerRefreshKey = KeyMappingHelper.registerKeyMapping(
			new KeyMapping("key.imtweakin.villager_refresh", InputConstants.UNKNOWN.getValue(), KEY_CATEGORY)
		);

		// The usual keys of other zoom/freelook/freecam mods. Vanilla only uses C with the creative hotbar keys.
		CameraControl.setKeys(
			KeyMappingHelper.registerKeyMapping(new KeyMapping("key.imtweakin.zoom", InputConstants.KEY_C, KEY_CATEGORY)),
			KeyMappingHelper.registerKeyMapping(new KeyMapping("key.imtweakin.freelook", InputConstants.KEY_LALT, KEY_CATEGORY)),
			KeyMappingHelper.registerKeyMapping(new KeyMapping("key.imtweakin.freecam", InputConstants.KEY_F4, KEY_CATEGORY))
		);
		seedMapKey = KeyMappingHelper.registerKeyMapping(
			new KeyMapping("key.imtweakin.seed_map", InputConstants.UNKNOWN.getValue(), KEY_CATEGORY)
		);

		HudManager.init();

		ClientTickEvents.END_CLIENT_TICK.register(minecraft -> {
			while (openMenuKey.consumeClick()) {
				if (minecraft.gui.screen() == null) {
					minecraft.gui.setScreen(new MainScreen(null));
				}
			}

			while (autoclickerKey.consumeClick()) {
				Autoclicker.toggle(minecraft);
			}

			while (villagerRefreshKey.consumeClick()) {
				VillagerRefresh.toggle(minecraft);
			}

			while (seedMapKey.consumeClick()) {
				if (minecraft.gui.screen() == null) {
					minecraft.gui.setScreen(new SeedMapScreen(null));
				}
			}

			CameraControl.tick(minecraft);
			SpeedHud.tick(minecraft);
			WorldOverlays.tick(minecraft);

			HitColor.tick(minecraft);
			CombatTracker.tick(minecraft);
			TpsTracker.tick(minecraft);
			HealthIndicators.tick(minecraft);
			DurabilityWarning.tick(minecraft);
			PotionHud.tick(minecraft);
			AutoReplant.tick(minecraft);
			VillagerRefresh.tick(minecraft);
			Autoclicker.tick(minecraft);
		});
	}
}
