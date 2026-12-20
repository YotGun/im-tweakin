package dev.yotgun.imtweakin.client.gui.ui;

import com.mojang.blaze3d.platform.cursor.CursorTypes;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/**
 * Base for the menu's controls. Adds what vanilla widgets lack for a scrolling, animated menu: a clip area
 * (so a control scrolled half out of view can't be clicked through the edge), a hover animation, a pointing
 * hand cursor and our own delayed tooltips. Keyboard focus and narration still work the vanilla way.
 */
public abstract class UiWidget extends AbstractWidget {
	protected final Minecraft minecraft = Minecraft.getInstance();
	protected final Font font = this.minecraft.font;
	/** 0 when idle, 1 when hovered or focused; eased. */
	protected final Anim hover = new Anim(20.0F);
	private @Nullable ScreenRectangle clip;
	private @Nullable Supplier<@Nullable Component> tooltip;

	protected UiWidget(final int width, final int height, final Component message) {
		super(0, 0, width, height, message);
	}

	/** Only the part of this widget inside {@code clip} can be clicked. {@code null} means no limit. */
	public void setClip(final @Nullable ScreenRectangle clip) {
		this.clip = clip;
	}

	public void setDescription(final @Nullable Supplier<@Nullable Component> tooltip) {
		this.tooltip = tooltip;
	}

	@Override
	public boolean isMouseOver(final double mouseX, final double mouseY) {
		return super.isMouseOver(mouseX, mouseY) && this.inClip(mouseX, mouseY);
	}

	protected final boolean inClip(final double mouseX, final double mouseY) {
		return this.clip == null || this.clip.containsPoint((int) Math.floor(mouseX), (int) Math.floor(mouseY));
	}

	@Override
	protected final void extractWidgetRenderState(final GuiGraphicsExtractor graphics) {
		boolean keyboardFocused = this.isFocused() && this.minecraft.getLastInputType().isKeyboard();
		this.hover.target(this.active && (this.isHovered() || keyboardFocused));
		this.draw(graphics, this.hover.get());
		if (keyboardFocused && this.drawFocusRing()) {
			Draw.outline(graphics, this.getX(), this.getY(), this.width, this.height, Theme.fade(Theme.accent(), 0.75F), 2);
		}
		if (this.isHovered()) {
			graphics.requestCursor(this.active ? CursorTypes.POINTING_HAND : CursorTypes.NOT_ALLOWED);
		}

		if (this.tooltip != null) {
			boolean show = this.showTooltip();
			Tooltips.offer(graphics, this, show, show ? this.tooltip.get() : null);
		}
	}

	/** Whether to draw the standard keyboard focus ring around this widget. */
	protected boolean drawFocusRing() {
		return true;
	}

	/** Whether this widget currently wants its description tooltip offered. */
	protected boolean showTooltip() {
		return this.isHovered() || this.isFocused() && this.minecraft.getLastInputType().isKeyboard();
	}

	/** Draws the widget. {@code hover} goes from 0 to 1 as the pointer arrives. */
	protected abstract void draw(GuiGraphicsExtractor graphics, float hover);

	/** Enter and Space press the focused widget, like vanilla buttons. */
	@Override
	public boolean keyPressed(final KeyEvent event) {
		if (this.active && this.isFocused() && event.isSelection()) {
			playButtonClickSound(this.minecraft.getSoundManager());
			this.onPress();
			return true;
		}

		return false;
	}

	/** What a click or Enter does. */
	protected void onPress() {
	}

	@Override
	public void onClick(final MouseButtonEvent event, final boolean doubleClick) {
		this.onPress();
	}

	@Override
	protected void updateWidgetNarration(final NarrationElementOutput output) {
		this.defaultButtonNarrationText(output);
	}

	/** Text colour for labels on this widget: muted, brightening on hover, grey when disabled. */
	protected int labelColor(final float hover) {
		return this.active ? Theme.mix(Theme.TEXT_MUTED, Theme.TEXT, hover) : Theme.TEXT_DISABLED;
	}
}
