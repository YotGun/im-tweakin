package dev.yotgun.imtweakin.client.gui.ui;

/**
 * A 0–1 transition that runs for a fixed time, for things that must open and close the same way (the menu
 * window). Time moves linearly and the easing curve is applied on top, so running it backwards plays the opening
 * exactly in reverse and it always ends on time, with no slow tail like {@link Anim}'s exponential approach.
 * With animations turned off (General → Animations) it jumps straight to the end.
 */
public final class Tween {
	private final float seconds;
	private float progress;
	private boolean forward = true;
	private long lastNanos = System.nanoTime();

	public Tween(final float seconds) {
		this.seconds = seconds;
	}

	/** Restarts from fully closed, playing forwards. */
	public void restart() {
		this.progress = 0.0F;
		this.forward = true;
		this.lastNanos = System.nanoTime();
	}

	/** Which way it plays from now on, starting from wherever it is. */
	public void play(final boolean forward) {
		if (this.forward != forward) {
			this.advance();
			this.forward = forward;
		}
	}

	/** Advances by the time since the last call and returns the eased value. Call once per frame. */
	public float get() {
		this.advance();
		return this.value();
	}

	/** The eased value without advancing. */
	public float value() {
		return Anim.easeOutCubic(this.progress);
	}

	/** Whether it has played all the way back to the start. */
	public boolean closed() {
		return !this.forward && this.progress <= 0.0F;
	}

	private void advance() {
		long now = System.nanoTime();
		// Cap one frame's step, so a long hitch (e.g. the first frame of a world) can't skip the animation.
		float step = Math.min(Math.max(0L, now - this.lastNanos) / 1_000_000_000.0F, 0.05F) / this.seconds;
		this.lastNanos = now;
		if (!Theme.animations()) {
			this.progress = this.forward ? 1.0F : 0.0F;
		} else {
			this.progress = Math.clamp(this.progress + (this.forward ? step : -step), 0.0F, 1.0F);
		}
	}
}
