package dev.yotgun.imtweakin.client.gui.ui;

import java.util.function.BooleanSupplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;

/** A text button, optionally with a glyph, in one of four styles. */
public final class ButtonWidget extends UiWidget {
	public static final int HEIGHT = 18;
	private static final long CONFIRM_MS = 3000L;

	public enum Style {
		/** The one main action of a place (accent coloured). */
		PRIMARY,
		/** Ordinary actions. */
		SECONDARY,
		/** Low-key actions that shouldn't draw the eye, e.g. "Reset to defaults". */
		GHOST,
		/** Destructive actions. */
		DANGER
	}

	private final Style style;
	private final Runnable action;
	private @Nullable Glyph glyph;
	private @Nullable Component confirmText;
	private @Nullable BooleanSupplier activeWhen;
	private final Anim armAnim = new Anim(18.0F, 0.0F);
	private long armedAt = -1L;

	public ButtonWidget(final Component text, final Style style, final Runnable action) {
		super(0, HEIGHT, text);
		this.style = style;
		this.action = action;
		this.fitWidth();
	}

	public ButtonWidget glyph(final Glyph glyph) {
		this.glyph = glyph;
		this.fitWidth();
		return this;
	}

	/** Asks for a second click (showing {@code text}) before doing anything; for actions that can't be undone. */
	public ButtonWidget confirm(final Component text) {
		this.confirmText = text;
		this.fitWidth();
		return this;
	}

	/** Keeps the button enabled only while {@code condition} holds. */
	public ButtonWidget activeWhen(final BooleanSupplier condition) {
		this.activeWhen = condition;
		this.active = condition.getAsBoolean();
		return this;
	}

	public ButtonWidget width(final int width) {
		this.setWidth(width);
		return this;
	}

	/** The width that fits the label (and the confirmation text, and glyph) with comfortable padding. */
	public int naturalWidth() {
		int label = this.font.width(this.getMessage());
		if (this.confirmText != null) {
			label = Math.max(label, this.font.width(this.confirmText));
		}

		return label + (this.glyph != null ? this.glyph.width() + 5 : 0) + 16;
	}

	private void fitWidth() {
		this.setWidth(this.naturalWidth());
	}

	private boolean armed() {
		return this.armedAt >= 0L && Util.getMillis() - this.armedAt < CONFIRM_MS;
	}

	@Override
	protected void onPress() {
		if (this.confirmText != null && !this.armed()) {
			this.armedAt = Util.getMillis();
			return;
		}

		this.armedAt = -1L;
		this.action.run();
	}

	@Override
	protected void draw(final GuiGraphicsExtractor graphics, final float hover) {
		if (this.activeWhen != null) {
			this.active = this.activeWhen.getAsBoolean();
		}

		boolean armed = this.armed();
		if (!armed) {
			this.armedAt = -1L;
		}
		this.armAnim.target(armed);
		float armT = this.armAnim.get();

		int baseBackground;
		int baseText;
		switch (this.style) {
			case PRIMARY -> {
				int accent = Theme.accent();
				baseBackground = this.active ? Theme.mix(accent, 0xFFFFFFFF, hover * 0.12F) : Theme.SURFACE;
				baseText = this.active ? Theme.onAccent() : Theme.TEXT_DISABLED;
			}
			case SECONDARY -> {
				baseBackground = Theme.mix(Theme.SURFACE_SELECTED, Theme.TRACK, hover);
				baseText = this.active ? Theme.TEXT : Theme.TEXT_DISABLED;
			}
			case GHOST -> {
				baseBackground = Theme.fade(Theme.SURFACE_HOVER, hover);
				baseText = this.labelColor(hover);
			}
			default -> {
				baseBackground = Theme.mix(Theme.SURFACE_SELECTED, Theme.TRACK, hover);
				baseText = this.active ? Theme.DANGER : Theme.TEXT_DISABLED;
			}
		}

		int background = armT > 0.01F ? Theme.mix(baseBackground, Theme.DANGER, armT) : baseBackground;
		int text = armT > 0.01F ? Theme.mix(baseText, 0xFFFFFFFF, armT) : baseText;

		Draw.round(graphics, this.getX(), this.getY(), this.width, this.height, background, 2);
		if (armed) {
			float remaining = 1.0F - Math.clamp((Util.getMillis() - this.armedAt) / (float) CONFIRM_MS, 0.0F, 1.0F);
			int barW = Math.round((this.width - 4) * remaining);
			if (barW > 0) {
				Draw.round(graphics, this.getX() + 2, this.getY() + this.height - 2, barW, 1, 0xCCFFFFFF, 0);
			}
		}
		Component label = armed && this.confirmText != null ? this.confirmText : this.getMessage();
		int glyphWidth = this.glyph != null ? this.glyph.width() + 5 : 0;
		int maxLabel = Math.max(0, this.width - 8 - glyphWidth);
		int labelWidth = Math.min(this.font.width(label), maxLabel);
		int contentX = this.getX() + (this.width - labelWidth - glyphWidth) / 2;
		if (this.glyph != null) {
			this.glyph.draw(graphics, contentX, this.getY() + (this.height - this.glyph.height()) / 2, text);
		}

		if (labelWidth > 0) {
			Draw.text(graphics, this.font, Draw.ellipsize(this.font, label, labelWidth), contentX + glyphWidth, this.getY() + (this.height - 8) / 2, text);
		}
	}
}
