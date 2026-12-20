package dev.yotgun.imtweakin.client.hud;

import dev.yotgun.imtweakin.client.config.Choices.HudStyle;
import dev.yotgun.imtweakin.client.config.HudPosition;
import dev.yotgun.imtweakin.client.config.Module;
import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.feature.inventory.ItemBars;
import dev.yotgun.imtweakin.client.gui.ui.Anim;
import dev.yotgun.imtweakin.client.gui.ui.Draw;
import dev.yotgun.imtweakin.client.gui.ui.Theme;
import java.util.Objects;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * One movable HUD element, drawn by {@link HudManager} and placed with the HUD editor.
 *
 * <p>Supports 9-point anchor positioning, multiple visual styles (Glass, Minimal Pill, Accent Border, Plain,
 * Unified Bar), harmonized semantic colors, smart sky-readable shadows, and smooth width/opacity animations.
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

	/**
	 * The height of {@code lines} rows of text, measured to the bottom of the last row's 7 glyph rows so the letters
	 * sit in the vertical middle of their background, the same way widths leave out the trailing spacing column. The
	 * shadow row and descenders fall in the bottom padding. Without a background the shadow row is counted, so the
	 * bounds still cover everything drawn.
	 */
	protected static int textHeight(final int lines) {
		return lines * LINE - (Theme.hudBackgrounds() ? 3 : 2);
	}

	/**
	 * The width of the glyphs in {@code text}: {@link Font#width} also counts the blank spacing column after the last
	 * glyph, which would make right-aligned text sit a pixel further from whatever is beside it.
	 */
	protected final int inkWidth(final Component text) {
		return Math.max(0, this.font().width(text) - 1);
	}

	protected final Minecraft minecraft = Minecraft.getInstance();
	private final Module module;
	private final Anim smoothWidth = new Anim(18.0F, 0.0F);
	protected int width;
	protected int height;
	/** The height last time this was drawn, so the default top-left stack keeps its slot while it is auto-hidden. */
	private int lastHeight;
	private int displayWidth;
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

	/** Optional compact inline segment for Unified Telemetry Bar mode, or {@code null} if not a telemetry module. */
	public @Nullable Component unifiedSegment(final boolean preview) {
		return null;
	}

	/** Whether width changes ease smoothly so numeric chips don't jitter horizontally every frame. */
	protected boolean stabilizeWidth() {
		return false;
	}

	private int padX() {
		return Theme.hudStyle() == HudStyle.MINIMAL ? 4 : 5;
	}

	private int padY() {
		return Theme.hudStyle() == HudStyle.MINIMAL ? 2 : 3;
	}

	/**
	 * Whether the content's right edge is text. A font width includes one empty spacing column after the last
	 * glyph, so the background drops it to keep the left and right padding equal.
	 */
	protected boolean endsWithText() {
		return true;
	}

	/** The whole width on screen, background included. */
	public final int width() {
		int w = this.stabilizeWidth() ? Math.max(this.width, this.displayWidth) : this.width;
		int extra = this.chip ? this.padX() * 2 + (Theme.hudStyle() == HudStyle.MINIMAL ? 2 : 0) - (this.endsWithText() ? 1 : 0) : 0;
		return w + extra;
	}

	/** The whole height on screen, background included. */
	public final int height() {
		return this.height + (this.chip ? this.padY() * 2 : 0);
	}

	/** {@link #height()} the last time this was visible in game, or 0 if it never was. */
	final int lastHeight() {
		return this.lastHeight;
	}

	protected abstract boolean prepare(boolean preview);

	protected abstract void draw(GuiGraphicsExtractor graphics);

	protected boolean usesItems() {
		return false;
	}

	protected boolean wantsBackground() {
		return true;
	}

	final boolean layout(final boolean preview) {
		double x = this.position().x();
		this.align = x < 0.25 ? Align.LEFT : x > 0.75 ? Align.RIGHT : Align.CENTER;
		this.width = 0;
		this.height = 0;
		this.placeholder = preview && this.minecraft.level == null && this.usesItems();
		this.chip = Theme.hudBackgrounds() && (this.placeholder || this.wantsBackground());
		boolean visible;
		if (this.placeholder) {
			this.width = this.font().width(this.module.displayName());
			this.height = 16;
			visible = true;
		} else {
			visible = this.prepare(preview) && this.width > 0 && this.height > 0;
		}

		if (visible) {
			if (!preview) {
				this.lastHeight = this.height();
			}
			if (this.stabilizeWidth()) {
				if (this.smoothWidth.peek() <= 0.0F || preview) {
					this.smoothWidth.set(this.width);
				} else {
					this.smoothWidth.target(this.width);
				}
				this.displayWidth = Math.round(this.smoothWidth.get());
			} else {
				this.displayWidth = this.width;
			}
		}

		return visible;
	}

	final void render(final GuiGraphicsExtractor graphics) {
		int totalW = this.width();
		int totalH = this.height();
		boolean minimalStripe = this.chip && Theme.hudStyle() == HudStyle.MINIMAL;
		if (this.chip) {
			drawChip(graphics, 0, 0, totalW, totalH, this.placeholder ? 1.0F : this.chipAlpha(), this.align);
			graphics.pose().pushMatrix();
			int offsetX = this.padX() + (minimalStripe && this.align != Align.RIGHT ? 2 : 0);
			graphics.pose().translate(offsetX, this.padY());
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

	/** How opaque the background chip is, for elements that fade in and out (read after {@link #prepare}). */
	protected float chipAlpha() {
		return 1.0F;
	}

	/** Draws a styled HUD chip background matching the active {@link HudStyle}. */
	public static void drawChip(final GuiGraphicsExtractor graphics, final int x, final int y, final int w, final int h, final float alpha, final Align align) {
		if (!Theme.hudBackgrounds() || alpha <= 0.01F) {
			return;
		}

		int radius = 2;
		Draw.round(graphics, x, y, w, h, Theme.fade(Theme.hudBackground(), alpha), radius);
		int border = Theme.hudBorder();
		if (border != 0) {
			Draw.outline(graphics, x, y, w, h, Theme.fade(border, alpha), radius);
		}

		if (Theme.hudStyle() == HudStyle.MINIMAL) {
			int stripeX = align == Align.RIGHT ? x + w - 2 : x;
			Draw.round(graphics, stripeX, y + 2, 2, Math.max(2, h - 4), Theme.fade(Theme.accent(), alpha * 0.9F), 1);
		}
	}

	/** Harmonized durability color: uses Durability Colors if enabled, otherwise Theme.GOOD → WARNING → DANGER. */
	public static int durabilityColor(final ItemStack stack) {
		if (!stack.isDamageableItem() || stack.getMaxDamage() <= 0) {
			return VALUE;
		}

		if (Modules.DURABILITY_COLORS.enabled()) {
			return ItemBars.barColor(stack, stack.getBarColor()) | 0xFF000000;
		}

		float left = Math.clamp(1.0F - stack.getDamageValue() / (float) stack.getMaxDamage(), 0.0F, 1.0F);
		if (left >= 0.5F) {
			return Theme.mix(WARNING, GOOD, (left - 0.5F) * 2.0F) | 0xFF000000;
		}
		return Theme.mix(DANGER, WARNING, left * 2.0F) | 0xFF000000;
	}

	/** Which side the element hugs, from its position. Text lines line up on that side. */
	protected final Align align() {
		return this.align;
	}

	/** The x at which something {@code contentWidth} wide starts so it lines up with {@link #align()}. */
	protected final int alignX(final int contentWidth) {
		int box = this.stabilizeWidth() ? Math.max(this.width, this.displayWidth) : this.width;
		return switch (this.align) {
			case LEFT -> 0;
			case CENTER -> (box - contentWidth) / 2;
			case RIGHT -> box - contentWidth;
		};
	}

	protected final Font font() {
		return this.minecraft.font;
	}

	/** Smart text shadow for crisp readability even over bright sky. */
	protected static boolean shadow() {
		return Theme.hudTextShadow();
	}

	/** Draws text in the HUD style. */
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
