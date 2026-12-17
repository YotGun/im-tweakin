package dev.yotgun.imtweakin.client.feature.misc;

import dev.yotgun.imtweakin.client.config.Modules;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;

/**
 * Name Protect: swaps your own name, and optionally every other player's name, for something else wherever the game
 * draws text. Only text drawn on the client's own thread is changed, so nothing sent to the server or saved changes.
 */
public final class NameProtect {
	private record Swap(String from, String to) {
	}

	private static volatile Swap[] swaps = new Swap[0];
	/** Each other player keeps the same number for the whole session, so "Player 3" stays the same person. */
	private static final Map<UUID, Integer> ALIASES = new HashMap<>();
	private static int lastHash;

	private NameProtect() {
	}

	public static void tick(final Minecraft minecraft) {
		if (!Modules.NAME_PROTECT.enabled()) {
			swaps = new Swap[0];
			lastHash = 0;
			return;
		}

		List<Swap> list = new ArrayList<>();
		String own = minecraft.getUser().getName();
		if (Modules.NAME_PROTECT_OWN.get() && !own.isEmpty()) {
			list.add(new Swap(own, Modules.NAME_PROTECT_OWN_NAME.get()));
		}

		ClientPacketListener connection = minecraft.getConnection();
		if (Modules.NAME_PROTECT_OTHERS.get() && connection != null) {
			for (PlayerInfo info : connection.getOnlinePlayers()) {
				String name = info.getProfile().name();
				// Very short names would replace bits of ordinary words.
				if (name.length() < 3 || name.equals(own)) {
					continue;
				}

				int number = ALIASES.computeIfAbsent(info.getProfile().id(), id -> ALIASES.size() + 1);
				list.add(new Swap(name, Modules.NAME_PROTECT_OTHERS_NAME.get() + number));
			}
		}

		int hash = list.hashCode();
		if (hash != lastHash) {
			lastHash = hash;
			// Longest first, so "Steve2" is swapped before "Steve".
			list.sort(Comparator.comparingInt((Swap swap) -> swap.from().length()).reversed());
			swaps = list.toArray(Swap[]::new);
		}
	}

	public static String apply(final String text) {
		Swap[] current = swaps;
		if (current.length == 0 || text.length() < 3 || !Minecraft.getInstance().isSameThread()) {
			return text;
		}

		String result = text;
		for (Swap swap : current) {
			if (result.contains(swap.from())) {
				result = result.replace(swap.from(), swap.to());
			}
		}

		return result;
	}
}
