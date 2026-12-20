package dev.yotgun.imtweakin.client.hud;

import java.util.ArrayList;
import java.util.List;

/** Coordinates are logical pixels. Project the preferred point onto the free edges of previously placed cards. */
public final class HudLayout {
	public record Rect(float x, float y, float w, float h) {
		public boolean intersects(float left, float top, float width, float height) {
			return left < x + w + 2 && left + width + 2 > x && top < y + h + 2 && top + height + 2 > y;
		}
	}

	private final int width, height, margin;
	private final List<Rect> occupied = new ArrayList<>();
	private float best, bestX, bestY;

	public HudLayout(int width, int height, int margin) {
		this.width = width;
		this.height = height;
		this.margin = margin;
	}

	public void reserve(float x, float y, float w, float h) {
		occupied.add(new Rect(x, y, w, h));
	}

	public Rect place(float x, float y, float w, float h) {
		if (w > width - 2 * margin || h > height - 2 * margin) {
			return null;
		}
		best = Float.POSITIVE_INFINITY;
		column(x, x, y, w, h);
		column(margin, x, y, w, h);
		column(width - margin - w, x, y, w, h);
		for (int i = 0; best > 0 && i < occupied.size(); i++) {
			Rect r = occupied.get(i);
			column(r.x - w - 2, x, y, w, h);
			column(r.x + r.w + 2, x, y, w, h);
		}
		if (!Float.isFinite(best)) {
			return null;
		}
		Rect rect = new Rect(bestX, bestY, w, h);
		occupied.add(rect);
		return rect;
	}

	private void column(float left, float x, float y, float w, float h) {
		float cost = (left - x) * (left - x);
		if (cost >= best || left < margin || left + w > width - margin) {
			return;
		}
		test(left, y, y, w, h, cost);
		test(left, margin, y, w, h, cost);
		test(left, height - margin - h, y, w, h, cost);
		for (int i = 0; cost < best && i < occupied.size(); i++) {
			Rect r = occupied.get(i);
			test(left, r.y - h - 2, y, w, h, cost);
			test(left, r.y + r.h + 2, y, w, h, cost);
		}
	}

	private void test(float left, float top, float y, float w, float h, float horizontal) {
		float cost = horizontal + (top - y) * (top - y);
		if (cost >= best || top < margin || top + h > height - margin) {
			return;
		}
		for (int i = 0; i < occupied.size(); i++) {
			if (occupied.get(i).intersects(left, top, w, h)) {
				return;
			}
		}
		best = cost;
		bestX = left;
		bestY = top;
	}
}
