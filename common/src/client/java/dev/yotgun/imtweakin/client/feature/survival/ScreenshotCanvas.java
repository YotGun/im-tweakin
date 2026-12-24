package dev.yotgun.imtweakin.client.feature.survival;

import com.mojang.blaze3d.platform.NativeImage;
import java.util.ArrayDeque;
import java.util.Deque;
import net.minecraft.util.ARGB;
import org.jspecify.annotations.Nullable;

/**
 * Pixel editing engine over {@link NativeImage} for {@link dev.yotgun.imtweakin.client.gui.ScreenshotManagerScreen}.
 * Supports crop, freehand brush, straight line, arrow, rectangle, non-compounding highlighter, mosaic blur/pixelate,
 * and bounded undo/redo snapshots with deterministic native memory cleanup.
 */
public final class ScreenshotCanvas implements AutoCloseable {
	private static final int MAX_UNDO = 16;

	public enum Tool { CROP, BRUSH, LINE, ARROW, RECT, HIGHLIGHT, PIXELATE }

	private NativeImage image;
	private final Deque<NativeImage> undo = new ArrayDeque<>();
	private final Deque<NativeImage> redo = new ArrayDeque<>();
	/** Snapshot taken at stroke start so Highlighter blends cleanly without double-darkening overlaps. */
	private @Nullable NativeImage strokeBase;
	private boolean @Nullable [] strokeMask;
	private boolean dirty;
	/** Which edit the image is at, and which one was last saved: they differ exactly when there's something to save. */
	private int revision;
	private int savedRevision;

	public ScreenshotCanvas(final NativeImage source) {
		this.image = source;
		this.dirty = true;
	}

	public NativeImage image() {
		return this.image;
	}

	public int width() {
		return this.image.getWidth();
	}

	public int height() {
		return this.image.getHeight();
	}

	public boolean dirty() {
		return this.dirty;
	}

	public void clearDirty() {
		this.dirty = false;
	}

	public boolean modified() {
		return this.revision != this.savedRevision;
	}

	public void clearModified() {
		this.savedRevision = this.revision;
	}

	public boolean canUndo() {
		return !this.undo.isEmpty();
	}

	public boolean canRedo() {
		return !this.redo.isEmpty();
	}

	public void pushUndo() {
		NativeImage snap = cloneImage(this.image);
		this.undo.push(snap);
		while (this.undo.size() > MAX_UNDO) {
			this.undo.removeLast().close();
		}
		clearDeque(this.redo);
		if (this.savedRevision > this.revision) {
			this.savedRevision = -1; // The saved version was undone and is now gone for good.
		}
		this.revision++;
	}

	public boolean undo() {
		if (this.undo.isEmpty()) {
			return false;
		}
		endStroke();
		this.redo.push(this.image);
		this.image = this.undo.pop();
		this.dirty = true;
		this.revision--;
		return true;
	}

	public boolean redo() {
		if (this.redo.isEmpty()) {
			return false;
		}
		endStroke();
		this.undo.push(this.image);
		this.image = this.redo.pop();
		this.dirty = true;
		this.revision++;
		return true;
	}

	public void beginStroke(final boolean useHighlightMask) {
		pushUndo();
		endStroke();
		if (useHighlightMask) {
			this.strokeBase = cloneImage(this.image);
			this.strokeMask = new boolean[this.width() * this.height()];
		}
	}

	public void endStroke() {
		if (this.strokeBase != null) {
			this.strokeBase.close();
			this.strokeBase = null;
		}
		this.strokeMask = null;
	}

