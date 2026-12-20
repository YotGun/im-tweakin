package dev.yotgun.imtweakin.neoforge.client;

import dev.yotgun.imtweakin.ImTweakin;
import dev.yotgun.imtweakin.client.ImTweakinClient;
import dev.yotgun.imtweakin.client.config.CheatAccess;
import dev.yotgun.imtweakin.client.feature.inventory.TooltipPreviews;
import dev.yotgun.imtweakin.client.gui.menu.TweakinScreen;
import dev.yotgun.imtweakin.client.hud.HudManager;
import dev.yotgun.imtweakin.network.CheatPermissionsPayload;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterClientTooltipComponentFactoriesEvent;
import net.neoforged.neoforge.client.event.RegisterHudLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.client.gui.VanillaHudLayers;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;

/**
 * NeoForge client entrypoint: starts the shared client and registers what NeoForge registers through events. Mods are
 * built on worker threads, so the constructor only adds listeners; the client starts on the main thread while the
 * options load, the same point Fabric runs its client entrypoint (before the key bindings are read from disk).
 */
@Mod(value = ImTweakin.MOD_ID, dist = Dist.CLIENT)
public final class ImTweakinNeoForgeClient {
	private static boolean started;

	public ImTweakinNeoForgeClient(final IEventBus modBus, final ModContainer container) {
		modBus.addListener(RegisterKeyMappingsEvent.class, ImTweakinNeoForgeClient::keys);
		modBus.addListener(RegisterClientPayloadHandlersEvent.class,
			event -> event.register(CheatPermissionsPayload.TYPE, (payload, context) -> CheatAccess.receive((LocalPlayer) context.player(), payload)));
		modBus.addListener(RegisterClientTooltipComponentFactoriesEvent.class, event -> {
			event.register(TooltipPreviews.ContainerTooltip.class, TooltipPreviews::create);
			event.register(TooltipPreviews.MapTooltip.class, TooltipPreviews::create);
		});
		modBus.addListener(RegisterHudLayersEvent.class, ImTweakinNeoForgeClient::hud);
		modBus.addListener(ModelEvent.ModifyBakingResult.class,
			event -> NeoForgeTweakedBlockModel.wrap(event.getBakingResult().blockStateModels(), event.getMaterialBaker()));
		container.registerExtensionPoint(IConfigScreenFactory.class, (IConfigScreenFactory) (mod, parent) -> new TweakinScreen(parent));
	}

	private static void keys(final RegisterKeyMappingsEvent event) {
		if (!started) {
			started = true;
			ImTweakinClient.init();
		}
		NeoForgeClientPlatform.CATEGORIES.forEach(event::registerCategory);
		NeoForgeClientPlatform.KEYS.forEach(event::register);
	}

	private static void hud(final RegisterHudLayersEvent event) {
		// Below the chat, so chat, titles and the tab list stay on top, like the rest of the vanilla HUD.
		event.registerBelow(VanillaHudLayers.CHAT, HudManager.ID, HudManager::extract);
		// The vanilla effect icons, hidden when the Potion HUD replaces them.
		event.wrapLayer(VanillaHudLayers.EFFECTS, original -> {
			HudManager.vanillaEffects(original::render);
			return graphics -> HudManager.extractVanillaEffects(graphics, original::render);
		});
		// The vanilla boss bars, scaled by the Boss Bars module.
		event.wrapLayer(VanillaHudLayers.BOSS_OVERLAY, original -> graphics -> HudManager.extractBossBars(graphics, original::render));
	}
}
