package dev.yotgun.imtweakin.client.gui.ui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/**
 * A slider with its value written right next to it. Click anywhere on the track to jump there, drag to adjust,
 * or use the arrow keys when it's focused. The mouse wheel is left alone so scrolling the page never changes a
 * value by accident.
 */
public final class SliderWidget extends UiWidget {
	public static final int HEIGHT = 14;
	private static final int KNOB = 7;
	private static final int GAP = 6;

	/** What the slider edits, as a 0–1 position. */
	public interface Model {
		double position();

		void setPosition(double position);

		/** How far one arrow key press moves, as a 0–1 fraction. */
		double step();

		Component valueText();

		/** The text the value would have at {@code position}, used to reserve enough room. */
		Component valueTextAt(double position);

		/** Called when the player lets go, e.g. to save. */
		default void released() {
		}
	}

	private final Model model;
	private final Anim knob;
	private int valueWidth;
	private boolean dragging;

	public SliderWidget(final Component name, final Model model, final int width) {
		super(width, HEIGHT, name);
		this.model = model;
		this.knob = new Anim(28.0F, (float) model.position());
		this.measure();
	}

	/** Reserves room for the longest value text so the track doesn't jump around while dragging. */
	private void measure() {
		int widest = Math.max(this.font.width(this.model.valueTextAt(0.0)), this.font.width(this.model.valueTextAt(1.0)));
		widest = Math.max(widest, this.font.width(this.model.valueText()));
		this.valueWidth = Math.min(Math.max(widest, 18), this.width / 2);
	}

	@Override
	public void setWidth(final int width) {
		super.setWidth(width);
		this.measure();
	}

	private int trackX() {
		return this.getX() + KNOB / 2;
	}

	private int trackWidth() {
		return Math.max(1, this.width - this.valueWidth - GAP - KNOB);
	}

	@Override
	protected void draw(final GuiGraphicsExtractor graphics, final float hover) {
		float target = (float) this.model.position();
		this.knob.target(target);
		float position = this.dragging ? target : this.knob.get();
		if (this.dragging) {
			this.knob.set(target);
		}

		int accent = this.active ? Theme.accent() : Theme.TEXT_DISABLED;
		int trackX = this.trackX();
		int trackW = this.trackWidth();
		int centerY = this.getY() + this.height / 2;
		int filled = Math.round(position * trackW);
		Draw.round(graphics, trackX, centerY - 1, trackW, 3, Theme.TRACK, 1);
		Draw.round(graphics, trackX, centerY - 1, filled, 3, accent, 1);

		int knobX = trackX + filled - KNOB / 2;
		int knobY = centerY - KNOB / 2;
		float halo = Math.max(hover, this.dragging ? 1.0F : 0.0F);
		if (halo > 0.01F && this.active) {
			Draw.round(graphics, knobX - 2, knobY - 2, KNOB + 4, KNOB + 4, Theme.fade(Theme.accent(), 0.3F * halo), 3);
		}

		Draw.round(graphics, knobX, knobY, KNOB, KNOB, this.active ? Theme.KNOB : Theme.TEXT_DISABLED, 2);

		Component value = this.model.valueText();
		int textX = this.getX() + this.width - this.font.width(value);
		Draw.text(graphics, this.font, value, Math.max(textX, this.getX() + this.width - this.valueWidth), centerY - 4, this.active ? Theme.TEXT_MUTED : Theme.TEXT_DISABLED);
	}

	private void setFromMouse(final double mouseX) {
		double position = (mouseX - this.trackX()) / this.trackWidth();
		this.model.setPosition(Math.clamp(position, 0.0, 1.0));
	}

	@Override
	public void onClick(final MouseButtonEvent event, final boolean doubleClick) {
		this.dragging = true;
		this.setFromMouse(event.x());
	}

	@Override
	protected void onDrag(final MouseButtonEvent event, final double dx, final double dy) {
		this.setFromMouse(event.x());
	}

	@Override
	public void onRelease(final MouseButtonEvent event) {
		if (this.dragging) {
			this.dragging = false;
			super.playDownSound(this.minecraft.getSoundManager());
			this.model.released();
		}
	}

	/** Vanilla sliders click when released, not when grabbed. */
	@Override
	public void playDownSound(final SoundManager soundManager) {
	}

	@Override
	public boolean keyPressed(final KeyEvent event) {
		if (!this.active || !this.isFocused()) {
			return false;
		}

		if (event.isLeft() || event.isRight()) {
			double step = this.model.step() * (event.hasShiftDown() ? 10.0 : 1.0);
			double position = this.model.position() + (event.isLeft() ? -step : step);
			this.model.setPosition(Math.clamp(position, 0.0, 1.0));
			this.model.released();
			return true;
		}

		return false;
	}

	@Override
	protected void updateWidgetNarration(final NarrationElementOutput output) {
		output.add(NarratedElementType.TITLE, CommonComponents.optionNameValue(this.getMessage(), this.model.valueText()));
	}
}
