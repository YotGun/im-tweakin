package dev.yotgun.imtweakin.client.config;

import java.util.Locale;
import net.minecraft.client.Options;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/**
 * Turns a slider value into its label, e.g. "Height: 50%". Uses vanilla's own label formats
 * ({@code options.percent_value}, {@code options.generic_value}) so it matches the game's sliders.
 */
@FunctionalInterface
public interface ValueFormat {
	Component format(Component caption, double value);

	ValueFormat PERCENT = (caption, value) -> Component.translatable("options.percent_value", caption, (int) Math.round(value * 100.0));
	ValueFormat PERCENT_OR_OFF = (caption, value) -> value <= 0.0 ? Options.genericValueLabel(caption, CommonComponents.OPTION_OFF) : PERCENT.format(caption, value);
	ValueFormat INTEGER = (caption, value) -> Options.genericValueLabel(caption, (int) Math.round(value));
	ValueFormat DECIMAL = (caption, value) -> Options.genericValueLabel(caption, Component.literal(String.format(Locale.ROOT, "%.2f", value)));
	ValueFormat SECONDS = unit("seconds");
	ValueFormat BLOCKS = unit("blocks");
	ValueFormat DEGREES = unit("degrees");
	ValueFormat MULTIPLIER = unit("multiplier");

	/** A value followed by a unit from the lang file ({@code imtweakin.unit.<key>}), with trailing ".0" removed. */
	static ValueFormat unit(final String key) {
		return (caption, value) -> Options.genericValueLabel(caption, Component.translatable("imtweakin.unit." + key, trim(value)));
	}

	private static String trim(final double value) {
		double rounded = Math.round(value * 100.0) / 100.0;
		return rounded == Math.rint(rounded) ? Long.toString((long) rounded) : Double.toString(rounded);
	}
}
