package dev.yotgun.imtweakin.server;

import dev.yotgun.imtweakin.network.AbilityRequest;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Abilities;
import net.minecraft.world.item.Items;

/** Server thread only. Requests expire with the exact player, including on respawn. */
public final class GameplayGrants {
	private static final Map<ServerPlayer, AbilityRequest> requests = new IdentityHashMap<>();
	private static final Map<ServerPlayer, Boolean> ownedFlight = new IdentityHashMap<>();

	private GameplayGrants() {}

	public static void request(final ServerPlayer player, final AbilityRequest request) {
		if (request.flight() || request.noFall()) {
			requests.put(player, request);
		} else {
			requests.remove(player);
		}
		refresh(player);
	}

	public static void tick(final MinecraftServer server) {
		requests.keySet().removeIf(player -> player.isRemoved());
		ownedFlight.keySet().removeIf(player -> player.isRemoved());
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			refresh(player);
		}
	}

	public static void disconnected(final ServerPlayer player) {
		requests.remove(player);
		release(player, false);
	}

	public static void stopping(final MinecraftServer server) {
		requests.clear();
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			release(player, false);
		}
		ownedFlight.clear();
	}

	public static boolean allowDamage(final LivingEntity entity, final DamageSource source) {
		if (!(entity instanceof ServerPlayer player) || !source.is(DamageTypes.FALL)) {
			return true;
		}
		AbilityRequest request = requests.get(player);
		return request == null || !request.noFall() || !permitted(player, "no_fall") || player.isFallFlying()
			|| request.allowMace() && player.getMainHandItem().is(Items.MACE);
	}

	private static boolean permitted(ServerPlayer player, String id) {
		return player.isAlive() && (CheatPermissions.isAllowed(id)
			|| player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER));
	}

	static void refresh(ServerPlayer player) {
		AbilityRequest request = requests.get(player);
		if (request == null || !request.flight() || !permitted(player, "flight") || player.isCreative() || player.isSpectator()) {
			release(player, true);
		} else if (!player.getAbilities().mayfly) {
			ownedFlight.put(player, true);
			player.getAbilities().mayfly = true;
			player.onUpdateAbilities();
		}
	}

	private static void release(ServerPlayer player, boolean notify) {
		if (ownedFlight.remove(player) != null && !player.isCreative() && !player.isSpectator()) {
			player.getAbilities().mayfly = false;
			player.getAbilities().flying = false;
			if (notify) {
				player.onUpdateAbilities();
			}
		}
	}

	/** Vanilla exempts everyone with mayfly. Only narrow that exemption for our temporary grant. */
	public static boolean walkingWithFlight(ServerPlayer player) {
		return ownedFlight.containsKey(player) && !player.getAbilities().flying && !player.isCreative() && !player.isSpectator();
	}

	public static Abilities.Packed forSave(ServerPlayer player, Abilities.Packed value) {
		if (!ownedFlight.containsKey(player) || player.isCreative() || player.isSpectator()) {
			return value;
		}
		return new Abilities.Packed(value.invulnerable(), false, false, value.instabuild(), value.mayBuild(),
			value.flyingSpeed(), value.walkingSpeed());
	}
}
