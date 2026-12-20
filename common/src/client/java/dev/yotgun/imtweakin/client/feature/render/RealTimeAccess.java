package dev.yotgun.imtweakin.client.feature.render;

/** Shared bypass flag so ClockHud and in-world clock items always read real server time even when Time Changer is on. */
public final class RealTimeAccess {
	private static final ThreadLocal<Integer> DEPTH = ThreadLocal.withInitial(() -> 0);

	private RealTimeAccess() {
	}

	public static void enter() {
		DEPTH.set(DEPTH.get() + 1);
	}

	public static void exit() {
		int depth = DEPTH.get();
		if (depth > 0) {
			DEPTH.set(depth - 1);
		}
	}

	public static boolean isReadingRealTime() {
		return DEPTH.get() > 0;
	}
}
