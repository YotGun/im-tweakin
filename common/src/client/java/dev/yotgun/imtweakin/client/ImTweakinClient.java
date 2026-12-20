package dev.yotgun.imtweakin.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.yotgun.imtweakin.ImTweakin;
import dev.yotgun.imtweakin.client.config.CheatAccess;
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
import dev.yotgun.imtweakin.client.feature.survival.AutoReconnect;
import dev.yotgun.imtweakin.client.feature.survival.DeathCoords;
import dev.yotgun.imtweakin.client.feature.survival.MusicTracker;
import dev.yotgun.imtweakin.client.feature.survival.RadiusOverlays;
import dev.yotgun.imtweakin.client.feature.survival.ScreenshotManager;
import dev.yotgun.imtweakin.client.feature.survival.SprintToggle;
import dev.yotgun.imtweakin.client.feature.survival.SurvivalOverlays;
import dev.yotgun.imtweakin.client.feature.survival.UnfocusedSound;
import dev.yotgun.imtweakin.client.feature.survival.Waypoints;
import dev.yotgun.imtweakin.client.feature.inventory.recipes.RecipeIndex;
import dev.yotgun.imtweakin.client.feature.render.MotionBlur;
import dev.yotgun.imtweakin.client.feature.world.DynamicLighting;
import dev.yotgun.imtweakin.client.feature.world.OreLight;
import dev.yotgun.imtweakin.client.feature.world.ResourceWatcher;
import dev.yotgun.imtweakin.client.gui.EntryPoints;
import dev.yotgun.imtweakin.client.gui.ScreenshotManagerScreen;
import dev.yotgun.imtweakin.client.gui.SeedMapScreen;
import dev.yotgun.imtweakin.client.gui.menu.TweakinScreen;
import dev.yotgun.imtweakin.client.hud.element.SpeedHud;
import dev.yotgun.imtweakin.client.hud.HudManager;
import dev.yotgun.imtweakin.client.hud.element.PotionHud;
import dev.yotgun.imtweakin.client.feature.cheat.BlockHighlights;
import dev.yotgun.imtweakin.client.feature.cheat.Flight;
import dev.yotgun.imtweakin.client.feature.cheat.MovementPackets;
import dev.yotgun.imtweakin.client.feature.cheat.Scaffold;
import dev.yotgun.imtweakin.client.feature.cheat.Xray;
import dev.yotgun.imtweakin.client.platform.ClientPlatform;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import dev.yotgun.imtweakin.client.config.Module;
import dev.yotgun.imtweakin.client.feature.world.Continuity;
import java.util.List;
import java.util.ArrayList;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/**
 * Starts the client half. The loader glue (Fabric's client entrypoint, or NeoForge's client mod class) calls
 * {@link #init()} once while the game starts, before the options file is read, then registers what only it can:
 * HUD layers, block models, tooltip images, packets and the config screen.
 */
public final class ImTweakinClient {
	/** Our section in Options → Controls → Key Binds. */
	public static final KeyMapping.Category KEY_CATEGORY = ClientPlatform.INSTANCE.keyCategory(Identifier.fromNamespaceAndPath(ImTweakin.MOD_ID, "main"));

	private static KeyMapping openMenuKey;
	private static KeyMapping autoclickerKey;
	private static KeyMapping villagerRefreshKey;
	private static KeyMapping seedMapKey;
	private static KeyMapping hotbarSwapKey;
	private static KeyMapping waypointAddKey;
	private static KeyMapping waypointsKey;
	private static KeyMapping clearBreadcrumbsKey;
	private static KeyMapping xrayKey;
	private static KeyMapping radiusAnchorKey;
	private static KeyMapping musicMuteKey;
	private static KeyMapping musicSkipKey;
	private static KeyMapping screenshotsKey;
	private record Shortcut(Module module, KeyMapping key) {}
	private static final List<Shortcut> shortcuts = new ArrayList<>();
	private static boolean keysMigrated;

	private static boolean consumeOnce(final KeyMapping key) {
		if (!key.consumeClick()) {
			return false;
		}
		while (key.consumeClick()) {
			// Coalesce repeats within the same tick.
		}
		return true;
	}

	private static void handleShortcuts(Minecraft client) {
		for (Shortcut shortcut : shortcuts) {
			var key = shortcut.key();
			if (!key.consumeClick()) {
				continue;
			}
			while (key.consumeClick()) {
				// Coalesce repeats within the same tick.
			}
			var module = shortcut.module();
			if (client.player == null || client.gui.screen() != null || module.locked() || key.isUnbound()) {
				continue;
			}
			if (!module.hasToggle()) {
				client.gui.setScreen(TweakinScreen.forModule(null, module));
				continue;
			}
			if (module == Modules.CONNECTED_TEXTURES && Continuity.loaded()
				&& !Continuity.controllable()) {
				continue;
			}
			module.setEnabled(!module.switchedOn());
			ConfigManager.save();
			showToggle(client, module);
		}
	}

