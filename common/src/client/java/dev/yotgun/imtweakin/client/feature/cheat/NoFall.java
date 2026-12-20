package dev.yotgun.imtweakin.client.feature.cheat;

import dev.yotgun.imtweakin.client.config.Modules;

/** The server checks permission and damage type at the moment of damage. */
public final class NoFall {
	private NoFall() {}

	static boolean requested() {
		return Modules.NO_FALL.enabled();
	}
}
