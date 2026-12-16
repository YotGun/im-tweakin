package dev.yotgun.imtweakin.client.gui;

import dev.yotgun.imtweakin.client.config.ConfigManager;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/**
 * Base for all of the mod's settings screens. Extends vanilla's {@link OptionsSubScreen}, so the title,
 * scrolling list, footer, background and sounds are exactly the same as Minecraft's own options screens.
 */
public abstract class TweakScreen extends OptionsSubScreen {
	private final List<AbstractWidget> rowWidgets = new ArrayList<>();

	protected TweakScreen(final @Nullable Screen lastScreen, final Component title) {
		super(lastScreen, Minecraft.getInstance().options, title);
	}

	/**
	 * Adds half-width widgets to the list, two per row. A single widget gets a full-width row, matching how
	 * vanilla lays out lone options.
	 */
	protected void addRows(final List<AbstractWidget> widgets) {
		if (widgets.size() == 1) {
			this.list.addBig(this.track(widgets.getFirst()));
			return;
		}

		for (int i = 0; i < widgets.size(); i += 2) {
			AbstractWidget left = this.track(widgets.get(i));
			AbstractWidget right = i + 1 < widgets.size() ? this.track(widgets.get(i + 1)) : null;
			this.list.addSmall(left, right);
		}
	}

	protected <W extends AbstractWidget> W track(final W widget) {
		this.rowWidgets.add(widget);
		return widget;
	}

	@Override
	protected void rebuildWidgets() {
		this.rowWidgets.clear();
		this.layout.removeChildren();
		super.rebuildWidgets();
	}

	@Override
	public void removed() {
		// Vanilla sliders added as plain widgets wait ~0.6s before applying; apply them now so nothing is lost.
		for (AbstractWidget widget : this.rowWidgets) {
			if (widget instanceof OptionInstance.OptionInstanceSliderButton<?> slider) {
				slider.applyUnsavedValue();
			}
		}

		super.removed();
		ConfigManager.save();
	}
}
