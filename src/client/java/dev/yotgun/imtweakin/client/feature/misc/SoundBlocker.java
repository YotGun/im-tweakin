package dev.yotgun.imtweakin.client.feature.misc;

import dev.yotgun.imtweakin.client.config.Modules;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * Sound Blocker: sounds picked from the list of every sound the game knows (resource pack sounds included) are
 * never played. Older configs typed the list by hand, so an entry without a namespace (like "entity.enderman")
 * still blocks every sound whose id contains it.
 */
public final class SoundBlocker {
	private static String parsedFrom = "";
	private static Set<Identifier> exact = Set.of();
	private static String[] partial = new String[0];

	private SoundBlocker() {
	}

	public static boolean blocks(final SoundInstance instance) {
		if (!Modules.SOUND_BLOCKER.enabled()) {
			return false;
		}

		String list = Modules.SOUND_BLOCKER_SOUNDS.get();
		if (!list.equals(parsedFrom)) {
			parse(list);
		}

		Identifier id = instance.getIdentifier();
		if (exact.contains(id)) {
			return true;
		}

		if (partial.length > 0) {
			String text = id.toString();
			for (String entry : partial) {
				if (text.contains(entry)) {
					return true;
				}
			}
		}

		return false;
	}

	private static void parse(final String list) {
		parsedFrom = list;
		Set<Identifier> ids = new HashSet<>();
		List<String> parts = new ArrayList<>();
		for (String entry : Modules.SOUND_BLOCKER_SOUNDS.picked()) {
			String lower = entry.toLowerCase(Locale.ROOT);
			Identifier id = lower.contains(":") ? Identifier.tryParse(lower) : null;
			if (id != null) {
				ids.add(id);
			} else {
				parts.add(lower);
			}
		}

		exact = ids;
		partial = parts.toArray(String[]::new);
	}

	/** Every sound event the game has loaded, sorted by id. */
	public static List<String> soundChoices() {
		List<String> ids = new ArrayList<>();
		for (Identifier id : Minecraft.getInstance().getSoundManager().getAvailableSounds()) {
			ids.add(id.toString());
		}

		ids.sort(null);
		return ids;
	}

	/** "minecraft:entity.enderman.scream" → "entity.enderman.scream"; other namespaces are kept. */
	public static Component soundName(final String id) {
		return Component.literal(id.startsWith("minecraft:") ? id.substring("minecraft:".length()) : id);
	}
}
