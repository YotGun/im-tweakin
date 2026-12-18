package dev.yotgun.imtweakin.client.gui.ui;

import java.util.function.BooleanSupplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/**
 * An on/off switch. It applies immediately (no Save button anywhere in the menu) and its knob slides, so the
 * new state is obvious without reading any text. Off is left and grey, on is right and in the accent colour.
 */
public final class SwitchWidget extends UiWidget {
	/** The clickable area is a bit larger than the drawn pill so it's easy to hit. */
	public static final int WIDTH = 24;
	public static final int HEIGHT = 14;
	private static final int TRACK_W = 18;
	private static final int TRACK_H = 10;
	private static final int KNOB = 6;

	@FunctionalInterface
	public interface Setter {
		void set(boolean value);
	}

	private final BooleanSupplier getter;
	private final Setter setter;
	private final Anim knob;

	public SwitchWidget(final Component name, final BooleanSupplier getter, final Setter setter) {
		super(WIDTH, HEIGHT, name);
		this.getter = getter;
		this.setter = setter;
		this.knob = new Anim(22.0F, getter.getAsBoolean() ? 1.0F : 0.0F);
	}

	public boolean value() {
		return this.getter.getAsBoolean();
	}

	@Override
	protected void onPress() {
		this.setter.set(!this.getter.getAsBoolean());
	}

	@Override
	protected void draw(final GuiGraphicsExtractor graphics, final float hover) {
		this.knob.target(this.getter.getAsBoolean());
		drawSwitch(graphics, this.getX() + (this.width - TRACK_W) / 2, this.getY() + (this.height - TRACK_H) / 2, this.knob.get(), hover, this.active);
	}

	/** Draws a switch at {@code (x, y)}; {@code on} goes from 0 (off) to 1 (on). Also used by the HUD editor. */
	public static void drawSwitch(final GuiGraphicsExtractor graphics, final int x, final int y, final float on, final float hover, final boolean active) {
		int accent = Theme.accent();
		int track = Theme.mix(Theme.TRACK, accent, on);
		track = Theme.mix(track, 0xFFFFFFFF, hover * 0.1F);
		if (!active) {
			track = Theme.fade(track, 0.4F);
		}

		Draw.round(graphics, x, y, TRACK_W, TRACK_H, track, 4);
		// A very light accent would hide a white knob, so the knob turns dark on light accents.
		int knobOn = Theme.luminance(accent) > 0.75F ? 0xFF1A1C20 : Theme.KNOB;
		int knobColor = active ? Theme.mix(Theme.KNOB, knobOn, on) : Theme.TEXT_DISABLED;
		// Sub-pixel float translation without double-easing (on is already exponentially eased by Anim).
		float knobOffset = on * (TRACK_W - 4 - KNOB);
		graphics.pose().pushMatrix();
		graphics.pose().translate(x + 2.0F + knobOffset, y + 2.0F);
		Draw.round(graphics, 0, 0, KNOB, KNOB, knobColor, 2);
		graphics.pose().popMatrix();
	}

	@Override
	protected void updateWidgetNarration(final NarrationElementOutput output) {
		output.add(NarratedElementType.TITLE, CommonComponents.optionStatus(this.getMessage(), this.getter.getAsBoolean()));
	}
}
