package dev.yotgun.imtweakin.client.feature.render;

import dev.yotgun.imtweakin.client.config.Choices.CrosshairColorMode;
import dev.yotgun.imtweakin.client.config.Choices.CrosshairShape;
import dev.yotgun.imtweakin.client.config.Modules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;

/**
 * Better Crosshair: draws the crosshair from a few simple settings, like the crosshair editors of CS2 and
 * Valorant (shape, size, thickness, gap, centre dot, outline) instead of vanilla's sprite.
 *
 * <p>The shape is worked out once as a grid of real screen pixels and cached until a setting or the GUI scale
 * changes, so drawing it is just a handful of rectangles. Working in pixels keeps lines crisp at any GUI scale,
 * lets the outline follow any shape, and means no pixel is drawn twice (which would undo Invert mode).
 */
public final class Crosshair {
	/** Horizontal runs {x0, y, x1} (x1 exclusive), relative to the centre pixel. */
	private static int[] fillRuns = new int[0];
	private static int[] outlineRuns = new int[0];
	private static long cacheKey = Long.MIN_VALUE;

	private Crosshair() {
	}

	public static boolean replacesVanilla() {
		return Modules.BETTER_CROSSHAIR.enabled();
	}

	/** Draws the crosshair in the middle of the screen (in place of vanilla's sprite). */
	public static void drawOnScreen(final GuiGraphicsExtractor graphics) {
		Minecraft minecraft = Minecraft.getInstance();
		int scale = Math.max(1, minecraft.getWindow().getGuiScale());
		int centerX = minecraft.getWindow().getWidth() / 2;
		int centerY = minecraft.getWindow().getHeight() / 2;
		draw(graphics, centerX / (float) scale, centerY / (float) scale, scale);
	}

	/** Draws the crosshair centred on a point in GUI coordinates (the HUD, and the preview in the menu). */
	public static void draw(final GuiGraphicsExtractor graphics, final float centerX, final float centerY, final int pixelsPerUnit) {
		rebuildIfNeeded(pixelsPerUnit);
		boolean invert = Modules.CROSSHAIR_COLOR_MODE.is(CrosshairColorMode.INVERT);
		double speed = Modules.CROSSHAIR_RGB_SPEED.get();
		graphics.pose().pushMatrix();
		graphics.pose().translate(centerX, centerY);
		graphics.pose().scale(1.0F / pixelsPerUnit, 1.0F / pixelsPerUnit);
		if (!invert && Modules.CROSSHAIR_OUTLINE.get()) {
			int outline = Modules.CROSSHAIR_OUTLINE_RGB.get()
				? Rainbow.color(Modules.CROSSHAIR_OUTLINE_COLOR.get(), speed) : Modules.CROSSHAIR_OUTLINE_COLOR.get();
			fill(graphics, outlineRuns, GuiPipeline.DEFAULT, outline);
		}

		if (invert) {
			fill(graphics, fillRuns, GuiPipeline.INVERT, 0xFFFFFFFF);
		} else {
			int color = Modules.CROSSHAIR_RGB.get() ? Rainbow.color(Modules.CROSSHAIR_COLOR.get(), speed) : Modules.CROSSHAIR_COLOR.get();
			fill(graphics, fillRuns, GuiPipeline.DEFAULT, color);
		}

		graphics.pose().popMatrix();
	}

	private static void fill(final GuiGraphicsExtractor graphics, final int[] runs, final GuiPipeline pipeline, final int color) {
		if ((color >>> 24) == 0) {
			return;
		}

		for (int i = 0; i < runs.length; i += 3) {
			graphics.fill(pipeline, runs[i], runs[i + 1], runs[i + 2], runs[i + 1] + 1, color);
		}
	}

	// ---- Building the shape ----

	private static void rebuildIfNeeded(final int pixelsPerUnit) {
		CrosshairShape shape = Modules.CROSSHAIR_SHAPE.get();
		int size = px(Modules.CROSSHAIR_SIZE.get(), pixelsPerUnit, 1);
		int thickness = px(Modules.CROSSHAIR_THICKNESS.get(), pixelsPerUnit, 1);
		int gap = px(Modules.CROSSHAIR_GAP.get(), pixelsPerUnit, 0);
		boolean dot = Modules.CROSSHAIR_DOT.get() && shape != CrosshairShape.DOT;
		boolean outlined = Modules.CROSSHAIR_OUTLINE.get() && !Modules.CROSSHAIR_COLOR_MODE.is(CrosshairColorMode.INVERT);
		int outline = outlined ? px(Modules.CROSSHAIR_OUTLINE_THICKNESS.get(), pixelsPerUnit, 1) : 0;
		long key = shape.ordinal() | (long) size << 4 | (long) thickness << 14 | (long) gap << 24 | (long) outline << 34 | (dot ? 1L << 44 : 0L);
		if (key == cacheKey) {
			return;
		}

		cacheKey = key;
		int reach = Math.max(size + gap + thickness * 2, thickness * 2) + outline + 2;
		int n = reach * 2 + 1;
		boolean[] mask = new boolean[n * n];
		// Shapes are symmetric about the middle of a pixel for odd sizes and about a pixel corner for even ones,
		// so a 2-pixel line sits on two whole pixels instead of being blurred over three.
		double origin = shape == CrosshairShape.DOT ? (size % 2 == 0 ? -0.5 : 0.0) : (thickness % 2 == 0 ? -0.5 : 0.0);
		double half = thickness / 2.0;
		double inner = half + gap;
		// With no gap the arms meet, so the middle pixel is filled too.
		double start = gap > 0 ? inner : 0.0;
		for (int j = 0; j < n; j++) {
			for (int i = 0; i < n; i++) {
				double x = i - reach - origin;
				double y = j - reach - origin;
				mask[j * n + i] = inside(shape, x, y, size, thickness, half, start, inner) || dot && Math.abs(x) < half && Math.abs(y) < half;
			}
		}

		fillRuns = runs(mask, n, reach);
		if (outline > 0) {
			boolean[] ring = dilate(mask, n, outline);
			for (int k = 0; k < ring.length; k++) {
				ring[k] &= !mask[k];
			}

			outlineRuns = runs(ring, n, reach);
		} else {
			outlineRuns = new int[0];
		}
	}