	/** The one message every module toggle shows above the hotbar, e.g. "Flight: ON". */
	public static void showToggle(final Minecraft minecraft, final Module module) {
		minecraft.gui.hud.setOverlayMessage(Component.translatable("imtweakin.module.changed",
			module.displayName(), module.enabled() ? CommonComponents.OPTION_ON : CommonComponents.OPTION_OFF), false);
	}

	private ImTweakinClient() {
	}

	public static void init() {
		Modules.init();
		ConfigManager.load();
		CheatAccess.init();
		DataStore.load();

		openMenuKey = ClientPlatform.INSTANCE.registerKey(
			new KeyMapping("key.imtweakin.open_menu", InputConstants.KEY_RSHIFT, KEY_CATEGORY)
		);
		// The menu key is the only default (Right Shift). Every other key starts unbound so nothing conflicts
		// with vanilla or other mods; the player picks their own.
		// The menu stays reachable from the title and pause screens (and Mod Menu).
		autoclickerKey = ClientPlatform.INSTANCE.registerKey(
			new KeyMapping("key.imtweakin.autoclicker", InputConstants.UNKNOWN.getValue(), KEY_CATEGORY)
		);
		villagerRefreshKey = ClientPlatform.INSTANCE.registerKey(
			new KeyMapping("key.imtweakin.villager_refresh", InputConstants.UNKNOWN.getValue(), KEY_CATEGORY)
		);

		CameraControl.setKeys(
			ClientPlatform.INSTANCE.registerKey(new KeyMapping("key.imtweakin.zoom", InputConstants.UNKNOWN.getValue(), KEY_CATEGORY)),
			ClientPlatform.INSTANCE.registerKey(new KeyMapping("key.imtweakin.freelook", InputConstants.UNKNOWN.getValue(), KEY_CATEGORY)),
			ClientPlatform.INSTANCE.registerKey(new KeyMapping("key.imtweakin.freecam", InputConstants.UNKNOWN.getValue(), KEY_CATEGORY))
		);
		seedMapKey = ClientPlatform.INSTANCE.registerKey(
			new KeyMapping("key.imtweakin.seed_map", InputConstants.UNKNOWN.getValue(), KEY_CATEGORY)
		);

		hotbarSwapKey = ClientPlatform.INSTANCE.registerKey(
			new KeyMapping("key.imtweakin.hotbar_swap", InputConstants.UNKNOWN.getValue(), KEY_CATEGORY)
		);
		InventoryScreens.init(
			ClientPlatform.INSTANCE.registerKey(new KeyMapping("key.imtweakin.sort", InputConstants.UNKNOWN.getValue(), KEY_CATEGORY)),
			ClientPlatform.INSTANCE.registerKey(new KeyMapping("key.imtweakin.lock_slot", InputConstants.UNKNOWN.getValue(), KEY_CATEGORY)),
			hotbarSwapKey,
			ClientPlatform.INSTANCE.registerKey(new KeyMapping("key.imtweakin.recipes", InputConstants.UNKNOWN.getValue(), KEY_CATEGORY))
		);
		waypointAddKey = ClientPlatform.INSTANCE.registerKey(
			new KeyMapping("key.imtweakin.waypoint_add", InputConstants.UNKNOWN.getValue(), KEY_CATEGORY)
		);
		waypointsKey = ClientPlatform.INSTANCE.registerKey(
			new KeyMapping("key.imtweakin.waypoints", InputConstants.UNKNOWN.getValue(), KEY_CATEGORY)
		);
		clearBreadcrumbsKey = ClientPlatform.INSTANCE.registerKey(
			new KeyMapping("key.imtweakin.clear_breadcrumbs", InputConstants.UNKNOWN.getValue(), KEY_CATEGORY)
		);
		xrayKey = ClientPlatform.INSTANCE.registerKey(
			new KeyMapping("key.imtweakin.xray", InputConstants.UNKNOWN.getValue(), KEY_CATEGORY)
		);
		radiusAnchorKey = ClientPlatform.INSTANCE.registerKey(
			new KeyMapping("key.imtweakin.radius_anchor", InputConstants.UNKNOWN.getValue(), KEY_CATEGORY)
		);
		musicMuteKey = ClientPlatform.INSTANCE.registerKey(
			new KeyMapping("key.imtweakin.music_mute", InputConstants.UNKNOWN.getValue(), KEY_CATEGORY)
		);
		musicSkipKey = ClientPlatform.INSTANCE.registerKey(
			new KeyMapping("key.imtweakin.music_skip", InputConstants.UNKNOWN.getValue(), KEY_CATEGORY)
		);
		screenshotsKey = ClientPlatform.INSTANCE.registerKey(
			new KeyMapping("key.imtweakin.screenshots", InputConstants.UNKNOWN.getValue(), KEY_CATEGORY)
		);
		for (var module : Modules.all()) {
			// One key per module: modules whose own key starts, stops or uses them get no extra toggle key.
			if (!module.hasOwnKey()) {
				var key = new KeyMapping(module.shortcut(), InputConstants.UNKNOWN.getValue(), KEY_CATEGORY);
				shortcuts.add(new Shortcut(module, ClientPlatform.INSTANCE.registerKey(key)));
			}
		}
		ClientPlatform.INSTANCE.onTooltip(TooltipExtras::append);
		ClientPlatform.INSTANCE.onJoin((handler, minecraft) -> MovementPackets.reset());
		ClientPlatform.INSTANCE.onJoin((handler, minecraft) -> {
			InventorySort.clearCache();
			DataStore.worldKey(minecraft);
			ClickPacer.clear();
		});
		ClientPlatform.INSTANCE.onDisconnect((handler, minecraft) -> {
			ClickPacer.clear();
			MovementPackets.reset();
			SlotLocks.clearSession();
			DataStore.disconnect();
			SeedMapScreen.clearSession();
			BlockHighlights.reset();
			HudManager.bossCount(0);
			TpsTracker.clear();
			dev.yotgun.imtweakin.client.hud.element.TargetInfoHud.clear();
			dev.yotgun.imtweakin.client.feature.survival.PlacementGhost.clear();
			dev.yotgun.imtweakin.client.feature.inventory.EnderChestCache.clear();
			dev.yotgun.imtweakin.client.feature.inventory.recipes.RecipeLookup.clear();
			Waypoints.invalidate();
			NameProtect.clear();
			dev.yotgun.imtweakin.client.hud.element.PickupHud.clear();
			RadiusOverlays.clear();
			MusicTracker.clear();
			DynamicLighting.clear();
			MotionBlur.reset();
			RecipeIndex.clear();
		});

		ClientPlatform.INSTANCE.onStopping(minecraft -> {
			ConfigManager.shutdown();
			DataStore.shutdown();
		});

		AutoReconnect.init();
		EntryPoints.init();
		SeedMaps.init();
		OreLight.register();
		BlockHighlights.register();

		ClientPlatform.INSTANCE.onTickEnd(minecraft -> {
			if (!keysMigrated) {
				keysMigrated = true;
				dev.yotgun.imtweakin.client.config.KeyMigration.run(minecraft);
			}

			if (consumeOnce(openMenuKey) && minecraft.gui.screen() == null) {
				minecraft.gui.setScreen(new TweakinScreen(null));
			}

			if (consumeOnce(autoclickerKey) && minecraft.player != null && minecraft.gui.screen() == null) {
				Autoclicker.toggle(minecraft);
			}

			if (consumeOnce(villagerRefreshKey) && minecraft.player != null && minecraft.gui.screen() == null) {
				VillagerRefresh.toggle(minecraft);
			}

			if (consumeOnce(seedMapKey) && minecraft.gui.screen() == null) {
				minecraft.gui.setScreen(new SeedMapScreen(null));
			}

			if (consumeOnce(hotbarSwapKey) && minecraft.player != null && minecraft.gui.screen() == null) {
				HotbarSwap.swap(minecraft);
			}

			if (consumeOnce(waypointAddKey) && minecraft.player != null && minecraft.gui.screen() == null) {
				Waypoints.addHere(minecraft);
			}

			if (consumeOnce(waypointsKey) && minecraft.gui.screen() == null && Modules.WAYPOINTS.enabled()) {
				minecraft.gui.setScreen(TweakinScreen.forModule(null, Modules.WAYPOINTS));
			}

			if (consumeOnce(clearBreadcrumbsKey) && minecraft.player != null && minecraft.gui.screen() == null && Modules.BREADCRUMBS.enabled()) {
				Breadcrumbs.clear();
			}

			if (consumeOnce(xrayKey) && minecraft.player != null && minecraft.gui.screen() == null) {
				Xray.toggle(minecraft);
			}

			if (consumeOnce(radiusAnchorKey) && minecraft.player != null && minecraft.gui.screen() == null && Modules.RADIUS_OVERLAYS.enabled()) {
				RadiusOverlays.toggleAnchor(minecraft);
			}

			if (consumeOnce(musicMuteKey) && minecraft.gui.screen() == null) {
				MusicTracker.toggleMute(minecraft);
			}

			if (consumeOnce(musicSkipKey) && minecraft.gui.screen() == null) {
				MusicTracker.skipTrack(minecraft);
			}

			if (consumeOnce(screenshotsKey) && minecraft.gui.screen() == null) {
				ScreenshotManager.open(minecraft, null, null);
			}

			handleShortcuts(minecraft);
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
			ConfigManager.tick();
			ClickPacer.tick(minecraft);
			SprintToggle.tick(minecraft);
			UnfocusedSound.tick(minecraft);
			AutoReconnect.tick(minecraft);
			SurvivalOverlays.tick(minecraft);
			RadiusOverlays.tick(minecraft);
			MusicTracker.tick(minecraft);
			DynamicLighting.tick(minecraft);
			ScreenshotManagerScreen.processReleases();
			NameProtect.tick(minecraft);
			Breadcrumbs.tick(minecraft);
			Automation.tick(minecraft);
			AutoTotem.tick(minecraft);
			Flight.tick(minecraft);
			Scaffold.tick(minecraft);
			BlockHighlights.tick(minecraft);
			ResourceWatcher.tick(minecraft);
		});
	}
}