	/** Crops the working image to the clamped rectangle {@code [x, y, w, h]}. */
	public boolean crop(final int rawX, final int rawY, final int rawW, final int rawH) {
		int x0 = Math.clamp(rawX, 0, this.width() - 1);
		int y0 = Math.clamp(rawY, 0, this.height() - 1);
		int x1 = Math.clamp(rawX + rawW, x0 + 1, this.width());
		int y1 = Math.clamp(rawY + rawH, y0 + 1, this.height());
		int w = x1 - x0;
		int h = y1 - y0;
		if (w <= 0 || h <= 0 || (x0 == 0 && y0 == 0 && w == this.width() && h == this.height())) {
			return false;
		}

		pushUndo();
		endStroke();
		NativeImage cropped = new NativeImage(w, h, false);
		for (int y = 0; y < h; y++) {
			for (int x = 0; x < w; x++) {
				cropped.setPixel(x, y, this.image.getPixel(x0 + x, y0 + y));
			}
		}
		this.image = cropped;
		this.dirty = true;
		return true;
	}

	/** Stamps a smooth circular brush stroke from {@code (x0, y0)} to {@code (x1, y1)}. */
	public void brushLine(final int x0, final int y0, final int x1, final int y1, final int argb, final int thickness, final boolean highlight) {
		int radius = Math.max(1, thickness / 2);
		int dx = x1 - x0;
		int dy = y1 - y0;
		int steps = Math.max(1, (int) Math.ceil(Math.hypot(dx, dy) / Math.max(1.0, radius * 0.35)));
		for (int i = 0; i <= steps; i++) {
			float t = i / (float) steps;
			int cx = Math.round(x0 + dx * t);
			int cy = Math.round(y0 + dy * t);
			stampDisc(cx, cy, radius, argb, highlight);
		}
		this.dirty = true;
	}

	/** Draws a straight line with pushUndo included. */
	public void drawLine(final int x0, final int y0, final int x1, final int y1, final int argb, final int thickness) {
		pushUndo();
		brushLine(x0, y0, x1, y1, argb, thickness, false);
	}

	/** Draws a shaft with a crisp proportional arrowhead pointing at {@code (x1, y1)}. */
	public void drawArrow(final int x0, final int y0, final int x1, final int y1, final int argb, final int thickness) {
		pushUndo();
		brushLine(x0, y0, x1, y1, argb, thickness, false);
		double angle = Math.atan2(y1 - y0, x1 - x0);
		double headLen = Math.max(14.0, thickness * 3.6);
		double wing = Math.toRadians(28.0);
		int lx = (int) Math.round(x1 - headLen * Math.cos(angle - wing));
		int ly = (int) Math.round(y1 - headLen * Math.sin(angle - wing));
		int rx = (int) Math.round(x1 - headLen * Math.cos(angle + wing));
		int ry = (int) Math.round(y1 - headLen * Math.sin(angle + wing));
		brushLine(x1, y1, lx, ly, argb, thickness, false);
		brushLine(x1, y1, rx, ry, argb, thickness, false);
	}

	/** Draws a crisp stroked rectangle outline from {@code (x0, y0)} to {@code (x1, y1)}. */
	public void drawRect(final int x0, final int y0, final int x1, final int y1, final int argb, final int thickness) {
		pushUndo();
		int minX = Math.min(x0, x1);
		int maxX = Math.max(x0, x1);
		int minY = Math.min(y0, y1);
		int maxY = Math.max(y0, y1);
		brushLine(minX, minY, maxX, minY, argb, thickness, false);
		brushLine(maxX, minY, maxX, maxY, argb, thickness, false);
		brushLine(maxX, maxY, minX, maxY, argb, thickness, false);
		brushLine(minX, maxY, minX, minY, argb, thickness, false);
	}

	/** Mosaic-pixelates blocks touched along the brush stroke (for privacy redaction). */
	public void pixelateLine(final int x0, final int y0, final int x1, final int y1, final int thickness) {
		int cell = Math.max(6, thickness);
		int radius = Math.max(cell / 2, thickness);
		int dx = x1 - x0;
		int dy = y1 - y0;
		int steps = Math.max(1, (int) Math.ceil(Math.hypot(dx, dy) / Math.max(2.0, cell * 0.5)));
		int w = this.width();
		int h = this.height();
		for (int i = 0; i <= steps; i++) {
			float t = i / (float) steps;
			int cx = Math.round(x0 + dx * t);
			int cy = Math.round(y0 + dy * t);
			int bx0 = Math.floorDiv(Math.max(0, cx - radius), cell) * cell;
			int by0 = Math.floorDiv(Math.max(0, cy - radius), cell) * cell;
			int bx1 = Math.min(w - 1, cx + radius);
			int by1 = Math.min(h - 1, cy + radius);
			for (int by = by0; by <= by1; by += cell) {
				for (int bx = bx0; bx <= bx1; bx += cell) {
					pixelateCell(bx, by, cell);
				}
			}
		}
		this.dirty = true;
	}

