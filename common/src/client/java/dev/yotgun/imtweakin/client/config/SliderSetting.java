package dev.yotgun.imtweakin.client.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/** A number picked with a slider. Stored as a double; use {@link #getInt()} for whole numbers. */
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

	/** The value as shown next to the slider, e.g. "50%" or "4 blocks". */
	public Component valueText() {
		return this.format.value(this.value);
	}

	/** The text the value would have at slider position {@code slider} (0–1), to size the slider's label. */
	public Component valueTextAt(final double slider) {
		return this.format.value(this.clampAndSnap(Mth.lerp(slider, this.min, this.max)));
	}

	/** One step as a fraction of the slider, for the arrow keys. At least 1% so huge ranges still move. */
	public double sliderStep() {
		return this.max == this.min ? 1.0 : this.step / (this.max - this.min);
	}

	/** Maps the value to the 0–1 position of the slider handle. */
	public double toSlider() {
		return this.max == this.min ? 0.0 : (this.value - this.min) / (this.max - this.min);
	}

	public void setFromSlider(final double slider) {
		this.set(Mth.lerp(slider, this.min, this.max));
	}

	/** Parses a user-typed value (e.g. "75%", "4.5", "12") into this slider's domain and snaps/clamps it. */
	public boolean parseAndSet(final String raw) {
		if (raw == null || raw.isBlank()) {
			return false;
		}
		String cleaned = raw.trim();
		if (cleaned.endsWith("%")) {
			cleaned = cleaned.substring(0, cleaned.length() - 1).trim();
		}
		// "4,5" is how much of the world writes 4.5; in a whole number a comma can only group thousands.
		cleaned = this.format == ValueFormat.INTEGER ? cleaned.replace(",", "") : cleaned.replace(',', '.');
		try {
			double parsed = Double.parseDouble(cleaned);
			if (!Double.isFinite(parsed)) {
				return false;
			}
			if (this.format == ValueFormat.PERCENT || this.format == ValueFormat.PERCENT_OR_OFF) {
				parsed /= 100.0;
			}
			this.set(parsed);
			return true;
		} catch (NumberFormatException ignored) {
			return false;
		}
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
	public boolean isDefault() {
		return this.value == this.defaultValue;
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
}
