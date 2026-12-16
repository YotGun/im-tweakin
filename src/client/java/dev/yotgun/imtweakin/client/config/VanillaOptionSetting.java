package dev.yotgun.imtweakin.client.config;

import com.google.gson.JsonElement;
import java.util.List;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import org.jspecify.annotations.Nullable;

/**
 * Shows one of Minecraft's own options (e.g. Accessibility → FOV Effects) in our menu. The value lives in
 * vanilla's options.txt, so there is only one source of truth and we never save or reset it ourselves.
 */
public final class VanillaOptionSetting extends Setting {
	private final Function<Options, OptionInstance<?>> option;

	VanillaOptionSetting(final Module module, final String id, final Function<Options, OptionInstance<?>> option) {
		super(module, id);
		this.option = option;
	}

	@Override
	public void reset() {
	}

	@Override
	public @Nullable JsonElement toJson() {
		return null;
	}

	@Override
	public void fromJson(final JsonElement json) {
	}

	@Override
	public List<AbstractWidget> createWidgets(final Screen parent) {
		Options options = Minecraft.getInstance().options;
		return List.of(this.option.apply(options).createButton(options, 0, 0, 150));
	}
}
