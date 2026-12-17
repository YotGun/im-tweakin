package dev.yotgun.imtweakin.client.gui.ui;

import net.minecraft.util.Util;

/**
 * A number that eases towards a target over time, for hover fades, switch knobs and smooth scrolling.
 * Frame-rate independent. With animations turned off (General → Animations) it jumps straight to the target.
 */
public final class Anim {
	private final float speed;
	private float value;
	private float target;
	private long lastUpdate = Util.getMillis();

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
	}

	public float target() {
		return this.target;
	}

	/** Advances the animation and returns the current value. Call once per frame. */
	public float get() {
		long now = Util.getMillis();
		float seconds = Math.min((now - this.lastUpdate) / 1000.0F, 0.1F);
		this.lastUpdate = now;
		if (!Theme.animations()) {
			this.value = this.target;
		} else {
			// Exponential approach: the same feel at any frame rate.
			this.value += (this.target - this.value) * (1.0F - (float) Math.exp(-this.speed * seconds));
			if (Math.abs(this.target - this.value) < 0.002F) {
				this.value = this.target;
			}
		}

		return this.value;
	}

	/** The current value without advancing. */
	public float peek() {
		return this.value;
	}

	/** Smooth start and end, for 0–1 values. */
	public static float ease(final float t) {
		float c = Math.clamp(t, 0.0F, 1.0F);
		return c * c * (3.0F - 2.0F * c);
	}
}
