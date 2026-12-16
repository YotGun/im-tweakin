package dev.yotgun.imtweakin.client.gui;

import dev.yotgun.imtweakin.client.config.Category;
import dev.yotgun.imtweakin.client.config.Module;
import dev.yotgun.imtweakin.client.config.Presets;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.jspecify.annotations.Nullable;

/** The first screen: one button per category, the presets, and a shortcut to the key binds. */
public final class MainScreen extends TweakScreen {
	private static final SystemToast.SystemToastId PRESET_TOAST = new SystemToast.SystemToastId();

	public MainScreen(final @Nullable Screen lastScreen) {
		super(lastScreen, Component.translatable("imtweakin.gui.title"));
	}

	@Override
	protected void addOptions() {
		List<AbstractWidget> buttons = new ArrayList<>();
		for (Category category : Category.values()) {
			buttons.add(this.openButton(category.displayName(), () -> new CategoryScreen(this, category)));
		}

		Button hudLayout = Button.builder(Component.translatable("imtweakin.gui.open", Component.translatable("imtweakin.gui.hud_layout")), button -> {})
			.tooltip(Component.translatable("imtweakin.gui.not_implemented"))
			.build();
		hudLayout.active = false;
		buttons.add(hudLayout);
		this.addRows(buttons);

		this.list.addHeader(Component.translatable("imtweakin.gui.presets"));
		Button vanilla = Button.builder(Component.translatable("imtweakin.gui.preset.vanilla"), button -> this.confirmVanilla())
			.tooltip(Component.translatable("imtweakin.gui.preset.vanilla.desc"))
			.build();
		Button pvp = Button.builder(Component.translatable("imtweakin.gui.preset.pvp"), button -> this.applyPvp())
			.tooltip(this.pvpTooltip())
			.build();
		this.addRows(List.of(vanilla, pvp));
	}

	@Override
	protected void addFooter() {
		LinearLayout footer = this.layout.addToFooter(LinearLayout.horizontal().spacing(8));
		footer.addChild(Button.builder(Component.translatable("controls.keybinds"), button -> this.minecraft.gui.setScreen(new KeyBindsScreen(this, this.options))).build());
		footer.addChild(Button.builder(CommonComponents.GUI_DONE, button -> this.onClose()).build());
	}

	private Button openButton(final Component name, final java.util.function.Supplier<Screen> screen) {
		return Button.builder(Component.translatable("imtweakin.gui.open", name), button -> this.minecraft.gui.setScreen(screen.get())).build();
	}

	private void confirmVanilla() {
		this.minecraft.gui.setScreen(new ConfirmScreen(
			confirmed -> {
				if (confirmed) {
					Presets.applyVanilla();
					this.toast(Component.translatable("imtweakin.gui.preset.vanilla.done"));
				}

				this.minecraft.gui.setScreen(this);
			},
			Component.translatable("imtweakin.gui.preset.vanilla.confirm.title"),
			Component.translatable("imtweakin.gui.preset.vanilla.confirm.message")
		));
	}

	private void applyPvp() {
		Presets.applyPvp();
		this.toast(Component.translatable("imtweakin.gui.preset.pvp.done"));
	}

	private void toast(final Component message) {
		SystemToast.addOrUpdate(this.minecraft.gui.toastManager(), PRESET_TOAST, Component.translatable("imtweakin.gui.title"), message);
	}

	private Tooltip pvpTooltip() {
		MutableComponent text = Component.translatable("imtweakin.gui.preset.pvp.desc").append("\n");
		for (Module module : Presets.pvpModules()) {
			text.append(Component.literal("\n- ").append(module.displayName()).withStyle(ChatFormatting.GRAY));
		}

		return Tooltip.create(text);
	}
}
