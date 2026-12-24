package dev.yotgun.imtweakin.client.gui.menu;

import dev.yotgun.imtweakin.client.config.BoolSetting;
import dev.yotgun.imtweakin.client.config.ChoiceSetting;
import dev.yotgun.imtweakin.client.config.ColorSetting;
import dev.yotgun.imtweakin.client.config.ConfigManager;
import dev.yotgun.imtweakin.client.config.Setting;
import dev.yotgun.imtweakin.client.config.SliderSetting;
import dev.yotgun.imtweakin.client.config.TextSetting;
import dev.yotgun.imtweakin.client.config.VanillaOptionSetting;
import dev.yotgun.imtweakin.client.config.VanillaToggleSetting;
import dev.yotgun.imtweakin.client.gui.ui.ChoiceWidget;
import dev.yotgun.imtweakin.client.gui.ui.ColorSwatch;
import dev.yotgun.imtweakin.client.gui.ui.DropdownWidget;
import dev.yotgun.imtweakin.client.gui.ui.SliderWidget;
import dev.yotgun.imtweakin.client.gui.ui.SwitchWidget;
import dev.yotgun.imtweakin.client.gui.ui.TextField;
import dev.yotgun.imtweakin.client.mixin.OptionInstanceAccessor;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.jspecify.annotations.Nullable;

/** Picks the right control for each kind of setting. */
final class Controls {
	private Controls() {
	}

	/** The control for {@code setting}, or {@code null} for settings edited elsewhere (HUD positions). */
	static @Nullable AbstractWidget create(final Setting setting, final int width, final Consumer<ColorSwatch> openColor, final Consumer<DropdownWidget> openDropdown) {
		Component name = setting.displayName();
		if (setting instanceof BoolSetting bool) {
			return new SwitchWidget(name, bool::get, bool::set);
		}

		if (setting instanceof SliderSetting slider) {
			return new SliderWidget(name, new SliderWidget.Model() {
				@Override
				public double position() {
					return slider.toSlider();
				}

				@Override
				public void setPosition(final double position) {
					slider.setFromSlider(position);
				}

				@Override
				public double step() {
					return slider.sliderStep();
				}

				@Override
				public Component valueText() {
					return slider.valueText();
				}

				@Override
				public Component valueTextAt(final double position) {
					return slider.valueTextAt(position);
				}

				@Override
				public boolean supportsText() {
					return true;
				}

				@Override
				public boolean parseText(final String typed) {
					return slider.parseAndSet(typed);
				}

				@Override
				public void released() {
					ConfigManager.save();
				}
			}, width);
		}

		if (setting instanceof ChoiceSetting<?> choice) {
			return choice(name, choice, width);
		}

		if (setting instanceof ColorSetting color) {
			return new ColorSwatch(color, width, openColor);
		}

		if (setting instanceof TextSetting text && text.multi()) {
			return DropdownWidget.multi(name, text::options, text::picked, text::contains, text::toggle, text::optionName, width, openDropdown);
		}

		if (setting instanceof TextSetting text && text.options() != null) {
			return new DropdownWidget(name, text::options, text::get, text::set, text::optionName, width, openDropdown);
		}

		if (setting instanceof TextSetting text) {
			TextField field = new TextField(name, text.maxLength()).hint(text.hint());
			field.setValue(text.get());
			field.setResponder(text::set);
			return field.startWhenIdle();
		}

		if (setting instanceof VanillaToggleSetting toggle) {
			return new SwitchWidget(name, toggle::get, toggle::set);
		}

		if (setting instanceof VanillaOptionSetting vanilla) {
			return vanilla(name, vanilla.option(), width);
		}

		return null;
	}

	private static <E extends Enum<E>> ChoiceWidget<E> choice(final Component name, final ChoiceSetting<E> setting, final int width) {
		return new ChoiceWidget<>(name, setting.values(), setting::get, setting::set, ChoiceSetting::valueName, width);
	}

	// ---- Vanilla options ----

	/** Shows a vanilla option with our controls, saving options.txt after each change like vanilla does. */
	@SuppressWarnings("unchecked")
	private static <T> @Nullable AbstractWidget vanilla(final Component name, final OptionInstance<T> option, final int width) {
		OptionInstanceAccessor accessor = (OptionInstanceAccessor) (Object) option;
		Function<T, Component> text = value -> valueOnly(accessor.imtweakin$valueText().apply(value), accessor.imtweakin$caption());
		OptionInstance.ValueSet<T> values = option.values();

		if (values instanceof OptionInstance.SliderableValueSet<T> slider) {
			return new SliderWidget(name, new SliderWidget.Model() {
				@Override
				public double position() {
					return slider.toSliderValue(option.get());
				}

				@Override
				public void setPosition(final double position) {
					option.set(slider.fromSliderValue(position));
				}

				@Override
				public double step() {
					return 0.01;
				}

				@Override
				public Component valueText() {
					return text.apply(option.get());
				}

				@Override
				public Component valueTextAt(final double position) {
					return text.apply(slider.fromSliderValue(position));
				}

				@Override
				public void released() {
					Minecraft.getInstance().options.save();
				}
			}, width);
		}

		if (values instanceof OptionInstance.CycleableValueSet<T> cycle) {
			List<T> list = cycle.valueListSupplier().getSelectedList();
			if (option.get() instanceof Boolean) {
				OptionInstance<Boolean> bool = (OptionInstance<Boolean>) option;
				Function<Boolean, Component> boolText = (Function<Boolean, Component>) text;
				if (boolText.apply(true).getString().equals(CommonComponents.OPTION_ON.getString())) {
					return new SwitchWidget(name, bool::get, value -> {
						bool.set(value);
						Minecraft.getInstance().options.save();
					});
				}

				// e.g. Hold / Toggle: off first, like a switch.
				list = (List<T>) List.of(Boolean.FALSE, Boolean.TRUE);
			}

			return new ChoiceWidget<>(name, list, option::get, value -> {
				option.set(value);
				Minecraft.getInstance().options.save();
			}, text, width);
		}

		return null;
	}

	/** Vanilla writes values as "FOV Effects: 50%"; the row already shows the name, so keep only "50%". */
	private static Component valueOnly(final Component full, final Component caption) {
		if (full.getContents() instanceof TranslatableContents translatable && translatable.getArgs().length == 2) {
			Object value = translatable.getArgs()[1];
			Component valueText = value instanceof Component component ? component : Component.literal(String.valueOf(value));
			switch (translatable.getKey()) {
				case "options.generic_value" -> {
					return valueText;
				}
				case "options.percent_value" -> {
					return Component.translatable("imtweakin.unit.percent", valueText);
				}
				default -> {
				}
			}
		}

		String prefix = caption.getString() + ": ";
		String string = full.getString();
		return string.startsWith(prefix) ? Component.literal(string.substring(prefix.length())) : full;
	}
}
