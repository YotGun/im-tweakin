package dev.yotgun.imtweakin.client.config;

import com.google.gson.JsonElement;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import org.jspecify.annotations.Nullable;

/**
 * Shows a vanilla on/off value that has no options-screen button of its own (e.g. "pause on lost focus",
 * normally only reachable with F3 + P). Like {@link VanillaOptionSetting}, the value stays in options.txt.
 */
public final class VanillaToggleSetting extends Setting {
	private final BooleanSupplier getter;
	private final BooleanConsumer setter;

	@FunctionalInterface
	public interface BooleanConsumer {
		void accept(boolean value);
	}

	VanillaToggleSetting(final Module module, final String id, final BooleanSupplier getter, final BooleanConsumer setter) {
		super(module, id);
		this.getter = getter;
		this.setter = setter;
	}

	public boolean get() {
		return this.getter.getAsBoolean();
	}

	/** Changes the vanilla value and saves options.txt right away. */
	public void set(final boolean value) {
		this.setter.accept(value);
		Minecraft.getInstance().options.save();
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
