package dev.yotgun.imtweakin.fabric.client;

import dev.yotgun.imtweakin.client.ImTweakinClient;
import dev.yotgun.imtweakin.client.config.CheatAccess;
import dev.yotgun.imtweakin.client.feature.inventory.TooltipPreviews;
import dev.yotgun.imtweakin.client.hud.HudManager;
import dev.yotgun.imtweakin.network.CheatPermissionsPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.ClientTooltipComponentCallback;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Fabric client entrypoint: starts the shared client and registers what only Fabric API can. */
public final class ImTweakinFabricClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		ClientPlayNetworking.registerGlobalReceiver(CheatPermissionsPayload.TYPE, (payload, context) -> CheatAccess.receive(context.player(), payload));
		ImTweakinClient.init();
		ClientTooltipComponentCallback.EVENT.register(TooltipPreviews::create);
		// Below the chat, so chat, titles and the tab list stay on top, like the rest of the vanilla HUD.
		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, HudManager.ID, HudManager::extract);
		HudElementRegistry.replaceElement(VanillaHudElements.MOB_EFFECTS, Effects::new);
		HudElementRegistry.replaceElement(VanillaHudElements.BOSS_BAR, BossBars::new);
		FabricTweakedBlockModel.register();
	}

	/** The vanilla effect icons, hidden when the Potion HUD replaces them. */
	private record Effects(HudElement original) implements HudElement {
		private Effects {
			HudManager.vanillaEffects(original::extractRenderState);
		}

		@Override
		public void update(final DeltaTracker deltaTracker) {
			this.original.update(deltaTracker);
		}

		@Override
		public void extractRenderState(final GuiGraphicsExtractor graphics) {
			HudManager.extractVanillaEffects(graphics, this.original::extractRenderState);
		}
	}

	/** The vanilla boss bars, scaled by the Boss Bars module. */
	private record BossBars(HudElement original) implements HudElement {
		@Override
		public void update(final DeltaTracker deltaTracker) {
			this.original.update(deltaTracker);
		}

		@Override
		public void extractRenderState(final GuiGraphicsExtractor graphics) {
			HudManager.extractBossBars(graphics, this.original::extractRenderState);
		}
	}
}
