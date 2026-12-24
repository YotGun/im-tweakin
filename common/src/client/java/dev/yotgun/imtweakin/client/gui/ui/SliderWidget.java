package dev.yotgun.imtweakin.client.gui.ui;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

/**
 * A slider with its value written right next to it. Click/drag the track to adjust, arrow keys when focused,
 * or click directly on the value text to type an exact number!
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

		/** Whether clicking the value text opens inline numeric entry. */
		default boolean supportsText() {
			return false;
		}

		/** Optional direct numeric input parser (returns true if value was updated). */
		default boolean parseText(final String typed) {
			return false;
		}

		/** Called when the player lets go or commits a typed value, e.g. to save. */
		default void released() {
		}
	}

	private final Model model;
	private final Anim knob;
	private int valueWidth;
	/** At least this much room for the value, so the tracks of the sliders in one card end at the same place. */
	private int minValueWidth = 22;
	private boolean dragging;
	private boolean typingValue;
	private String typedBuffer = "";
	private long invalidUntil;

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
		this.valueWidth = Math.min(Math.max(widest, this.minValueWidth), this.width / 2);
	}

	/** Gives every slider the room the widest value among them needs. */
	public static void alignValues(final List<SliderWidget> sliders) {
		int widest = 0;
		for (SliderWidget slider : sliders) {
			widest = Math.max(widest, slider.valueWidth);
		}
		for (SliderWidget slider : sliders) {
			if (slider.valueWidth != widest) {
				slider.minValueWidth = widest;
				slider.measure();
			}
		}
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

	private int valueBoxX() {
		return this.getX() + this.width - this.valueWidth - 2;
	}

	public boolean isTypingValue() {
		return this.typingValue;
	}

	public String typedBuffer() {
		return this.typedBuffer;
	}

	public void restoreTyping(final String buffer) {
		this.typingValue = true;
		this.typedBuffer = buffer;
	}

	@Override
	public void setFocused(final boolean focused) {
		super.setFocused(focused);
		if (!focused && this.typingValue) {
			this.commitTyped();
		}
	}

	private void commitTyped() {
		this.typingValue = false;
		if (!this.typedBuffer.isBlank() && this.model.parseText(this.typedBuffer.trim())) {
			this.measure();
			this.model.released();
		} else if (!this.typedBuffer.isBlank()) {
			this.invalidUntil = Util.getMillis() + 1600;
		}
		this.typedBuffer = "";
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
		float filledF = position * trackW;
		int filled = Math.round(filledF);
		Draw.round(graphics, trackX, centerY - 1, trackW, 3, Theme.TRACK, 1);
		Draw.round(graphics, trackX, centerY - 1, filled, 3, accent, 1);

		// Sub-pixel smooth knob positioning.
		float knobX = trackX + filledF - KNOB / 2.0F;
		float knobY = centerY - KNOB / 2.0F;
		float halo = Math.max(hover, this.dragging ? 1.0F : 0.0F);
		graphics.pose().pushMatrix();
		graphics.pose().translate(knobX, knobY);
		if (halo > 0.01F && this.active) {
			Draw.round(graphics, -2, -2, KNOB + 4, KNOB + 4, Theme.fade(Theme.accent(), 0.3F * halo), 3);
		}
		Draw.round(graphics, 0, 0, KNOB, KNOB, this.active ? Theme.KNOB : Theme.TEXT_DISABLED, 2);
		graphics.pose().popMatrix();

		if (this.typingValue) {
			int vx = this.valueBoxX();
			int vw = this.valueWidth + 2;
			Draw.round(graphics, vx, this.getY() + 1, vw, this.height - 2, Theme.FIELD, 2);
			Draw.outline(graphics, vx, this.getY() + 1, vw, this.height - 2, Theme.fade(Theme.accent(), 0.85F), 2);
			boolean blink = (Util.getMillis() / 450L) % 2L == 0L;
			String display = this.typedBuffer + (blink ? "|" : "");
			Draw.clipped(graphics, this.font, Component.literal(display), vx + 2, centerY - 4, vw - 4, Theme.TEXT);
		} else {
			Component value = this.invalidUntil > Util.getMillis() ? Component.translatable("imtweakin.invalid") : this.model.valueText();
			int textX = this.getX() + this.width - this.font.width(value);
			Draw.clipped(graphics, this.font, value, Math.max(textX, this.getX() + this.width - this.valueWidth), centerY - 4, this.valueWidth,
				this.active ? Theme.TEXT_MUTED : Theme.TEXT_DISABLED);
		}
	}

	private void setFromMouse(final double mouseX) {
		double position = (mouseX - this.trackX()) / this.trackWidth();
		this.model.setPosition(Math.clamp(position, 0.0, 1.0));
	}

	@Override
	public void onClick(final MouseButtonEvent event, final boolean doubleClick) {
		if (this.model.supportsText() && event.x() >= this.valueBoxX()) {
			if (!this.typingValue) {
				this.typingValue = true;
				this.typedBuffer = "";
			}
			this.dragging = false;
			return;
		}
		if (this.typingValue) {
			this.commitTyped();
		}
		this.dragging = true;
		this.setFromMouse(event.x());
	}

	@Override
	protected void onDrag(final MouseButtonEvent event, final double dx, final double dy) {
		if (this.dragging) {
			this.setFromMouse(event.x());
		}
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

	private static boolean isNumeric(final char c) {
		return c >= '0' && c <= '9' || c == '.' || c == ',' || c == '-' || c == '%';
	}

	@Override
	public boolean charTyped(final CharacterEvent event) {
		if (!this.typingValue || !this.active) {
			return false;
		}
		char c = (char) event.codepoint();
		if (isNumeric(c)) {
			if (this.typedBuffer.length() < 10) {
				this.typedBuffer += c;
			}
			return true;
		}
		return false;
	}

	@Override
	public boolean keyPressed(final KeyEvent event) {
		if (!this.active || !this.isFocused()) {
			return false;
		}

		if (this.typingValue) {
			if (event.key() == InputConstants.KEY_TAB) {
				this.commitTyped();
				return false;
			}
			if (event.hasControlDown() && event.key() == InputConstants.KEY_A) {
				this.typedBuffer = "";
				return true;
			}
			if (event.hasControlDown() && event.key() == InputConstants.KEY_V) {
				String pasted = this.minecraft.keyboardHandler.getClipboard().trim();
				StringBuilder filtered = new StringBuilder(10);
				for (int i = 0; i < pasted.length() && filtered.length() < 10; i++) {
					char c = pasted.charAt(i);
					if (isNumeric(c)) {
						filtered.append(c);
					}
				}
				if (!filtered.isEmpty()) {
					this.typedBuffer = filtered.toString();
				}
				return true;
			}
			if (event.isConfirmation()) {
				this.commitTyped();
				return true;
			}
			if (event.isEscape()) {
				this.typingValue = false;
				this.typedBuffer = "";
				return true;
			}
			if (event.key() == InputConstants.KEY_BACKSPACE && !this.typedBuffer.isEmpty()) {
				this.typedBuffer = this.typedBuffer.substring(0, this.typedBuffer.length() - 1);
				return true;
			}
			return true;
		}

		if (this.model.supportsText() && event.isConfirmation()) {
			this.typingValue = true;
			this.typedBuffer = "";
			return true;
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
