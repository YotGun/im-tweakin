package dev.yotgun.imtweakin.client.gui.ui;

import java.util.function.IntSupplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/**
 * A small square button showing only a glyph (close, reset, delete, ...). Its name shows as a tooltip on hover
 * and is read by the narrator, so the glyph never has to be guessed.
 */
public final class IconButton extends UiWidget {
	private Glyph glyph;
	private final Runnable action;
	private @Nullable IntSupplier color;
	private boolean backed;

	public IconButton(final Glyph glyph, final Component name, final int size, final Runnable action) {
		super(size, size, name);
		this.glyph = glyph;
		this.action = action;
		this.setDescription(this::getMessage);
	}

	public void setGlyph(final Glyph glyph) {
		this.glyph = glyph;
	}

	/** Overrides the glyph colour, e.g. to show a waypoint's colour. */
	public IconButton color(final IntSupplier color) {
		this.color = color;
		return this;
	}

	/** Gives the button a solid panel behind it, for when it sits on something colourful like the seed map. */
	public IconButton backed() {
		this.backed = true;
		return this;
	}

	@Override
	protected void onPress() {
		this.action.run();
	}

	@Override
	protected void draw(final GuiGraphicsExtractor graphics, final float hover) {
		if (this.backed) {
			Draw.round(graphics, this.getX() - 1, this.getY() - 1, this.width + 2, this.height + 2, Theme.fade(Theme.PANEL, 0.92F), 3);
		}

		Draw.round(graphics, this.getX(), this.getY(), this.width, this.height, Theme.fade(Theme.SURFACE_HOVER, hover), 2);
		int tint = this.color != null && this.active ? this.color.getAsInt() : this.labelColor(hover);
		this.glyph.drawCentered(graphics, this.getX(), this.getY(), this.width, this.height, tint);
	}
}
