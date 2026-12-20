package dev.yotgun.imtweakin.neoforge;

import dev.yotgun.imtweakin.ImTweakin;
import dev.yotgun.imtweakin.network.AbilityRequest;
import dev.yotgun.imtweakin.network.CheatPermissionsPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * NeoForge entrypoint for both sides: wires the server half ({@link ImTweakin}) to NeoForge's events. Constructors run
 * on worker threads in parallel with other mods, so this only adds listeners.
 */
@Mod(ImTweakin.MOD_ID)
public final class ImTweakinNeoForge {
	public ImTweakinNeoForge(final IEventBus modBus) {
		modBus.addListener(RegisterPayloadHandlersEvent.class, ImTweakinNeoForge::payloads);

		IEventBus game = NeoForge.EVENT_BUS;
		game.addListener(LivingIncomingDamageEvent.class, event -> {
			if (!ImTweakin.allowDamage(event.getEntity(), event.getSource())) {
				event.setCanceled(true);
			}
		});
		game.addListener(RegisterCommandsEvent.class, event -> ImTweakin.registerCommands(event.getDispatcher()));
		game.addListener(ServerStartingEvent.class, event -> ImTweakin.serverStarting(event.getServer()));
		game.addListener(ServerTickEvent.Post.class, event -> ImTweakin.serverTick(event.getServer()));
		game.addListener(ServerStoppingEvent.class, event -> ImTweakin.serverStopping(event.getServer()));
		game.addListener(ServerStoppedEvent.class, event -> ImTweakin.serverStopped(event.getServer()));
		game.addListener(PlayerEvent.PlayerLoggedInEvent.class, event -> {
			if (event.getEntity() instanceof ServerPlayer player) {
				ImTweakin.playerJoined(player);
			}
		});
		game.addListener(PlayerEvent.PlayerLoggedOutEvent.class, event -> {
			if (event.getEntity() instanceof ServerPlayer player) {
				ImTweakin.playerLeft(player);
			}
		});
	}

	/**
	 * Both packets are optional, like on Fabric: vanilla clients can join a server with the mod and a client with the
	 * mod can join vanilla servers; the server only sends to clients that have the channel.
	 */
	private static void payloads(final RegisterPayloadHandlersEvent event) {
		event.registrar("1").optional()
			.playToServer(AbilityRequest.TYPE, AbilityRequest.CODEC, (request, context) -> {
				if (context.player() instanceof ServerPlayer player) {
					ImTweakin.abilityRequest(player, request);
				}
			})
			.playToClient(CheatPermissionsPayload.TYPE, CheatPermissionsPayload.CODEC);
	}
}
