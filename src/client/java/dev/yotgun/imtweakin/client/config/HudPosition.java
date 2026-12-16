package dev.yotgun.imtweakin.client.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import java.util.List;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;

/**
 * Where a HUD element sits on screen. Edited in the HUD editor, not in the module's options screen.
 *
 * <p>{@code x} and {@code y} are fractions of the free space ({@code screen size - element size}), so
 * 0 is the left/top edge, 1 the right/bottom edge and 0.5 the centre. Elements therefore stay on screen
 * at every window size and GUI scale, and an element at the right edge grows to the left.
 */
public final class HudPosition extends Setting {
	public static final double MIN_SCALE = 0.5;
	public static final double MAX_SCALE = 3.0;

	private final double defaultX;
	private final double defaultY;
	private double x;
	private double y;
	private double scale = 1.0;

	HudPosition(final Module module, final double defaultX, final double defaultY) {
		super(module, "position");
		this.defaultX = defaultX;
		this.defaultY = defaultY;
		this.x = defaultX;
		this.y = defaultY;
	}

	public double x() {
		return this.x;
	}

	public double y() {
		return this.y;
	}

	public double scale() {
		return this.scale;
	}

	public void set(final double x, final double y) {
		this.x = Math.clamp(x, 0.0, 1.0);
		this.y = Math.clamp(y, 0.0, 1.0);
	}

	public void setScale(final double scale) {
		this.scale = Math.clamp(scale, MIN_SCALE, MAX_SCALE);
	}

	@Override
	public void reset() {
		this.x = this.defaultX;
		this.y = this.defaultY;
		this.scale = 1.0;
	}

	@Override
	public JsonElement toJson() {
		JsonObject json = new JsonObject();
		json.add("x", new JsonPrimitive(this.x));
		json.add("y", new JsonPrimitive(this.y));
		json.add("scale", new JsonPrimitive(this.scale));
		return json;
	}

	@Override
	public void fromJson(final JsonElement json) {
		if (json instanceof JsonObject object) {
			if (object.get("x") instanceof JsonPrimitive p && p.isNumber() && object.get("y") instanceof JsonPrimitive q && q.isNumber()) {
				this.set(p.getAsDouble(), q.getAsDouble());
			}

			if (object.get("scale") instanceof JsonPrimitive s && s.isNumber()) {
				this.setScale(s.getAsDouble());
			}
		}
	}

	/** No widgets: the HUD editor moves and resizes elements. */
	@Override
	public List<AbstractWidget> createWidgets(final Screen parent) {
		return List.of();
	}
}
