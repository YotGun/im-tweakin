package dev.yotgun.imtweakin.client.gui;

import dev.yotgun.imtweakin.client.config.Category;
import dev.yotgun.imtweakin.client.config.Module;
import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.config.Setting;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Lists every module of one category: an on/off button per module, plus an "Options..." button when the
 * module has settings. Modules that only show vanilla options (e.g. FOV Effects) are shown inline.
 */
public final class CategoryScreen extends TweakScreen {
	private final Category category;
	private final Map<Module, CycleButton<Boolean>> toggles = new IdentityHashMap<>();

	public CategoryScreen(final Screen lastScreen, final Category category) {
		super(lastScreen, category.displayName());
		this.category = category;
	}

	@Override
	protected void addOptions() {
		this.toggles.clear();
		for (Module module : Modules.in(this.category)) {
			if (!module.hasToggle()) {
				List<AbstractWidget> widgets = new ArrayList<>();
				for (Setting setting : module.settings()) {
					widgets.addAll(setting.createWidgets(this));
				}

				this.addRows(widgets);
				continue;
			}

			Tooltip tooltip = module.tooltip();
			CycleButton<Boolean> toggle = CycleButton.onOffBuilder(module.enabled())
				.withTooltip(value -> tooltip)
				.create(0, 0, 150, 20, module.displayName(), (button, value) -> module.setEnabled(value));
			this.toggles.put(module, toggle);

			if (module.settings().isEmpty()) {
				this.addRows(List.of(toggle));
			} else {
				Button options = Button.builder(Component.translatable("imtweakin.gui.module_options"), button -> this.minecraft.gui.setScreen(new ModuleScreen(this, module)))
					.build();
				this.addRows(List.of(toggle, options));
			}
		}
	}

	@Override
	public void tick() {
		super.tick();
		// Keep buttons in sync when a module is toggled from its own screen or by a preset.
		this.toggles.forEach((module, toggle) -> {
			if (toggle.getValue() != module.enabled()) {
				toggle.setValue(module.enabled());
			}
		});
	}
}
