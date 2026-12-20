package dev.yotgun.imtweakin.client.gui.ui;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;

/** Small drawing helpers on top of vanilla's GUI renderer: pixel-rounded rectangles, glyphs and clipped text. */
public final class Draw {
	/** How far each of the first rows of a rounded rectangle is inset, per corner radius (pixel-art circles). */
	private static final int[][] CORNERS = {{}, {1}, {2, 1}, {3, 1, 1}, {4, 2, 1, 1}};
	private static final FormattedText ELLIPSIS = FormattedText.of("...");

	private Draw() {
	}

	/** A filled rectangle with pixel-rounded corners. {@code radius} is 0 to 4. */
	public static void round(final GuiGraphicsExtractor graphics, final int x, final int y, final int w, final int h, final int color, final int radius) {
		if (w <= 0 || h <= 0 || (color >>> 24) == 0) {
			return;
		}

		int[] insets = CORNERS[Math.clamp(Math.min(radius, Math.min(w, h) / 2), 0, CORNERS.length - 1)];
		int rows = Math.min(insets.length, h / 2);
		for (int i = 0; i < rows; i++) {
			graphics.fill(x + insets[i], y + i, x + w - insets[i], y + i + 1, color);
			graphics.fill(x + insets[i], y + h - 1 - i, x + w - insets[i], y + h - i, color);
		}

		graphics.fill(x, y + rows, x + w, y + h - rows, color);
	}

	/** A one pixel outline with pixel-rounded corners, matching {@link #round}. {@code radius} is 0 to 4. */
	public static void outline(final GuiGraphicsExtractor graphics, final int x, final int y, final int w, final int h, final int color, final int radius) {
		if (w <= 1 || h <= 1) {
			return;
		}

		int[] insets = CORNERS[Math.clamp(Math.min(radius, Math.min(w, h) / 2), 0, CORNERS.length - 1)];
		int rows = Math.min(insets.length, h / 2);
		int edge = rows > 0 ? insets[0] : 0;
		int vPad = Math.max(1, rows);
		graphics.fill(x + edge, y, x + w - edge, y + 1, color);
		graphics.fill(x + edge, y + h - 1, x + w - edge, y + h, color);
		graphics.fill(x, y + vPad, x + 1, y + h - vPad, color);
		graphics.fill(x + w - 1, y + vPad, x + w, y + h - vPad, color);
		// The steps of each rounded corner.
		for (int i = 1; i < rows; i++) {
			int from = insets[i];
			int to = Math.max(from + 1, insets[i - 1]);
			graphics.fill(x + from, y + i, x + to, y + i + 1, color);
			graphics.fill(x + w - to, y + i, x + w - from, y + i + 1, color);
			graphics.fill(x + from, y + h - 1 - i, x + to, y + h - i, color);
			graphics.fill(x + w - to, y + h - 1 - i, x + w - from, y + h - i, color);
		}
	}

	/** A grey checkerboard, the usual way to show that a colour is see-through. */
	public static void checkerboard(final GuiGraphicsExtractor graphics, final int x, final int y, final int w, final int h, final int cell) {
		graphics.fill(x, y, x + w, y + h, 0xFFBFBFBF);
		for (int cy = 0; cy * cell < h; cy++) {
			for (int cx = (cy & 1); cx * cell < w; cx += 2) {
				graphics.fill(x + cx * cell, y + cy * cell, Math.min(x + w, x + (cx + 1) * cell), Math.min(y + h, y + (cy + 1) * cell), 0xFF7F7F7F);
			}
		}
	}

	/** Text without a shadow: on our solid surfaces a shadow only makes it blurrier. */
	public static void text(final GuiGraphicsExtractor graphics, final Font font, final Component text, final int x, final int y, final int color) {
		graphics.text(font, text, x, y, color, false);
	}

	public static void text(final GuiGraphicsExtractor graphics, final Font font, final FormattedCharSequence text, final int x, final int y, final int color) {
		graphics.text(font, text, x, y, color, false);
	}

	public static void centered(final GuiGraphicsExtractor graphics, final Font font, final Component text, final int centerX, final int y, final int color) {
		graphics.text(font, text, centerX - font.width(text) / 2, y, color, false);
	}

	/** Text cut to {@code maxWidth} with "..." at the end if it doesn't fit. */
	public static void clipped(final GuiGraphicsExtractor graphics, final Font font, final Component text, final int x, final int y, final int maxWidth, final int color) {
		graphics.text(font, ellipsize(font, text, maxWidth), x, y, color, false);
	}

	public static FormattedCharSequence ellipsize(final Font font, final Component text, final int maxWidth) {
		if (maxWidth <= 0) {
			return FormattedCharSequence.EMPTY;
		}
		if (font.width(text) <= maxWidth) {
			return text.getVisualOrderText();
		}

		int ellipsisWidth = font.width(ELLIPSIS);
		if (maxWidth < ellipsisWidth) {
			return FormattedCharSequence.EMPTY;
		}
		FormattedText cut = font.substrByWidth(text, maxWidth - ellipsisWidth);
		return Language.getInstance().getVisualOrder(FormattedText.composite(cut, ELLIPSIS));
	}

	public static boolean inside(final double px, final double py, final int x, final int y, final int w, final int h) {
		return px >= x && py >= y && px < x + w && py < y + h;
	}
}
