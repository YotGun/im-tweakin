package dev.yotgun.imtweakin;

import java.util.List;

/**
 * The ids of the modules in the Cheats category. They only work in a world with cheats on (or for an operator),
 * or when the server approves them with {@code /tweakin enable}. The server uses this list for its commands, since
 * the modules themselves live in the client source set; the client checks at start-up that it matches.
 */
public final class CheatModules {
	public static final List<String> IDS = List.of(
		"flight",
		"boat_fly",
		"xray",
		"block_highlights",
		"entity_outlines",
		"air_place",
		"no_click_cooldown",
		"scaffold",
		"no_fall"
	);

	private CheatModules() {
	}
}
