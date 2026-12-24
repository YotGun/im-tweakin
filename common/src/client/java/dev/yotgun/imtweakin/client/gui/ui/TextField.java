package dev.yotgun.imtweakin.client.gui.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/**
 * Vanilla's text box (so typing, selection, copy/paste and IME all behave as usual) drawn in the menu's style:
 * a dark rounded field, no bevel, an optional glyph in front, and an outline in the accent colour while typing.
 *
 * <p>The vanilla box only covers the text line; {@link #place} sets the whole field and the padding around the
 * text is clickable too.
 */
public final class TextField extends EditBox {
	public static final int HEIGHT = 16;
	private static final int PAD = 5;

	private int fieldX;
	private int fieldY;
	private int fieldW;
	private int fieldH = HEIGHT;
	private @Nullable Glyph glyph;
	private @Nullable Component placeholder;
	private @Nullable ScreenRectangle clip;
	private int lastHighlightPos;
	private boolean startWhenIdle;
	private final Anim hoverAnim = new Anim(18.0F, 0.0F);
	private final Anim focusAnim = new Anim(18.0F, 0.0F);

	public TextField(final Component name, final int maxLength) {
		super(Minecraft.getInstance().font, 0, 0, 0, 9, name);
		this.setBordered(false);
		this.setTextShadow(false);
		this.setTextColor(Theme.TEXT);
		this.setTextColorUneditable(Theme.TEXT_MUTED);
		this.setMaxLength(maxLength);
	}

	public TextField glyph(final Glyph glyph) {
		this.glyph = glyph;
		return this;
	}

	/** Sets the hint shown while the field is empty, in a muted colour (without drop shadow). */
	public TextField hint(final @Nullable Component hint) {
		this.placeholder = hint;
		return this;
	}

	/** Shows a long value from its start whenever it isn't being edited, instead of wherever the caret was. */
	public TextField startWhenIdle() {
		this.startWhenIdle = true;
		this.moveCursorToStart(false);
		return this;
	}

	@Override
	public void setFocused(final boolean focused) {
		super.setFocused(focused);
		if (!focused && this.startWhenIdle) {
			this.moveCursorToStart(false);
		}
	}

	@Override
	public void setHighlightPos(final int pos) {
		this.lastHighlightPos = Math.clamp(pos, 0, this.getValue().length());
		super.setHighlightPos(pos);
	}

	public int highlightPos() {
		return Math.clamp(this.lastHighlightPos, 0, this.getValue().length());
	}

	public void restoreCursor(final int cursor, final int highlight) {
		int len = this.getValue().length();
		this.setCursorPosition(Math.clamp(cursor, 0, len));
		this.setHighlightPos(Math.clamp(highlight, 0, len));
	}

	public void setClip(final @Nullable ScreenRectangle clip) {
		this.clip = clip;
	}

	/** Positions the whole field; the text line inside is placed automatically. */
	public void place(final int x, final int y, final int width, final int height) {
		this.fieldX = x;
		this.fieldY = y;
		this.fieldW = width;
		this.fieldH = height;
		int textLeft = x + PAD + (this.glyph != null ? this.glyph.width() + 5 : 0);
		int textWidth = Math.max(1, x + width - PAD - textLeft);
		boolean resized = textWidth != this.getWidth();
		this.setRectangle(textWidth, 9, textLeft, y + (height - 8) / 2);
		if (resized) {
			// A value set before the field had a width is scrolled past its end; scroll it back into view.
			this.moveCursorTo(this.getCursorPosition(), false);
		}
	}

	public int fieldX() {
		return this.fieldX;
	}

	public int fieldY() {
		return this.fieldY;
	}

	public int fieldWidth() {
		return this.fieldW;
	}

	@Override
	protected boolean areCoordinatesInRectangle(final double x, final double y) {
		return Draw.inside(x, y, this.fieldX, this.fieldY, this.fieldW, this.fieldH);
	}

	@Override
	public boolean isMouseOver(final double mouseX, final double mouseY) {
		return this.isActive() && this.areCoordinatesInRectangle(mouseX, mouseY)
			&& (this.clip == null || this.clip.containsPoint((int) Math.floor(mouseX), (int) Math.floor(mouseY)));
	}

	@Override
	public void extractWidgetRenderState(final GuiGraphicsExtractor graphics) {
		if (!this.isVisible()) {
			return;
		}

		boolean typing = this.isFocused();
		this.hoverAnim.target(this.isHovered() && !typing);
		this.focusAnim.target(typing);
		float h = this.hoverAnim.get();
		float f = this.focusAnim.get();
		int background = Theme.mix(Theme.FIELD, Theme.SURFACE, 0.5F * h);
		Draw.round(graphics, this.fieldX, this.fieldY, this.fieldW, this.fieldH, background, 2);
		if (f > 0.01F) {
			Draw.outline(graphics, this.fieldX, this.fieldY, this.fieldW, this.fieldH, Theme.fade(Theme.accent(), 0.75F * f), 2);
		}

		if (this.glyph != null) {
			int color = Theme.mix(Theme.TEXT_MUTED, Theme.TEXT, Math.max(f, h * 0.5F));
			this.glyph.draw(graphics, this.fieldX + PAD, this.fieldY + (this.fieldH - this.glyph.height()) / 2, color);
		}

		this.setTextColor(this.active ? Theme.TEXT : Theme.TEXT_DISABLED);
		super.extractWidgetRenderState(graphics);
		if (this.placeholder != null && this.getValue().isEmpty()) {
			// Always 2px in, focused or not, so the hint never jumps when the field is clicked and the caret
			// (drawn at the text start) sits just before it instead of on top of its first letter.
			Draw.clipped(graphics, Minecraft.getInstance().font, this.placeholder, this.getX() + 2, this.getY(), this.getWidth() - 2, Theme.TEXT_DISABLED);
		}
	}
}
