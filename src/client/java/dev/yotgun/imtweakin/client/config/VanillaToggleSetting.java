package dev.yotgun.imtweakin.client.config;

import com.google.gson.JsonElement;
import java.util.List;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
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
		Tooltip tooltip = this.tooltip();
		return List.of(
			CycleButton.onOffBuilder(this.getter.getAsBoolean())
				.withTooltip(v -> tooltip)
				.create(0, 0, 150, 20, this.displayName(), (button, v) -> {
					this.setter.accept(v);
					Minecraft.getInstance().options.save();
				})
		);
	}
}
