package dev.yotgun.imtweakin.client.gui;

import dev.yotgun.imtweakin.client.config.Module;
import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.config.Setting;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.debug.DebugOptionsScreen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/** All settings of one module, with the module's on/off button at the top. */
public final class ModuleScreen extends TweakScreen {
	private final Module module;
	private final List<SettingWidgets> settingWidgets = new ArrayList<>();

	private record SettingWidgets(Setting setting, List<AbstractWidget> widgets) {
	}

	public ModuleScreen(final Screen lastScreen, final Module module) {
		super(lastScreen, module.displayName());
		this.module = module;
	}

	@Override
	protected void addOptions() {
		this.settingWidgets.clear();
		if (!this.module.isImplemented()) {
			this.list.addHeader(Component.translatable("imtweakin.gui.not_implemented").withStyle(ChatFormatting.GRAY));
		}

		if (this.module.hasToggle()) {
			Tooltip tooltip = this.module.tooltip();
			this.addRows(List.of(
				CycleButton.onOffBuilder(this.module.enabled())
					.withTooltip(value -> tooltip)
					.create(0, 0, 310, 20, Component.translatable("imtweakin.gui.enabled"), (button, value) -> this.module.setEnabled(value))
			));
		}

		if (this.module.hudPosition() != null) {
			this.addRows(List.of(Button.builder(
				Component.translatable("imtweakin.gui.open", Component.translatable("imtweakin.gui.hud_layout")),
				button -> this.minecraft.gui.setScreen(new HudEditorScreen(this))
			).width(310).build()));
		}

		if (this.module == Modules.CHUNK_BORDERS) {
			this.addRows(List.of(Button.builder(
				Component.translatable("imtweakin.gui.open", Component.translatable("imtweakin.gui.seed_map")),
				button -> this.minecraft.gui.setScreen(new SeedMapScreen(this))
			).width(310).build()));
		}

		if (this.module == Modules.WAYPOINTS) {
			this.addRows(List.of(Button.builder(
				Component.translatable("imtweakin.gui.open", Component.translatable("imtweakin.waypoints.title")),
				button -> this.minecraft.gui.setScreen(new WaypointScreen(this))
			).width(310).build()));
		}

		if (this.module == Modules.BETTER_F3) {
			// Our entries are switched on in vanilla's own Debug Options screen, like every other F3 entry.
			this.addRows(List.of(Button.builder(
				Component.translatable("imtweakin.gui.open", Component.translatable("debug.options.title")),
				button -> this.minecraft.gui.setScreen(new DebugOptionsScreen() {
					@Override
					public void onClose() {
						this.minecraft.gui.setScreen(ModuleScreen.this);
					}
				})
			).width(310).build()));
		}

		List<AbstractWidget> halfWidth = new ArrayList<>();
		for (Setting setting : this.module.settings()) {
			List<AbstractWidget> widgets = setting.createWidgets(this);
			if (widgets.isEmpty()) {
				continue; // e.g. the HUD position, which is edited in the HUD editor
			}

			this.settingWidgets.add(new SettingWidgets(setting, widgets));
			if (widgets.size() == 1) {
				halfWidth.add(widgets.getFirst());
			} else {
				// A full-row setting (label + text box) ends the current pair of half-width widgets.
				this.addPairs(halfWidth);
				halfWidth.clear();
				this.list.addSmall(this.track(widgets.get(0)), this.track(widgets.get(1)));
			}
		}

		this.addPairs(halfWidth);
		this.updateActiveStates();
	}

	private void addPairs(final List<AbstractWidget> widgets) {
		for (int i = 0; i < widgets.size(); i += 2) {
			this.list.addSmall(this.track(widgets.get(i)), i + 1 < widgets.size() ? this.track(widgets.get(i + 1)) : null);
		}
	}

	@Override
	protected void addFooter() {
		LinearLayout footer = this.layout.addToFooter(LinearLayout.horizontal().spacing(8));
		footer.addChild(Button.builder(Component.translatable("imtweakin.gui.reset"), button -> {
			for (Setting setting : this.module.settings()) {
				setting.reset();
			}

			this.rebuildWidgets();
		}).tooltip(Tooltip.create(Component.translatable("imtweakin.gui.reset.desc"))).build());
		footer.addChild(Button.builder(CommonComponents.GUI_DONE, button -> this.onClose()).build());
	}

	@Override
	public void tick() {
		super.tick();
		this.updateActiveStates();
	}

	/** Greys out settings that only matter for another setting's value (e.g. "Player Name" for "Player Skin"). */
	private void updateActiveStates() {
		for (SettingWidgets entry : this.settingWidgets) {
			boolean active = entry.setting().isActive();
			for (AbstractWidget widget : entry.widgets()) {
				if (widget instanceof StringWidget label) {
					// Labels can't be inactive, so grey the text the way vanilla greys disabled buttons.
					Component name = entry.setting().displayName();
					label.setMessage(active ? name : name.copy().withStyle(ChatFormatting.GRAY));
					continue;
				}

				widget.active = active;
				if (widget instanceof EditBox box) {
					box.setEditable(active);
				}
			}
		}
	}
}
