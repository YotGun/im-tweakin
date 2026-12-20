package dev.yotgun.imtweakin.client.gui.ui;

/** Scoped to GUI extraction. Deferred item atlas draws retain their own copy of the opacity. */
public final class MenuFade implements AutoCloseable {
	private static final ThreadLocal<Float> OPACITY = ThreadLocal.withInitial(() -> 1F);
	private final float previous;

	public MenuFade(float opacity) {
		previous = OPACITY.get();
		OPACITY.set(previous * Math.clamp(opacity, 0F, 1F));
	}

	public static float opacity() {
		return OPACITY.get();
	}

	public static int color(int color) {
		float alpha = opacity();
		return alpha == 1F ? color : Theme.fade(color, alpha);
	}

	@Override
	public void close() {
		OPACITY.set(previous);
	}

	public interface ItemOpacity {
		float imtweakin$opacity();
	}
}
