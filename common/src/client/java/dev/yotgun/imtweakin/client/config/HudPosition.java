package dev.yotgun.imtweakin.client.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

/**
 * Where a HUD element sits on screen. Edited in the HUD editor, so the settings list never shows it.
 *
 * <p>Uses a 9-point {@link Anchor} plus a pixel offset {@code (offsetX, offsetY)} inside the screen margin, so
 * dynamic text width changes (e.g. FPS 99 → 100 or Biome names) never cause horizontal drift, and elements stay
 * pinned cleanly to their chosen edge/corner/center at every resolution and GUI scale.
 */
public final class HudPosition extends Setting {
	public static final double MIN_SCALE = 0.5;
	public static final double MAX_SCALE = 3.0;

	public enum Anchor {
		TOP_LEFT(0.0F, 0.0F),
		TOP_CENTER(0.5F, 0.0F),
		TOP_RIGHT(1.0F, 0.0F),
		MIDDLE_LEFT(0.0F, 0.5F),
		CENTER(0.5F, 0.5F),
		MIDDLE_RIGHT(1.0F, 0.5F),
		BOTTOM_LEFT(0.0F, 1.0F),
		BOTTOM_CENTER(0.5F, 1.0F),
		BOTTOM_RIGHT(1.0F, 1.0F);

		public final float ax;
		public final float ay;

		Anchor(final float ax, final float ay) {
			this.ax = ax;
			this.ay = ay;
		}

		public static Anchor nearest(final double fracX, final double fracY) {
			int col = fracX < 1.0 / 3.0 ? 0 : fracX > 2.0 / 3.0 ? 2 : 1;
			int row = fracY < 1.0 / 3.0 ? 0 : fracY > 2.0 / 3.0 ? 2 : 1;
			return values()[row * 3 + col];
		}
	}

	private final Anchor defaultAnchor;
	private final int defaultOffsetX;
	private final int defaultOffsetY;
	private final double defaultScale;

	private Anchor anchor;
	private int offsetX;
	private int offsetY;
	private double scale;

	HudPosition(final Module module, final Anchor defaultAnchor, final int defaultOffsetX, final int defaultOffsetY, final double defaultScale) {
		super(module, "position");
		this.defaultAnchor = defaultAnchor;
		this.defaultOffsetX = defaultOffsetX;
		this.defaultOffsetY = defaultOffsetY;
		this.defaultScale = defaultScale;
		this.anchor = defaultAnchor;
		this.offsetX = defaultOffsetX;
		this.offsetY = defaultOffsetY;
		this.scale = defaultScale;
	}

	HudPosition(final Module module, final Anchor defaultAnchor, final int defaultOffsetX, final int defaultOffsetY) {
		this(module, defaultAnchor, defaultOffsetX, defaultOffsetY, 1.0);
	}

	public Anchor anchor() {
		return this.anchor;
	}

	public int offsetX() {
		return this.offsetX;
	}

	public int offsetY() {
		return this.offsetY;
	}

	/** Legacy normalized horizontal alignment hint (0.0 left, 0.5 center, 1.0 right). */
	public double x() {
		return this.anchor.ax;
	}

	/** Legacy normalized vertical alignment hint (0.0 top, 0.5 middle, 1.0 bottom). */
	public double y() {
		return this.anchor.ay;
	}

	public double scale() {
		return this.scale;
	}

	public void setAnchor(final Anchor anchor, final int offsetX, final int offsetY) {
		this.anchor = anchor;
		this.offsetX = offsetX;
		this.offsetY = offsetY;
	}

	public void nudge(final int dx, final int dy) {
		this.offsetX += dx;
		this.offsetY += dy;
	}

	public void setScale(final double scale) {
		this.scale = Math.clamp(scale, MIN_SCALE, MAX_SCALE);
	}

