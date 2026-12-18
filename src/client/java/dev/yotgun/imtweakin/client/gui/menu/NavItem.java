package dev.yotgun.imtweakin.client.gui.menu;

import dev.yotgun.imtweakin.client.gui.ui.Anim;
import dev.yotgun.imtweakin.client.gui.ui.Draw;
import dev.yotgun.imtweakin.client.gui.ui.Icon;
import dev.yotgun.imtweakin.client.gui.ui.Theme;
import dev.yotgun.imtweakin.client.gui.ui.UiWidget;
import java.util.function.BooleanSupplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/** A sidebar entry with a smoothly animated selection surface. */
final class NavItem extends UiWidget {
	private final Icon icon;
	private final BooleanSupplier selected;
	private final Runnable action;
	private final Anim activeAnim;

	NavItem(final Component name, final Icon icon, final BooleanSupplier selected, final Runnable action) {
		super(100, 18, name);
		this.icon = icon;
		this.selected = selected;
		this.action = action;
		this.activeAnim = new Anim(18.0F, selected.getAsBoolean() ? 1.0F : 0.0F);
	}

	@Override
	protected void onPress() {
		this.action.run();
	}

	@Override
	protected void draw(final GuiGraphicsExtractor graphics, final float hover) {
		boolean isSelected = this.selected.getAsBoolean();
		this.activeAnim.target(isSelected);
		float sel = this.activeAnim.get();

		int hoverBg = Theme.fade(Theme.SURFACE, hover);
		int background = sel > 0.01F ? Theme.mix(hoverBg, Theme.SURFACE_SELECTED, sel) : hoverBg;
		Draw.round(graphics, this.getX(), this.getY(), this.width, this.height, background, 2);

		int iconY = this.getY() + (this.height - 16) / 2;
		if (this.width < 40) {
			// Icon only (the menu's compact footer); the name shows as a tooltip.
			this.icon.draw(graphics, this.getX() + (this.width - 16) / 2, iconY);
			return;
		}

		this.icon.draw(graphics, this.getX() + 4, iconY);
		int color = Theme.mix(Theme.TEXT_MUTED, Theme.TEXT, Math.max(sel, hover));
		Draw.clipped(graphics, this.font, this.getMessage(), this.getX() + 24, this.getY() + (this.height - 8) / 2, this.width - 27, color);
	}
}
