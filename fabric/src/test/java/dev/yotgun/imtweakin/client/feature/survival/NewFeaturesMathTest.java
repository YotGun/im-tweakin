package dev.yotgun.imtweakin.client.feature.survival;

import dev.yotgun.imtweakin.client.config.Choices.SnapAxes;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class NewFeaturesMathTest {
	@Test
	void sensorRotationPreservesMagnitudeAndRotatesAccurately() {
		double[] r = MouseTuning.transform(10.0, 0.0, 30.0, false, SnapAxes.HORIZONTAL_ONLY, 0.0, 0.0, 0.0);
		assertEquals(10.0 * Math.cos(Math.toRadians(30.0)), r[0], 1e-9);
		assertEquals(10.0 * Math.sin(Math.toRadians(30.0)), r[1], 1e-9);
		assertEquals(10.0, Math.hypot(r[0], r[1]), 1e-9);

		double[] rNeg = MouseTuning.transform(0.0, 12.0, -45.0, false, SnapAxes.HORIZONTAL_ONLY, 0.0, 0.0, 0.0);
		assertEquals(12.0, Math.hypot(rNeg[0], rNeg[1]), 1e-9);
		assertTrue(rNeg[0] > 0.0 && rNeg[1] > 0.0);
	}

	@Test
	void angleSnappingLocksInsideConeAndLeavesOutsideAndMicroAimUntouched() {
		// 3 degrees off horizontal with 10 deg cone and 100% strength -> hard lock to Y=0, speed preserved
		double dx = 20.0 * Math.cos(Math.toRadians(3.0));
		double dy = 20.0 * Math.sin(Math.toRadians(3.0));
		double[] snapped = MouseTuning.transform(dx, dy, 0.0, true, SnapAxes.HORIZONTAL_ONLY, 10.0, 1.0, 1.0);
		assertEquals(20.0, snapped[0], 1e-9);
		assertEquals(0.0, snapped[1], 1e-9);

		// Vertical swipe untouched in HORIZONTAL mode, snapped in BOTH mode
		double vdx = 20.0 * Math.sin(Math.toRadians(3.0));
		double vdy = 20.0 * Math.cos(Math.toRadians(3.0));
		double[] horizOnly = MouseTuning.transform(vdx, vdy, 0.0, true, SnapAxes.HORIZONTAL_ONLY, 10.0, 1.0, 1.0);
		assertEquals(vdx, horizOnly[0], 1e-9);
		assertEquals(vdy, horizOnly[1], 1e-9);

		double[] bothAxes = MouseTuning.transform(vdx, vdy, 0.0, true, SnapAxes.BOTH, 10.0, 1.0, 1.0);
		assertEquals(0.0, bothAxes[0], 1e-9);
		assertEquals(20.0, bothAxes[1], 1e-9);

		// Below minimum speed -> untouched
		double[] slow = MouseTuning.transform(0.8, 0.05, 0.0, true, SnapAxes.HORIZONTAL_ONLY, 15.0, 1.0, 2.0);
		assertEquals(0.8, slow[0], 1e-9);
		assertEquals(0.05, slow[1], 1e-9);

		// Outside cone (25 deg > 10 deg) -> untouched
		double odx = 20.0 * Math.cos(Math.toRadians(25.0));
		double ody = 20.0 * Math.sin(Math.toRadians(25.0));
		double[] outside = MouseTuning.transform(odx, ody, 0.0, true, SnapAxes.HORIZONTAL_ONLY, 10.0, 1.0, 1.0);
		assertEquals(odx, outside[0], 1e-9);
		assertEquals(ody, outside[1], 1e-9);
	}

	@Test
	void horseStatsJumpAndSpeedMatchVanillaBounds() {
		// Vanilla max horse jump_strength = 1.0 -> ~5.29 blocks; min = 0.4 -> ~1.09 blocks
		assertEquals(5.29, HorseStats.jumpHeight(1.0), 0.05);
		assertEquals(1.09, HorseStats.jumpHeight(0.4), 0.05);
		assertEquals(0.0, HorseStats.jumpHeight(0.0), 1e-9);

		// Vanilla max horse speed attribute = 0.3375 -> ~14.23 b/s; min = 0.1125 -> ~4.74 b/s
		assertEquals(14.23, HorseStats.speedBps(0.3375), 0.02);
		assertEquals(4.74, HorseStats.speedBps(0.1125), 0.02);
	}
}
