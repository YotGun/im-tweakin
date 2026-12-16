package dev.yotgun.imtweakin.client.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import dev.yotgun.imtweakin.client.gui.widget.SettingSlider;
import java.util.List;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/** A number picked with a vanilla-style slider. Stored as a double; use {@link #getInt()} for whole numbers. */
public final class SliderSetting extends Setting {
	private final double defaultValue;
	private final double min;
	private final double max;
	private final double step;
	private final ValueFormat format;
	private double value;

	SliderSetting(final Module module, final String id, final double defaultValue, final double min, final double max, final double step, final ValueFormat format) {
		super(module, id);
		this.min = min;
		this.max = max;
		this.step = step;
		this.format = format;
		this.defaultValue = this.clampAndSnap(defaultValue);
		this.value = this.defaultValue;
	}

	public double get() {
		return this.value;
	}

	public float getFloat() {
		return (float) this.value;
	}

	public int getInt() {
		return (int) Math.round(this.value);
	}

	public void set(final double value) {
		this.value = this.clampAndSnap(value);
	}

	public Component label() {
		return this.format.format(this.displayName(), this.value);
	}

	/** Maps the value to the 0–1 position of the slider handle. */
	public double toSlider() {
		return this.max == this.min ? 0.0 : (this.value - this.min) / (this.max - this.min);
	}

	public void setFromSlider(final double slider) {
		this.set(Mth.lerp(slider, this.min, this.max));
	}

	private double clampAndSnap(final double value) {
		double snapped = this.step > 0.0 ? this.min + Math.round((value - this.min) / this.step) * this.step : value;
		// Round off floating point noise such as 0.30000000000000004.
		snapped = Math.round(snapped * 1_000_000.0) / 1_000_000.0;
		return Math.clamp(snapped, this.min, this.max);
	}

	@Override
	public void reset() {
		this.value = this.defaultValue;
	}

	@Override
	public JsonElement toJson() {
		return new JsonPrimitive(this.value);
	}

	@Override
	public void fromJson(final JsonElement json) {
		if (json.isJsonPrimitive() && json.getAsJsonPrimitive().isNumber()) {
			this.set(json.getAsDouble());
		}
	}

	@Override
	public List<AbstractWidget> createWidgets(final Screen parent) {
		return List.of(new SettingSlider(this, 150));
	}
}
