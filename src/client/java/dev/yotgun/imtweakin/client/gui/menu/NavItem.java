package dev.yotgun.imtweakin.client.gui.menu;

import dev.yotgun.imtweakin.client.gui.ui.Draw;
import dev.yotgun.imtweakin.client.gui.ui.Icon;
import dev.yotgun.imtweakin.client.gui.ui.Theme;
import dev.yotgun.imtweakin.client.gui.ui.UiWidget;
import java.util.function.BooleanSupplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/**
 * A sidebar entry. The selected one sits on a lighter surface with bright text; the rest are muted. No coloured
 * bar on the side: the surface alone shows where you are.
 */
final class NavItem extends UiWidget {
	private final Icon icon;
	private final BooleanSupplier selected;
	private final Runnable action;

	NavItem(final Component name, final Icon icon, final BooleanSupplier selected, final Runnable action) {
		super(100, 18, name);
		this.icon = icon;
		this.selected = selected;
		this.action = action;
	}

	@Override
	protected void onPress() {
		this.action.run();
	}

	@Override
	protected void draw(final GuiGraphicsExtractor graphics, final float hover) {
		boolean selected = this.selected.getAsBoolean();
		int background = selected ? Theme.SURFACE_SELECTED : Theme.fade(Theme.SURFACE, hover);
		Draw.round(graphics, this.getX(), this.getY(), this.width, this.height, background, 2);
		int iconY = this.getY() + (this.height - 16) / 2;
		if (this.width < 40) {
			// Icon only (the menu's compact footer); the name shows as a tooltip.
			this.icon.draw(graphics, this.getX() + (this.width - 16) / 2, iconY);
			return;
		}

		this.icon.draw(graphics, this.getX() + 3, iconY);
		int color = selected ? Theme.TEXT : Theme.mix(Theme.TEXT_MUTED, Theme.TEXT, hover);
		Draw.clipped(graphics, this.font, this.getMessage(), this.getX() + 24, this.getY() + (this.height - 8) / 2, this.width - 27, color);
	}
}
