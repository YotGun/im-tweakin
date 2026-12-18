package dev.yotgun.imtweakin.client.feature.render;

/** Shared bypass flag so ClockHud and in-world clock items always read real server time even when Time Changer is on. */
public final class RealTimeAccess {
	private static int depth;

	private RealTimeAccess() {
	}

	public static void enter() {
		depth++;
	}

	public static void exit() {
		if (depth > 0) {
			depth--;
		}
	}

	public static boolean isReadingRealTime() {
		return depth > 0;
	}
}
