package dev.yotgun.imtweakin;

import com.mojang.brigadier.CommandDispatcher;
import dev.yotgun.imtweakin.network.AbilityRequest;
import dev.yotgun.imtweakin.server.CheatPermissions;
import dev.yotgun.imtweakin.server.GameplayGrants;
import dev.yotgun.imtweakin.server.TweakinCommands;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Shared constants and the server half of the mod. Every feature lives in the client sources; the server side
 * checks opt-in gameplay requests and decides which cheat modules players may use ({@code /tweakin}) and tells their
 * clients. The loader glue (Fabric or NeoForge) calls the methods below from its own events, in this order.
 */
public final class ImTweakin {
	public static final String MOD_ID = "imtweakin";
	public static final Logger LOGGER = LoggerFactory.getLogger("I'm Tweakin");

	private ImTweakin() {
	}

	public static void registerCommands(final CommandDispatcher<CommandSourceStack> dispatcher) {
		TweakinCommands.register(dispatcher);
	}

	public static void serverStarting(final MinecraftServer server) {
		CheatPermissions.load(server);
	}

	public static void serverTick(final MinecraftServer server) {
		GameplayGrants.tick(server);
		CheatPermissions.tick(server);
	}

	public static void serverStopping(final MinecraftServer server) {
		GameplayGrants.stopping(server);
		CheatPermissions.flush();
	}

	public static void serverStopped(final MinecraftServer server) {
		CheatPermissions.unload();
	}

	/** The player is in the world and can receive packets. */
	public static void playerJoined(final ServerPlayer player) {
		CheatPermissions.send(player);
	}

	public static void playerLeft(final ServerPlayer player) {
		GameplayGrants.disconnected(player);
	}

	public static void abilityRequest(final ServerPlayer player, final AbilityRequest request) {
		GameplayGrants.request(player, request);
	}

	/** False cancels the damage (fall damage under an approved No Fall request). */
	public static boolean allowDamage(final LivingEntity entity, final DamageSource source) {
		return GameplayGrants.allowDamage(entity, source);
	}
}