	private void pixelateCell(final int x0, final int y0, final int cell) {
		int w = this.width();
		int h = this.height();
		int x1 = Math.min(w, x0 + cell);
		int y1 = Math.min(h, y0 + cell);
		long rSum = 0;
		long gSum = 0;
		long bSum = 0;
		int count = 0;
		for (int y = y0; y < y1; y++) {
			for (int x = x0; x < x1; x++) {
				int px = this.image.getPixel(x, y);
				rSum += ARGB.red(px);
				gSum += ARGB.green(px);
				bSum += ARGB.blue(px);
				count++;
			}
		}
		if (count == 0) {
			return;
		}
		int avg = ARGB.color(255, (int) (rSum / count), (int) (gSum / count), (int) (bSum / count));
		for (int y = y0; y < y1; y++) {
			for (int x = x0; x < x1; x++) {
				this.image.setPixel(x, y, avg);
			}
		}
	}

	private void stampDisc(final int cx, final int cy, final int radius, final int argb, final boolean highlight) {
		int w = this.width();
		int h = this.height();
		int r2 = radius * radius;
		int yMin = Math.max(0, cy - radius);
		int yMax = Math.min(h - 1, cy + radius);
		int xMin = Math.max(0, cx - radius);
		int xMax = Math.min(w - 1, cx + radius);
		int srcA = highlight ? 0x58 : ARGB.alpha(argb);
		int srcR = ARGB.red(argb);
		int srcG = ARGB.green(argb);
		int srcB = ARGB.blue(argb);

		for (int y = yMin; y <= yMax; y++) {
			int dy = y - cy;
			int dy2 = dy * dy;
			for (int x = xMin; x <= xMax; x++) {
				int dx = x - cx;
				if (dx * dx + dy2 > r2) {
					continue;
				}
				if (highlight && this.strokeMask != null && this.strokeBase != null) {
					int idx = y * w + x;
					if (this.strokeMask[idx]) {
						continue;
					}
					this.strokeMask[idx] = true;
					int dst = this.strokeBase.getPixel(x, y);
					this.image.setPixel(x, y, blend(dst, srcA, srcR, srcG, srcB));
				} else if (srcA >= 255) {
					this.image.setPixel(x, y, ARGB.color(255, srcR, srcG, srcB));
				} else {
					int dst = this.image.getPixel(x, y);
					this.image.setPixel(x, y, blend(dst, srcA, srcR, srcG, srcB));
				}
			}
		}
	}

	private static int blend(final int dst, final int srcA, final int srcR, final int srcG, final int srcB) {
		int inv = 255 - srcA;
		int r = (srcR * srcA + ARGB.red(dst) * inv) / 255;
		int g = (srcG * srcA + ARGB.green(dst) * inv) / 255;
		int b = (srcB * srcA + ARGB.blue(dst) * inv) / 255;
		return ARGB.color(255, r, g, b);
	}

	private static NativeImage cloneImage(final NativeImage src) {
		NativeImage copy = new NativeImage(src.getWidth(), src.getHeight(), false);
		copy.copyFrom(src);
		return copy;
	}

	private static void clearDeque(final Deque<NativeImage> deque) {
		while (!deque.isEmpty()) {
			deque.pop().close();
		}
	}

	@Override
	public void close() {
		endStroke();
		clearDeque(this.undo);
		clearDeque(this.redo);
		this.image.close();
	}
}
