package dev.yotgun.imtweakin.client.gui.widget;

import java.util.function.IntSupplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

/** Large swatch showing the color currently being edited. Not interactive. */
public final class ColorPreview extends AbstractWidget {
	private final IntSupplier color;

	public ColorPreview(final IntSupplier color) {
		super(0, 0, 150, 20, Component.empty());
		this.color = color;
		this.active = false;
	}

	@Override
	protected void extractWidgetRenderState(final GuiGraphicsExtractor graphics) {
		ColorSwatch.draw(graphics, this.getX(), this.getY(), this.getWidth(), this.getHeight(), this.color.getAsInt());
	}

	@Override
	protected void updateWidgetNarration(final NarrationElementOutput output) {
	}
}
