package dev.yotgun.imtweakin.fabric;

import dev.yotgun.imtweakin.ImTweakin;
import dev.yotgun.imtweakin.network.AbilityRequest;
import dev.yotgun.imtweakin.network.CheatPermissionsPayload;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

/** Fabric entrypoint for both sides: wires the server half ({@link ImTweakin}) to Fabric API. */
public final class ImTweakinFabric implements ModInitializer {
	@Override
	public void onInitialize() {
		PayloadTypeRegistry.serverboundPlay().register(AbilityRequest.TYPE, AbilityRequest.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(AbilityRequest.TYPE, (request, context) -> ImTweakin.abilityRequest(context.player(), request));
		PayloadTypeRegistry.clientboundPlay().register(CheatPermissionsPayload.TYPE, CheatPermissionsPayload.CODEC);
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> ImTweakin.allowDamage(entity, source));
		CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) -> ImTweakin.registerCommands(dispatcher));
		ServerLifecycleEvents.SERVER_STARTING.register(ImTweakin::serverStarting);
		ServerTickEvents.END_SERVER_TICK.register(ImTweakin::serverTick);
		ServerLifecycleEvents.SERVER_STOPPING.register(ImTweakin::serverStopping);
		ServerLifecycleEvents.SERVER_STOPPED.register(ImTweakin::serverStopped);
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> ImTweakin.playerJoined(handler.player));
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> ImTweakin.playerLeft(handler.player));
	}
}
