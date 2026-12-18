package dev.yotgun.imtweakin.client.gui.ui;

import dev.yotgun.imtweakin.client.config.ColorSetting;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/** Shows a colour setting as a swatch with its hex code; clicking it opens the colour picker. */
public final class ColorSwatch extends UiWidget {
	public static final int HEIGHT = 14;

	private final ColorSetting setting;
	private final Consumer<ColorSwatch> open;

	public ColorSwatch(final ColorSetting setting, final int width, final Consumer<ColorSwatch> open) {
		super(width, HEIGHT, setting.displayName());
		this.setting = setting;
		this.open = open;
	}

	public ColorSetting setting() {
		return this.setting;
	}

	@Override
	protected void onPress() {
		this.open.accept(this);
	}

	@Override
	protected void draw(final GuiGraphicsExtractor graphics, final float hover) {
		int x = this.getX();
		int y = this.getY();
		Draw.round(graphics, x, y, this.width, this.height, Theme.mix(Theme.FIELD, Theme.SURFACE, hover * 0.6F), 2);
		int color = this.setting.get();
		drawSwatch(graphics, x + 3, y + 3, 14, this.height - 6, color, this.setting.hasAlpha());
		if (!this.active) {
			// Greyed out, e.g. while an RGB option picks the colour instead.
			graphics.fill(x + 3, y + 3, x + 17, y + this.height - 3, Theme.fade(Theme.FIELD, 0.75F));
		}
		Component hex = Component.literal(ColorSetting.toHex(color, this.setting.hasAlpha()));
		Draw.clipped(graphics, this.font, hex, x + 22, y + (this.height - 8) / 2, this.width - 26, this.active ? this.labelColor(hover) : Theme.TEXT_DISABLED);
	}

	/** A colour sample; see-through colours sit on a checkerboard so their transparency is visible. */
	public static void drawSwatch(final GuiGraphicsExtractor graphics, final int x, final int y, final int w, final int h, final int color, final boolean alpha) {
		if (alpha && (color >>> 24) < 0xFF) {
			Draw.checkerboard(graphics, x, y, w, h, 2);
		}

		graphics.fill(x, y, x + w, y + h, alpha ? color : color | 0xFF000000);
		Draw.outline(graphics, x, y, w, h, 0x33FFFFFF, 0);
	}
}
