package dev.yotgun.imtweakin.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.yotgun.imtweakin.ImTweakin;
import dev.yotgun.imtweakin.client.config.ConfigManager;
import dev.yotgun.imtweakin.client.config.DataStore;
import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.feature.AutoReplant;
import dev.yotgun.imtweakin.client.feature.AutoTotem;
import dev.yotgun.imtweakin.client.feature.Autoclicker;
import dev.yotgun.imtweakin.client.feature.CameraControl;
import dev.yotgun.imtweakin.client.feature.CombatTracker;
import dev.yotgun.imtweakin.client.feature.DurabilityWarning;
import dev.yotgun.imtweakin.client.feature.HitColor;
import dev.yotgun.imtweakin.client.feature.TpsTracker;
import dev.yotgun.imtweakin.client.feature.VillagerRefresh;
import dev.yotgun.imtweakin.client.feature.WorldOverlays;
import dev.yotgun.imtweakin.client.feature.inventory.ClickPacer;
import dev.yotgun.imtweakin.client.feature.inventory.HotbarSwap;
import dev.yotgun.imtweakin.client.feature.misc.Automation;
import dev.yotgun.imtweakin.client.feature.misc.Breadcrumbs;
import dev.yotgun.imtweakin.client.feature.misc.NameProtect;
import dev.yotgun.imtweakin.client.feature.seedmap.SeedMaps;
import dev.yotgun.imtweakin.client.feature.inventory.InventoryScreens;
import dev.yotgun.imtweakin.client.feature.inventory.InventorySort;
import dev.yotgun.imtweakin.client.feature.inventory.SlotLocks;
import dev.yotgun.imtweakin.client.feature.inventory.TooltipExtras;
import dev.yotgun.imtweakin.client.feature.inventory.TooltipPreviews;
import dev.yotgun.imtweakin.client.feature.survival.AutoReconnect;
import dev.yotgun.imtweakin.client.feature.survival.DeathCoords;
import dev.yotgun.imtweakin.client.feature.survival.SprintToggle;
import dev.yotgun.imtweakin.client.feature.survival.SurvivalOverlays;
import dev.yotgun.imtweakin.client.feature.survival.UnfocusedSound;
import dev.yotgun.imtweakin.client.feature.survival.Waypoints;
import dev.yotgun.imtweakin.client.feature.inventory.recipes.RecipeIndex;
import dev.yotgun.imtweakin.client.feature.world.OreLight;
import dev.yotgun.imtweakin.client.feature.world.ResourceWatcher;
import dev.yotgun.imtweakin.client.feature.world.TweakedBlockModel;
import dev.yotgun.imtweakin.client.gui.EntryPoints;
import dev.yotgun.imtweakin.client.gui.SeedMapScreen;
import dev.yotgun.imtweakin.client.gui.menu.TweakinScreen;
import dev.yotgun.imtweakin.client.hud.element.SpeedHud;
import dev.yotgun.imtweakin.client.hud.HudManager;
import dev.yotgun.imtweakin.client.hud.element.PotionHud;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.ClientTooltipComponentCallback;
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
	private static KeyMapping hotbarSwapKey;
	private static KeyMapping waypointAddKey;
	private static KeyMapping waypointsKey;
	private static KeyMapping clearBreadcrumbsKey;

	@Override
	public void onInitializeClient() {
		Modules.init();
		ConfigManager.load();
		DataStore.load();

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

		// Unbound by default: it rearranges the inventory, so it should only happen when asked for.
		hotbarSwapKey = KeyMappingHelper.registerKeyMapping(
			new KeyMapping("key.imtweakin.hotbar_swap", InputConstants.UNKNOWN.getValue(), KEY_CATEGORY)
		);
		// Sort and lock only act inside inventory screens, where vanilla doesn't use R or K.
		InventoryScreens.init(
			KeyMappingHelper.registerKeyMapping(new KeyMapping("key.imtweakin.sort", InputConstants.KEY_R, KEY_CATEGORY)),
			KeyMappingHelper.registerKeyMapping(new KeyMapping("key.imtweakin.lock_slot", InputConstants.KEY_K, KEY_CATEGORY)),
			hotbarSwapKey
		);
		// B and U are free in vanilla and the usual waypoint keys of minimap mods.
		waypointAddKey = KeyMappingHelper.registerKeyMapping(
			new KeyMapping("key.imtweakin.waypoint_add", InputConstants.KEY_B, KEY_CATEGORY)
		);
		waypointsKey = KeyMappingHelper.registerKeyMapping(
			new KeyMapping("key.imtweakin.waypoints", InputConstants.KEY_U, KEY_CATEGORY)
		);
		clearBreadcrumbsKey = KeyMappingHelper.registerKeyMapping(
			new KeyMapping("key.imtweakin.clear_breadcrumbs", InputConstants.UNKNOWN.getValue(), KEY_CATEGORY)
		);
		ItemTooltipCallback.EVENT.register(TooltipExtras::append);
		ClientTooltipComponentCallback.EVENT.register(TooltipPreviews::create);
		ClientPlayConnectionEvents.JOIN.register((handler, sender, minecraft) -> {
			InventorySort.clearCache();
			ClickPacer.clear();
		});
		ClientPlayConnectionEvents.DISCONNECT.register((handler, minecraft) -> {
			ClickPacer.clear();
			SlotLocks.clearSession();
			DataStore.flush();
			dev.yotgun.imtweakin.client.hud.element.PickupHud.clear();
			RecipeIndex.clear();
		});

		net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents.CLIENT_STOPPING.register(minecraft -> DataStore.shutdown());

		AutoReconnect.init();
		HudManager.init();
		EntryPoints.init();
		SeedMaps.init();
		TweakedBlockModel.register();
		OreLight.register();

		ClientTickEvents.END_CLIENT_TICK.register(minecraft -> {
			while (openMenuKey.consumeClick()) {
				if (minecraft.gui.screen() == null) {
					minecraft.gui.setScreen(new TweakinScreen(null));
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

			while (hotbarSwapKey.consumeClick()) {
				HotbarSwap.swap(minecraft);
			}

			while (waypointAddKey.consumeClick()) {
				Waypoints.addHere(minecraft);
			}

			while (waypointsKey.consumeClick()) {
				if (minecraft.gui.screen() == null && Modules.WAYPOINTS.enabled()) {
					minecraft.gui.setScreen(TweakinScreen.forModule(null, Modules.WAYPOINTS));
				}
			}

			while (clearBreadcrumbsKey.consumeClick()) {
				if (Modules.BREADCRUMBS.enabled()) {
					Breadcrumbs.clear();
				}
			}

			CameraControl.tick(minecraft);
			SpeedHud.tick(minecraft);
			WorldOverlays.tick(minecraft);

			HitColor.tick(minecraft);
			CombatTracker.tick(minecraft);
			TpsTracker.tick(minecraft);
			DurabilityWarning.tick(minecraft);
			PotionHud.tick(minecraft);
			AutoReplant.tick(minecraft);
			VillagerRefresh.tick(minecraft);
			Autoclicker.tick(minecraft);
			DeathCoords.tick(minecraft);
			SlotLocks.tick(minecraft);
			DataStore.tick();
			ClickPacer.tick(minecraft);
			SprintToggle.tick(minecraft);
			UnfocusedSound.tick(minecraft);
			AutoReconnect.tick(minecraft);
			SurvivalOverlays.tick(minecraft);
			NameProtect.tick(minecraft);
			Breadcrumbs.tick(minecraft);
			Automation.tick(minecraft);
			AutoTotem.tick(minecraft);
			ResourceWatcher.tick(minecraft);
		});
	}
}
