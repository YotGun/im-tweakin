package dev.yotgun.imtweakin.client.gui.menu;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;

/**
 * A piece of a menu page (a title, a grid of features, a card of settings, ...). Pages are a vertical stack of
 * blocks that is laid out again every frame, which keeps scrolling and resizing trivial.
 */
abstract class Block {
	protected final Font font = Minecraft.getInstance().font;
	/** The widgets inside this block; the screen registers them for input and draws them. */
	final List<AbstractWidget> widgets = new ArrayList<>();
	int x;
	int y;
	int width;
	int height;

	/** Places the block and its widgets; returns its height. */
	final int place(final int x, final int y, final int width) {
		this.x = x;
		this.y = y;
		this.width = width;
		this.height = this.layout();
		return this.height;
	}

	/** Positions the widgets for the current {@link #x}, {@link #y} and {@link #width}; returns the height. */
	protected abstract int layout();

	/** Draws everything that isn't a widget (backgrounds, labels). Widgets are drawn afterwards by the screen. */
	void draw(final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY) {
	}

	/** Space below this block. */
	int gapAfter() {
		return 8;
	}

	protected final <W extends AbstractWidget> W add(final W widget) {
		this.widgets.add(widget);
		return widget;
	}
}
