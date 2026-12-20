package dev.yotgun.imtweakin.client.feature.cheat;

import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.network.AbilityRequest;
import dev.yotgun.imtweakin.client.platform.ClientPlatform;
import net.minecraft.client.player.LocalPlayer;

/** Synchronize preferences on changes only. Leave vanilla movement packets untouched. */
public final class MovementPackets {
	private static LocalPlayer owner;
	private static int last;

	private MovementPackets() {}

	public static void sync(LocalPlayer player) {
		if (owner != player) {
			reset();
			owner = player;
		}
		boolean flight = Modules.FLIGHT.enabled();
		boolean noFall = NoFall.requested();
		boolean mace = noFall && Modules.NO_FALL_MACE.get();
		int flags = (flight ? 1 : 0) | (noFall ? 2 : 0) | (mace ? 4 : 0);
		if (flags != last && ClientPlatform.INSTANCE.canSend(AbilityRequest.TYPE)) {
			ClientPlatform.INSTANCE.send(new AbilityRequest(flight, noFall, mace));
			last = flags;
		}
	}

	public static void reset() {
		owner = null;
		last = 0;
		Flight.reset();
	}
}
