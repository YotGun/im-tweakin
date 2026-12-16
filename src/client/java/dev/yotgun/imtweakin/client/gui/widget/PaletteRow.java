package dev.yotgun.imtweakin.client.gui.widget;

import java.util.List;
import java.util.function.IntConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * A row of preset color buttons. Each one uses the vanilla button sprite (so resource packs restyle it)
 * with the color drawn inside, and shows the color's name as a tooltip.
 */
public final class PaletteRow extends AbstractWidget {
	private static final Identifier BUTTON = Identifier.withDefaultNamespace("widget/button");
	private static final Identifier BUTTON_HIGHLIGHTED = Identifier.withDefaultNamespace("widget/button_highlighted");
	private static final int GAP = 4;

	public record Preset(int rgb, Component name) {
	}

	private final List<Preset> presets;
	private final IntConsumer onPick;

	public PaletteRow(final List<Preset> presets, final IntConsumer onPick) {
		super(0, 0, 310, 20, Component.empty());
		this.presets = presets;
		this.onPick = onPick;
	}

	private int cellWidth() {
		return (this.getWidth() - GAP * (this.presets.size() - 1)) / this.presets.size();
	}

	private int indexAt(final double mouseX) {
		int cell = this.cellWidth();
		int relative = (int) mouseX - this.getX();
		int index = relative / (cell + GAP);
		boolean inGap = relative % (cell + GAP) >= cell;
		return index >= 0 && index < this.presets.size() && !inGap ? index : -1;
	}

	@Override
	protected void extractWidgetRenderState(final GuiGraphicsExtractor graphics) {
		int hovered = this.isHovered() ? this.indexAt(graphics.mouseX()) : -1;
		int cell = this.cellWidth();
		for (int i = 0; i < this.presets.size(); i++) {
			int x = this.getX() + i * (cell + GAP);
			graphics.blitSprite(GuiPipeline.TEXTURED, i == hovered ? BUTTON_HIGHLIGHTED : BUTTON, x, this.getY(), cell, this.getHeight());
			ColorSwatch.draw(graphics, x + 3, this.getY() + 3, cell - 6, this.getHeight() - 6, 0xFF000000 | this.presets.get(i).rgb());
		}

		if (hovered >= 0) {
			graphics.setTooltipForNextFrame(Minecraft.getInstance().font, this.presets.get(hovered).name(), graphics.mouseX(), graphics.mouseY());
		}

		this.handleCursor(graphics);
	}

	@Override
	public boolean mouseClicked(final MouseButtonEvent event, final boolean doubleClick) {
		// Only react (and play the click sound) when an actual swatch was clicked, not the gap between two.
		return this.indexAt(event.x()) >= 0 && super.mouseClicked(event, doubleClick);
	}

	@Override
	public void onClick(final MouseButtonEvent event, final boolean doubleClick) {
		int index = this.indexAt(event.x());
		if (index >= 0) {
			this.onPick.accept(this.presets.get(index).rgb());
		}
	}

	@Override
	protected void updateWidgetNarration(final NarrationElementOutput output) {
		output.add(NarratedElementType.TITLE, Component.translatable("imtweakin.gui.color.presets"));
	}
}
