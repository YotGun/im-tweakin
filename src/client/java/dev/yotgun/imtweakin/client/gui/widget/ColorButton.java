package dev.yotgun.imtweakin.client.gui.widget;

import dev.yotgun.imtweakin.client.config.ColorSetting;
import dev.yotgun.imtweakin.client.gui.ColorPickerScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.InputWithModifiers;

/** A vanilla button showing the setting's name and a swatch of the current color. Opens the color picker. */
public final class ColorButton extends AbstractButton {
	private static final int SWATCH_SIZE = 12;
	private final ColorSetting setting;
	private final Screen parent;

	public ColorButton(final ColorSetting setting, final Screen parent, final int width) {
		super(0, 0, width, 20, setting.displayName());
		this.setting = setting;
		this.parent = parent;
		this.setTooltip(setting.tooltip());
	}

	@Override
	public void onPress(final InputWithModifiers input) {
		Minecraft.getInstance().gui.setScreen(new ColorPickerScreen(this.parent, this.setting));
	}

	@Override
	protected void extractContents(final GuiGraphicsExtractor graphics) {
		this.extractDefaultSprite(graphics);
		// Leave room for the swatch on the right while keeping the label centred like other buttons.
		this.extractScrollingStringOverContents(
			graphics.textRendererForWidget(this, GuiGraphicsExtractor.HoveredTextEffects.NONE), this.getMessage(), SWATCH_SIZE + 6
		);
		int swatchX = this.getRight() - SWATCH_SIZE - 4;
		int swatchY = this.getY() + (this.getHeight() - SWATCH_SIZE) / 2;
		ColorSwatch.draw(graphics, swatchX, swatchY, SWATCH_SIZE, SWATCH_SIZE, this.setting.get());
	}

	@Override
	protected void updateWidgetNarration(final NarrationElementOutput output) {
		this.defaultButtonNarrationText(output);
	}
}
