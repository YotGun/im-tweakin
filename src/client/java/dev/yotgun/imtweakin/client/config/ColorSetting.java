package dev.yotgun.imtweakin.client.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import dev.yotgun.imtweakin.client.gui.widget.ColorButton;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;

/** An ARGB color picked with the color picker screen. Saved as "#AARRGGBB". */
public final class ColorSetting extends Setting {
	private final int defaultValue;
	private final boolean hasAlpha;
	private int value;

	ColorSetting(final Module module, final String id, final int defaultValue, final boolean hasAlpha) {
		super(module, id);
		this.hasAlpha = hasAlpha;
		this.defaultValue = hasAlpha ? defaultValue : defaultValue | 0xFF000000;
		this.value = this.defaultValue;
	}

	/** The color as ARGB. Always fully opaque if this setting has no alpha. */
	public int get() {
		return this.value;
	}

	public void set(final int argb) {
		this.value = this.hasAlpha ? argb : argb | 0xFF000000;
	}

	public int defaultValue() {
		return this.defaultValue;
	}

	/** Whether the alpha channel is editable (shown as a "Strength"/"Opacity" slider in the picker). */
	public boolean hasAlpha() {
		return this.hasAlpha;
	}

	public static String toHex(final int argb, final boolean withAlpha) {
		return withAlpha ? String.format(Locale.ROOT, "#%08X", argb) : String.format(Locale.ROOT, "#%06X", argb & 0xFFFFFF);
	}

	/** Parses "#RRGGBB", "#AARRGGBB" (with or without "#"). Returns {@code null} if invalid. */
	public static Integer parseHex(final String text, final int currentAlpha) {
		String hex = text.trim();
		if (hex.startsWith("#")) {
			hex = hex.substring(1);
		}

		if (hex.length() != 6 && hex.length() != 8) {
			return null;
		}

		try {
			long parsed = Long.parseLong(hex, 16);
			return hex.length() == 6 ? (currentAlpha << 24) | (int) parsed : (int) parsed;
		} catch (NumberFormatException e) {
			return null;
		}
	}

	@Override
	public void reset() {
		this.value = this.defaultValue;
	}

	@Override
	public JsonElement toJson() {
		return new JsonPrimitive(toHex(this.value, true));
	}

	@Override
	public void fromJson(final JsonElement json) {
		if (json.isJsonPrimitive()) {
			Integer parsed = parseHex(json.getAsString(), 0xFF);
			if (parsed != null) {
				this.set(parsed);
			}
		}
	}

	@Override
	public List<AbstractWidget> createWidgets(final Screen parent) {
		return List.of(new ColorButton(this, parent, 150));
	}
}
