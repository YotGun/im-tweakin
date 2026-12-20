package dev.yotgun.imtweakin.client.config;

import java.util.Locale;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/**
 * Turns a slider value into the text shown next to the slider, e.g. "50%" or "4 blocks". Units come from the
 * lang file ({@code imtweakin.unit.<key>}) so they can be translated.
 */
@FunctionalInterface
public interface ValueFormat {
	Component value(double value);

	ValueFormat PERCENT = value -> Component.translatable("imtweakin.unit.percent", (int) Math.round(value * 100.0));
	ValueFormat PERCENT_OR_OFF = value -> value <= 0.0 ? CommonComponents.OPTION_OFF : PERCENT.value(value);
	ValueFormat INTEGER = value -> Component.literal(Integer.toString((int) Math.round(value)));
	ValueFormat INTEGER_OR_OFF = value -> value <= 0.0 ? CommonComponents.OPTION_OFF : INTEGER.value(value);
	ValueFormat DECIMAL = value -> Component.literal(String.format(Locale.ROOT, "%.2f", value));
	ValueFormat SECONDS = unit("seconds");
	ValueFormat BLOCKS = unit("blocks");
	ValueFormat DEGREES = unit("degrees");
	ValueFormat MULTIPLIER = unit("multiplier");
	ValueFormat HEARTS = unit("hearts");
	ValueFormat TICKS = unit("ticks");
	ValueFormat PIXELS = unit("pixels");

	/** A value followed by a unit from the lang file ({@code imtweakin.unit.<key>}), with trailing ".0" removed. */
	static ValueFormat unit(final String key) {
		return value -> Component.translatable("imtweakin.unit." + key, trim(value));
	}

	private static String trim(final double value) {
		double rounded = Math.round(value * 100.0) / 100.0;
		return rounded == Math.rint(rounded) ? Long.toString((long) rounded) : Double.toString(rounded);
	}
}