	/** Resolves the top-left screen X coordinate for an element of width {@code w} inside {@code margin}. */
	public float resolveX(final int screenWidth, final float w, final int margin) {
		float usable = Math.max(0.0F, screenWidth - margin * 2.0F - w);
		float raw = margin + usable * this.anchor.ax + this.offsetX;
		float maxX = Math.max(margin, screenWidth - margin - w);
		return Math.clamp(raw, Math.min(margin, maxX), maxX);
	}

	/** Resolves the top-left screen Y coordinate for an element of height {@code h} inside {@code margin}. */
	public float resolveY(final int screenHeight, final float h, final int margin) {
		float usable = Math.max(0.0F, screenHeight - margin * 2.0F - h);
		float raw = margin + usable * this.anchor.ay + this.offsetY;
		float maxY = Math.max(margin, screenHeight - margin - h);
		return Math.clamp(raw, Math.min(margin, maxY), maxY);
	}

	/** Updates anchor + pixel offset from a dragged screen position {@code (left, top)}. */
	public void setFromScreen(final double left, final double top, final float w, final float h, final int screenW, final int screenH, final int margin) {
		double usableW = Math.max(1.0, screenW - margin * 2.0 - w);
		double usableH = Math.max(1.0, screenH - margin * 2.0 - h);
		double fracX = Math.clamp((left - margin) / usableW, 0.0, 1.0);
		double fracY = Math.clamp((top - margin) / usableH, 0.0, 1.0);
		Anchor chosen = Anchor.nearest(fracX, fracY);
		double baseX = margin + usableW * chosen.ax;
		double baseY = margin + usableH * chosen.ay;
		this.anchor = chosen;
		this.offsetX = (int) Math.round(left - baseX);
		this.offsetY = (int) Math.round(top - baseY);
	}

	@Override
	public void reset() {
		this.anchor = this.defaultAnchor;
		this.offsetX = this.defaultOffsetX;
		this.offsetY = this.defaultOffsetY;
		this.scale = this.defaultScale;
	}

	/**
	 * Whether this card still sits in its default spot in the top-left column. Those cards stack by their real
	 * heights (a two-line clock pushes the rest down) instead of by their fixed default offsets.
	 */
	public boolean inDefaultStack() {
		return this.defaultAnchor == Anchor.TOP_LEFT && this.defaultOffsetX == 0 && this.isDefault();
	}

	/** Where this card comes in the default top-left stack. */
	public int defaultOffsetY() {
		return this.defaultOffsetY;
	}

	@Override
	public boolean isDefault() {
		return this.anchor == this.defaultAnchor
			&& this.offsetX == this.defaultOffsetX
			&& this.offsetY == this.defaultOffsetY
			&& Double.compare(this.scale, this.defaultScale) == 0;
	}

	@Override
	public JsonElement toJson() {
		JsonObject json = new JsonObject();
		json.add("anchor", new JsonPrimitive(this.anchor.name()));
		json.add("ox", new JsonPrimitive(this.offsetX));
		json.add("oy", new JsonPrimitive(this.offsetY));
		json.add("scale", new JsonPrimitive(this.scale));
		return json;
	}

	@Override
	public void fromJson(final JsonElement json) {
		if (json instanceof JsonObject object) {
			if (object.get("anchor") instanceof JsonPrimitive a && a.isString()) {
				try {
					this.anchor = Anchor.valueOf(a.getAsString());
				} catch (IllegalArgumentException ignored) {
					this.anchor = this.defaultAnchor;
				}
				if (object.get("ox") instanceof JsonPrimitive ox && ox.isNumber()) {
					this.offsetX = ox.getAsInt();
				}
				if (object.get("oy") instanceof JsonPrimitive oy && oy.isNumber()) {
					this.offsetY = oy.getAsInt();
				}
			}
			// Legacy v1/v2 fractional {x, y} configs automatically adopt the clean v3 non-overlapping default anchors,
			// while preserving any custom scale the user set.
			if (object.get("scale") instanceof JsonPrimitive s && s.isNumber()) {
				this.setScale(s.getAsDouble());
			}
		}
	}
}
