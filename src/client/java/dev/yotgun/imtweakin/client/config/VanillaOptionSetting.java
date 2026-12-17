package dev.yotgun.imtweakin.client.config;

import com.google.gson.JsonElement;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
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

	/** The vanilla option this setting shows. */
	public OptionInstance<?> option() {
		return this.option.apply(Minecraft.getInstance().options);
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
}
