package dev.yotgun.imtweakin.client.gui.widget;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Draws a color square with a border; colors with transparency get a checkerboard behind them. */
public final class ColorSwatch {
	private static final int BORDER = 0xFF000000;
	private static final int CHECKER_LIGHT = 0xFFFFFFFF;
	private static final int CHECKER_DARK = 0xFFBFBFBF;

	private ColorSwatch() {
	}

	public static void draw(final GuiGraphicsExtractor graphics, final int x, final int y, final int width, final int height, final int argb) {
		graphics.fill(x, y, x + width, y + height, BORDER);
		int innerX = x + 1;
		int innerY = y + 1;
		int innerRight = x + width - 1;
		int innerBottom = y + height - 1;
		if ((argb >>> 24) < 0xFF) {
			int cell = 4;
			for (int cy = innerY; cy < innerBottom; cy += cell) {
				for (int cx = innerX; cx < innerRight; cx += cell) {
					boolean light = ((cx - innerX) / cell + (cy - innerY) / cell) % 2 == 0;
					graphics.fill(cx, cy, Math.min(cx + cell, innerRight), Math.min(cy + cell, innerBottom), light ? CHECKER_LIGHT : CHECKER_DARK);
				}
			}
		}

		graphics.fill(innerX, innerY, innerRight, innerBottom, argb);
	}
}