	/** A setting in GUI pixels as whole screen pixels (half steps stay possible at GUI scale 2 and up). */
	private static int px(final double guiPixels, final int pixelsPerUnit, final int min) {
		return Math.max(min, (int) Math.round(guiPixels * pixelsPerUnit));
	}

	/** Whether the pixel whose centre is at (x, y) from the middle belongs to the shape. */
	private static boolean inside(final CrosshairShape shape, final double x, final double y, final int size, final int thickness,
		final double half, final double start, final double inner) {
		double ax = Math.abs(x);
		double ay = Math.abs(y);
		return switch (shape) {
			case CROSS -> arm(ax, ay, half, start, inner, size) || arm(ay, ax, half, start, inner, size);
			case T_SHAPE -> arm(ay, ax, half, start, inner, size) || y > 0 && arm(ax, ay, half, start, inner, size);
			case X -> {
				// The same arms as the cross, turned 45°.
				double along1 = Math.abs(x + y) / Math.sqrt(2.0);
				double across1 = Math.abs(x - y) / Math.sqrt(2.0);
				yield arm(across1, along1, half, start, inner, size) || arm(along1, across1, half, start, inner, size);
			}
			case DOT -> {
				double r = size / 2.0;
				yield x * x + y * y < r * r + 0.25;
			}
			case CIRCLE -> {
				double d = Math.sqrt(x * x + y * y);
				double outer = inner + size;
				yield d < outer && d >= outer - thickness;
			}
			case BRACKETS -> {
				// The cross with an L-shaped bracket in each corner, framing the middle.
				if (arm(ax, ay, half, start, inner, size) || arm(ay, ax, half, start, inner, size)) {
					yield true;
				}

				double outer = inner + size - thickness;
				if (outer - inner < thickness) {
					yield false;
				}

				boolean horizontalLeg = ax >= inner && ax < outer && ay >= outer - thickness && ay < outer;
				boolean verticalLeg = ay >= inner && ay < outer && ax >= outer - thickness && ax < outer;
				yield horizontalLeg || verticalLeg;
			}
		};
	}

	/** One arm along an axis: within half the thickness across it, and from the gap out to the gap plus the length. */
	private static boolean arm(final double across, final double along, final double half, final double start, final double inner, final int size) {
		return across < half && along >= start && along < inner + size;
	}

	/** Grows the shape by {@code distance} pixels in every direction (a square brush, done one axis at a time). */
	private static boolean[] dilate(final boolean[] mask, final int n, final int distance) {
		boolean[] rows = new boolean[n * n];
		for (int j = 0; j < n; j++) {
			int last = Integer.MIN_VALUE / 2;
			// Left to right, then right to left: a pixel is covered if a filled one is within reach on its row.
			for (int i = 0; i < n; i++) {
				if (mask[j * n + i]) {
					last = i;
				}
				rows[j * n + i] = i - last <= distance;
			}

			last = Integer.MAX_VALUE / 2;
			for (int i = n - 1; i >= 0; i--) {
				if (mask[j * n + i]) {
					last = i;
				}
				rows[j * n + i] |= last - i <= distance;
			}
		}

		boolean[] out = new boolean[n * n];
		for (int i = 0; i < n; i++) {
			int last = Integer.MIN_VALUE / 2;
			for (int j = 0; j < n; j++) {
				if (rows[j * n + i]) {
					last = j;
				}
				out[j * n + i] = j - last <= distance;
			}

			last = Integer.MAX_VALUE / 2;
			for (int j = n - 1; j >= 0; j--) {
				if (rows[j * n + i]) {
					last = j;
				}
				out[j * n + i] |= last - j <= distance;
			}
		}

		return out;
	}

	private static int[] runs(final boolean[] mask, final int n, final int reach) {
		int[] out = new int[3 * ((n + 1) / 2) * n];
		int count = 0;
		for (int j = 0; j < n; j++) {
			int i = 0;
			while (i < n) {
				if (!mask[j * n + i]) {
					i++;
					continue;
				}

				int start = i;
				while (i < n && mask[j * n + i]) {
					i++;
				}

				out[count++] = start - reach;
				out[count++] = j - reach;
				out[count++] = i - reach;
			}
		}

		return java.util.Arrays.copyOf(out, count);
	}
}
