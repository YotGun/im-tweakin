package dev.yotgun.imtweakin.client.hud;

import dev.yotgun.imtweakin.client.config.HudPosition;
import dev.yotgun.imtweakin.client.config.Module;
import dev.yotgun.imtweakin.client.gui.ui.Draw;
import dev.yotgun.imtweakin.client.gui.ui.Theme;
import java.util.Objects;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * One movable HUD element, drawn by {@link HudManager} and placed with the HUD editor.
 *
 * <p>Every frame the manager first calls {@link #prepare}, which works out what to show and sets
 * {@link #width} and {@link #height} (the content size), then {@link #draw}, which draws inside
 * {@code (0, 0, width, height)}.
 *
 * <p>All elements share the menu's look: with HUD backgrounds on (General → Interface) each sits on the same
 * rounded dark chip as the menu's cards, text has no shadow, labels are a soft grey and the numbers that matter
 * are bright. With backgrounds off they fall back to plain shadowed text, like the vanilla HUD.
 */
public abstract class HudModule {
	/** The bright colour for values: the numbers you glance at. */
	protected static final int VALUE = Theme.HUD_VALUE;
	/** The soft colour for labels and units around the values. */
	protected static final int LABEL = Theme.HUD_LABEL;
	protected static final int GOOD = Theme.GOOD;
	protected static final int WARNING = Theme.WARNING;
	protected static final int DANGER = Theme.DANGER;
	/** Font line height plus one pixel of spacing, the same spacing vanilla uses for the debug screen. */
	protected static final int LINE = 10;
	/** Space between the chip's edge and the content. */
	private static final int PAD_X = 4;
	private static final int PAD_Y = 3;

	protected final Minecraft minecraft = Minecraft.getInstance();
	private final Module module;
	protected int width;
	protected int height;
	private Align align = Align.LEFT;
	private boolean placeholder;
	private boolean chip;

	protected HudModule(final Module module) {
		this.module = module;
	}

	public final Module module() {
		return this.module;
	}

	/** Whether the element is turned on: by default, its module's switch. */
	public boolean shown() {
		return this.module.enabled();
	}

	/** Turns the element on or off, from the HUD editor's Elements list. */
	public void setShown(final boolean shown) {
		this.module.setEnabled(shown);
	}

	/** The element's name in the HUD editor: by default, its module's name. */
	public Component name() {
		return this.module.displayName();
	}

	public final HudPosition position() {
		return Objects.requireNonNull(this.module.hudPosition(), this.module.id());
	}

	/** The whole width on screen, background included. */
	public final int width() {
		return this.width + (this.chip ? PAD_X * 2 : 0);
	}

	/** The whole height on screen, background included. */
	public final int height() {
		return this.height + (this.chip ? PAD_Y * 2 : 0);
	}

	/**
	 * Works out what to draw and sets {@link #width}/{@link #height}.
	 *
	 * @param preview true in the HUD editor, where elements show sample content if there is nothing real
	 *                (and there may be no world at all)
	 * @return false if there is nothing to show
	 */
	protected abstract boolean prepare(boolean preview);

	/** Draws the element with its top-left corner at (0, 0). */
	protected abstract void draw(GuiGraphicsExtractor graphics);

	/**
	 * Whether this element draws items. Items can only be created once a world is loaded (their data
	 * components come with the world), so in the editor on the title screen such elements show a placeholder.
	 */
	protected boolean usesItems() {
		return false;
	}

	/**
	 * Whether this element sits on the shared background chip. Elements made of several separate pieces
	 * (keystrokes, pickup lines) draw their own smaller chips instead.
	 */
	protected boolean wantsBackground() {
		return true;
	}

	final boolean layout(final boolean preview) {
		double x = this.position().x();
		this.align = x < 1.0 / 3.0 ? Align.LEFT : x > 2.0 / 3.0 ? Align.RIGHT : Align.CENTER;
		this.width = 0;
		this.height = 0;
		this.placeholder = preview && this.minecraft.level == null && this.usesItems();
		this.chip = Theme.hudBackgrounds() && (this.placeholder || this.wantsBackground());
		if (this.placeholder) {
			this.width = this.font().width(this.module.displayName());
			this.height = 16;
			return true;
		}

		return this.prepare(preview) && this.width > 0 && this.height > 0;
	}

	final void render(final GuiGraphicsExtractor graphics) {
		if (this.chip) {
			Draw.round(graphics, 0, 0, this.width(), this.height(), Theme.hudBackground(), 2);
			graphics.pose().pushMatrix();
			graphics.pose().translate(PAD_X, PAD_Y);
		}

		if (this.placeholder) {
			this.text(graphics, this.module.displayName(), 0, 4, LABEL);
		} else {
			this.draw(graphics);
		}

		if (this.chip) {
			graphics.pose().popMatrix();
		}
	}

	/** Which side the element hugs, from its position. Text lines line up on that side. */
	protected final Align align() {
		return this.align;
	}

	/** The x at which something {@code contentWidth} wide starts so it lines up with {@link #align()}. */
	protected final int alignX(final int contentWidth) {
		return switch (this.align) {
			case LEFT -> 0;
			case CENTER -> (this.width - contentWidth) / 2;
			case RIGHT -> this.width - contentWidth;
		};
	}

	protected final Font font() {
		return this.minecraft.font;
	}

	/** Text only needs a shadow when there's no background behind it. */
	protected static boolean shadow() {
		return !Theme.hudBackgrounds();
	}

	/** Draws text in the HUD style (shadowed only without backgrounds). */
	protected final void text(final GuiGraphicsExtractor graphics, final Component text, final int x, final int y, final int color) {
		graphics.text(this.font(), text, x, y, color, shadow());
	}

	/** Draws a line of text lined up with {@link #align()}. Parts styled with {@link #value} keep their colour. */
	protected final void line(final GuiGraphicsExtractor graphics, final Component text, final int y, final int color) {
		this.text(graphics, text, this.alignX(this.font().width(text)), y, color);
	}

	/** A value inside a label: drawn bright while the words around it are drawn in {@link #LABEL}. */
	protected static MutableComponent value(final Object value) {
		return value(value, VALUE);
	}

	/** A value in a meaningful colour, like a ping that is green when good and red when bad. */
	protected static MutableComponent value(final Object value, final int color) {
		MutableComponent component = value instanceof Component c ? c.copy() : Component.literal(String.valueOf(value));
		return component.withColor(color & 0xFFFFFF);
	}

	protected final float partialTick() {
		return this.minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
	}

	/** A slim rounded progress bar: a dark track with a coloured fill, the same shape as the menu's sliders. */
	protected static void bar(final GuiGraphicsExtractor graphics, final int x, final int y, final int w, final int h, final float progress, final int color) {
		int radius = h >= 4 ? 2 : 1;
		Draw.round(graphics, x, y, w, h, Theme.hudBackgrounds() ? 0x33FFFFFF : 0xA0000000, radius);
		int filled = Math.round(w * Math.clamp(progress, 0.0F, 1.0F));
		if (filled > 0) {
			Draw.round(graphics, x, y, Math.max(filled, Math.min(w, h)), h, color | 0xFF000000, radius);
		}
	}

	public enum Align { LEFT, CENTER, RIGHT }
}
