package dev.yotgun.imtweakin.client.gui.ui;

/**
 * A number that eases towards a target over time, for hover fades, switch knobs, smooth scrolling and HUD
 * transitions. Uses nanosecond timestamps so high-refresh-rate displays (144–360Hz) never quantize frame deltas.
 * With animations turned off (General → Animations) it jumps straight to the target.
 */
public final class Anim {
	private final float speed;
	private float value;
	private float target;
	private long lastUpdateNanos = System.nanoTime();

	/** @param speed how quickly it closes the gap; about 12 feels snappy, 25 almost instant */
	public Anim(final float speed, final float initial) {
		this.speed = speed;
		this.value = initial;
		this.target = initial;
	}

	public Anim(final float speed) {
		this(speed, 0.0F);
	}

	public void target(final float target) {
		this.target = target;
	}

	public void target(final boolean on) {
		this.target = on ? 1.0F : 0.0F;
	}

	/** Jumps to {@code value} without animating. */
	public void set(final float value) {
		this.value = value;
		this.target = value;
		this.lastUpdateNanos = System.nanoTime();
	}

	public float target() {
		return this.target;
	}

	/** Advances the animation and returns the current value. Call once per frame. */
	public float get() {
		long now = System.nanoTime();
		float seconds = Math.min(Math.max(0L, now - this.lastUpdateNanos) / 1_000_000_000.0F, 0.1F);
		this.lastUpdateNanos = now;
		if (!Theme.animations()) {
			this.value = this.target;
		} else {
			// Frame-rate independent exponential approach.
			this.value += (this.target - this.value) * (1.0F - (float) Math.exp(-this.speed * seconds));
			if (Math.abs(this.target - this.value) < 0.001F) {
				this.value = this.target;
			}
		}

		return this.value;
	}

	/** The current value without advancing. */
	public float peek() {
		return this.value;
	}

	/** Smooth start and end (Hermite smoothstep), for direct time-based 0–1 values. */
	public static float ease(final float t) {
		float c = Math.clamp(t, 0.0F, 1.0F);
		return c * c * (3.0F - 2.0F * c);
	}

	/** Fast out, gentle settle — ideal for panels, popups, and slide-ins. */
	public static float easeOutCubic(final float t) {
		float c = 1.0F - Math.clamp(t, 0.0F, 1.0F);
		return 1.0F - c * c * c;
	}

	/** Crisp deceleration curve for menus and page transitions. */
	public static float easeOutQuint(final float t) {
		float c = 1.0F - Math.clamp(t, 0.0F, 1.0F);
		return 1.0F - c * c * c * c * c;
	}

	/** Slight playful overshoot settle for pop-in badges and buttons. */
	public static float easeOutBack(final float t) {
		float c = Math.clamp(t, 0.0F, 1.0F) - 1.0F;
		float s = 1.70158F;
		return 1.0F + c * c * ((s + 1.0F) * c + s);
	}
}
