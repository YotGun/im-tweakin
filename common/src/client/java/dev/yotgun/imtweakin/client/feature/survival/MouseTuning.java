package dev.yotgun.imtweakin.client.feature.survival;

import dev.yotgun.imtweakin.client.config.Choices.SnapAxes;
import dev.yotgun.imtweakin.client.config.Modules;

/**
 * Mouse Tuning: 2D mouse sensor rotation (tilted-grip angle correction) and smooth magnitude-preserving
 * axis angle snapping. Applied to raw in-world mouse deltas before sensitivity scaling, so GUI cursors
 * are unaffected and sensitivity/DPI remain exact across normal look, Zoom, Freelook, and Freecam.
 */
public final class MouseTuning {
	private static final double HALF_PI = Math.PI * 0.5;
	private static final double[] SCRATCH = new double[2];

	private MouseTuning() {
	}

	/**
	 * Transforms raw accumulated mouse deltas {@code (dx, dy)} using the current module settings.
	 * Returns a shared 2-element array {@code [outX, outY]} on the client thread (zero allocations per frame).
	 */
	public static double[] apply(final double dx, final double dy) {
		if (!Modules.MOUSE_TUNING.enabled() || (dx == 0.0 && dy == 0.0)) {
			SCRATCH[0] = dx;
			SCRATCH[1] = dy;
			return SCRATCH;
		}
		return transformInto(
			dx, dy,
			Modules.MOUSE_SENSOR_ROTATION.get(),
			Modules.MOUSE_ANGLE_SNAP.get(),
			Modules.MOUSE_SNAP_AXES.get(),
			Modules.MOUSE_SNAP_THRESHOLD.get(),
			Modules.MOUSE_SNAP_STRENGTH.get(),
			Modules.MOUSE_SNAP_MIN_SPEED.get(),
			SCRATCH
		);
	}

	/** Pure, stateless 2D vector transform (testable without Minecraft runtime). */
	public static double[] transform(
		final double dx, final double dy,
		final double rotationDeg,
		final boolean snapEnabled, final SnapAxes axes,
		final double thresholdDeg, final double strength, final double minSpeed
	) {
		return transformInto(dx, dy, rotationDeg, snapEnabled, axes, thresholdDeg, strength, minSpeed, new double[2]);
	}

	private static double[] transformInto(
		final double dx, final double dy,
		final double rotationDeg,
		final boolean snapEnabled, final SnapAxes axes,
		final double thresholdDeg, final double strength, final double minSpeed,
		final double[] out
	) {
		double rx = dx;
		double ry = dy;

		// 1. Sensor rotation: exact 2D orthogonal rotation preserving vector magnitude
		if (Math.abs(rotationDeg) > 1e-6) {
			double rad = Math.toRadians(rotationDeg);
			double cos = Math.cos(rad);
			double sin = Math.sin(rad);
			rx = dx * cos - dy * sin;
			ry = dx * sin + dy * cos;
		}

		// 2. Angle snapping: pulls movement near horizontal (or horizontal+vertical) axes while preserving speed
		if (snapEnabled && strength > 1e-6 && thresholdDeg > 1e-6) {
			double speed = Math.hypot(rx, ry);
			if (speed >= minSpeed && speed > 1e-9) {
				double angle = Math.atan2(ry, rx);
				double target;
				if (axes == SnapAxes.BOTH) {
					target = Math.round(angle / HALF_PI) * HALF_PI;
				} else {
					target = Math.abs(angle) <= HALF_PI ? 0.0 : Math.copySign(Math.PI, angle);
				}

				double diff = target - angle;
				double err = Math.abs(diff);
				double thresholdRad = Math.toRadians(thresholdDeg);
				if (err < thresholdRad) {
					double t = 1.0 - (err / thresholdRad);
					double pull;
					if (strength >= 0.99 && err <= thresholdRad * 0.5) {
						pull = 1.0;
					} else {
						// Smoothstep falloff prevents an abrupt jump at the outer cone edge
						double smooth = t * t * (3.0 - 2.0 * t);
						pull = Math.clamp(strength * smooth, 0.0, 1.0);
					}
					double snapped = angle + diff * pull;
					rx = speed * Math.cos(snapped);
					ry = speed * Math.sin(snapped);
					if (Math.abs(rx) < 1e-12) {
						rx = 0.0;
					}
					if (Math.abs(ry) < 1e-12) {
						ry = 0.0;
					}
				}
			}
		}

		out[0] = rx;
		out[1] = ry;
		return out;
	}
}
