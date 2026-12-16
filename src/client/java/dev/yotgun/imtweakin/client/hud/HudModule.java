package dev.yotgun.imtweakin.client.hud;

import dev.yotgun.imtweakin.client.config.HudPosition;
import dev.yotgun.imtweakin.client.config.Module;
import java.util.Objects;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/**
 * One movable HUD element, drawn by {@link HudManager} and placed with the HUD editor.
 *
 * <p>Every frame the manager first calls {@link #prepare}, which works out what to show and sets
 * {@link #width} and {@link #height}, then {@link #draw}, which draws inside {@code (0, 0, width, height)}.
 * Text uses the game's font and sprites come from the GUI atlas, so resource packs restyle everything.
 */
public abstract class HudModule {
	protected static final int WHITE = 0xFFFFFFFF;
	protected static final int GRAY = 0xFFAAAAAA;
	protected static final int RED = 0xFFFF5555;
	protected static final int YELLOW = 0xFFFFFF55;
	protected static final int GREEN = 0xFF55FF55;
	protected static final int GOLD = 0xFFFFAA00;
	/** Font line height plus one pixel of spacing, the same spacing vanilla uses for the debug screen. */
	protected static final int LINE = 10;

	protected final Minecraft minecraft = Minecraft.getInstance();
	private final Module module;
	protected int width;
	protected int height;
	private Align align = Align.LEFT;
	private boolean placeholder;

	protected HudModule(final Module module) {
		this.module = module;
	}

	public final Module module() {
		return this.module;
	}

	public final HudPosition position() {
		return Objects.requireNonNull(this.module.hudPosition(), this.module.id());
	}

	public final int width() {
		return this.width;
	}

	public final int height() {
		return this.height;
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

	final boolean layout(final boolean preview) {
		double x = this.position().x();
		this.align = x < 1.0 / 3.0 ? Align.LEFT : x > 2.0 / 3.0 ? Align.RIGHT : Align.CENTER;
		this.width = 0;
		this.height = 0;
		this.placeholder = preview && this.minecraft.level == null && this.usesItems();
		if (this.placeholder) {
			this.width = this.font().width(this.module.displayName()) + 8;
			this.height = 18;
			return true;
		}

		return this.prepare(preview) && this.width > 0 && this.height > 0;
	}

	final void render(final GuiGraphicsExtractor graphics) {
		if (this.placeholder) {
			graphics.text(this.font(), this.module.displayName(), 4, 5, GRAY, true);
		} else {
			this.draw(graphics);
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

	/** Draws a line of text lined up with {@link #align()}. */
	protected final void line(final GuiGraphicsExtractor graphics, final Component text, final int y, final int color) {
		graphics.text(this.font(), text, this.alignX(this.font().width(text)), y, color, true);
	}

	protected final float partialTick() {
		return this.minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
	}

	/** A plain progress bar in the style of vanilla's item durability bar: black background, coloured fill. */
	protected static void bar(final GuiGraphicsExtractor graphics, final int x, final int y, final int w, final int h, final float progress, final int color) {
		graphics.fill(x, y, x + w, y + h, 0xFF000000);
		int filled = Math.round(w * Math.clamp(progress, 0.0F, 1.0F));
		if (filled > 0) {
			graphics.fill(x, y, x + filled, y + h - 1, color | 0xFF000000);
		}
	}

	public enum Align { LEFT, CENTER, RIGHT }
}
