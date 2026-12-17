package dev.yotgun.imtweakin.client.gui;

import com.mojang.blaze3d.platform.cursor.CursorTypes;
import dev.yotgun.imtweakin.client.config.ConfigManager;
import dev.yotgun.imtweakin.client.config.HudPosition;
import dev.yotgun.imtweakin.client.config.Module;
import dev.yotgun.imtweakin.client.gui.ui.Anim;
import dev.yotgun.imtweakin.client.gui.ui.ButtonWidget;
import dev.yotgun.imtweakin.client.gui.ui.Draw;
import dev.yotgun.imtweakin.client.gui.ui.Glyph;
import dev.yotgun.imtweakin.client.gui.ui.Icons;
import dev.yotgun.imtweakin.client.gui.ui.SwitchWidget;
import dev.yotgun.imtweakin.client.gui.ui.Theme;
import dev.yotgun.imtweakin.client.gui.ui.UiWidget;
import dev.yotgun.imtweakin.client.hud.HudManager;
import dev.yotgun.imtweakin.client.hud.HudManager.Bounds;
import dev.yotgun.imtweakin.client.hud.HudModule;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;

/**
 * #41: the HUD editor. Drag elements to move them, scroll over one to resize it, right-click to put it back.
 * Elements snap to the screen's edges and centre and to each other, with guide lines showing what they line up
 * with. The Elements list turns HUD elements on and off without leaving the editor.
 *
 * <p>In a world the game stays visible behind the editor, so elements can be placed against the real view.
 */
public final class HudEditorScreen extends Screen {
	private static final int SNAP = 4;
	private static final double SCALE_STEP = 0.1;
	private static final int DRAWER_W = 148;
	private static final int ROW_H = 20;
	private static final long SCALE_CHIP_MS = 900L;
	private static final int DOCK_PAD = 5;
	private static final int DOCK_H = DOCK_PAD + ButtonWidget.HEIGHT + 6 + 11 + DOCK_PAD;
	private static final int BUTTON_GAP = 4;
	private static final int HINT_GAP = 10;

	private final @Nullable Screen lastScreen;
	private final @Nullable Module focus;
	private final List<Placed> placed = new ArrayList<>();
	private final List<ElementRow> rows = new ArrayList<>();
	private final Anim drawerOpen = new Anim(16.0F);
	private boolean drawer;
	private int drawerScroll;
	private @Nullable Placed dragging;
	private double grabX;
	private double grabY;
	private @Nullable Float guideX;
	private @Nullable Float guideY;
	private @Nullable HudModule resized;
	private long resizedAt;
	private long openedAt;
	private final List<ButtonWidget> buttons = new ArrayList<>();
	/** The dock: the buttons with the shortcut hints under them, at the top or bottom edge. */
	private ScreenRectangle toolbar = ScreenRectangle.empty();
	private int dockW;
	private boolean dockAtBottom;

	public HudEditorScreen(final @Nullable Screen lastScreen, final @Nullable Module focus) {
		super(Component.translatable("imtweakin.gui.hud_layout"));
		this.lastScreen = lastScreen;
		this.focus = focus;
	}

	@Override
	protected void init() {
		this.rows.clear();
		this.openedAt = Util.getMillis();
		boolean anyEnabled = HudManager.elements().stream().anyMatch(HudModule::shown);
		boolean focusHidden = this.focus != null && HudManager.elements().stream().noneMatch(element -> element.module() == this.focus && element.shown());
		if (!anyEnabled || focusHidden) {
			this.drawer = true;
		}

		this.drawerOpen.set(this.drawer ? 1.0F : 0.0F);

		ButtonWidget elements = new ButtonWidget(Component.translatable("imtweakin.gui.hud_layout.elements"), ButtonWidget.Style.GHOST,
			() -> this.drawer = !this.drawer).glyph(Glyph.EYE);
		ButtonWidget reset = new ButtonWidget(Component.translatable("imtweakin.gui.hud_layout.reset_all"), ButtonWidget.Style.GHOST, () -> {
			for (HudModule element : HudManager.elements()) {
				element.position().reset();
			}
		}).glyph(Glyph.RESET).confirm(Component.translatable("imtweakin.gui.confirm"));
		ButtonWidget done = new ButtonWidget(Component.translatable("gui.done"), ButtonWidget.Style.PRIMARY, this::onClose).glyph(Glyph.CHECK);
		this.buttons.clear();
		this.buttons.addAll(List.of(elements, reset, done));
		this.buttons.forEach(this::addRenderableWidget);
		this.dockW = Math.max(this.buttonsWidth(), this.hintsWidth()) + DOCK_PAD * 2;
		this.layoutElements();
		this.placeDock(this.overlap(true) < this.overlap(false));

		for (HudModule element : HudManager.elements()) {
			ElementRow row = new ElementRow(element);
			this.rows.add(row);
			this.addWidget(row);
		}
	}

	// ---- Geometry ----

	private int buttonsWidth() {
		int total = -BUTTON_GAP;
		for (ButtonWidget button : this.buttons) {
			total += button.getWidth() + BUTTON_GAP;
		}

		return total;
	}

	/** Puts the dock at the top or bottom edge and its buttons in it. */
	private void placeDock(final boolean bottom) {
		this.dockAtBottom = bottom;
		int x = (this.width - this.dockW) / 2;
		int y = bottom ? this.height - DOCK_H - 6 : 6;
		this.toolbar = new ScreenRectangle(x, y, this.dockW, DOCK_H);
		int buttonX = x + (this.dockW - this.buttonsWidth()) / 2;
		for (ButtonWidget button : this.buttons) {
			button.setPosition(buttonX, y + DOCK_PAD);
			buttonX += button.getWidth() + BUTTON_GAP;
		}
	}

	/** How much of the HUD the dock would cover at the top or bottom edge. */
	private int overlap(final boolean bottom) {
		int x = (this.width - this.dockW) / 2;
		int y = bottom ? this.height - DOCK_H - 6 : 6;
		int total = 0;
		for (Placed element : this.placed) {
			Bounds b = element.bounds;
			int w = Math.min(x + this.dockW, Math.round(b.x() + b.w())) - Math.max(x, Math.round(b.x()));
			int h = Math.min(y + DOCK_H, Math.round(b.y() + b.h())) - Math.max(y, Math.round(b.y()));
			if (w > 0 && h > 0) {
				total += w * h;
			}
		}

		return total;
	}

	/**
	 * Moves the dock to the other edge when that covers less of the HUD. Never while dragging or while the pointer
	 * is on the dock, so it doesn't jump away from under the mouse.
	 */
	private void updateDock(final int mouseX, final int mouseY) {
		if (this.dragging != null || this.toolbar.containsPoint(mouseX, mouseY)) {
			return;
		}

		if (this.overlap(!this.dockAtBottom) < this.overlap(this.dockAtBottom)) {
			this.placeDock(!this.dockAtBottom);
		}
	}

	private int drawerX() {
		return Math.round(6 - (DRAWER_W + 10) * (1.0F - Anim.ease(this.drawerOpen.peek())));
	}

	private ScreenRectangle drawerRect() {
		int top = this.dockAtBottom ? 6 : this.toolbar.bottom() + 6;
		int bottom = this.dockAtBottom ? this.toolbar.top() - 6 : this.height - 6;
		int height = Math.min(bottom - top, 22 + this.rows.size() * ROW_H + 6);
		return new ScreenRectangle(this.drawerX(), top, DRAWER_W, Math.max(40, height));
	}

	private ScreenRectangle listRect() {
		ScreenRectangle drawer = this.drawerRect();
		return new ScreenRectangle(drawer.left() + 4, drawer.top() + 22, drawer.width() - 8, drawer.height() - 26);
	}

	private int maxDrawerScroll() {
		return Math.max(0, this.rows.size() * ROW_H - this.listRect().height());
	}

	private boolean overDrawer(final double x, final double y) {
		return this.drawerOpen.peek() > 0.5F && this.drawerRect().containsPoint((int) x, (int) y);
	}

	// ---- Drawing ----

	@Override
	public void extractBackground(final GuiGraphicsExtractor graphics) {
		// In a world, show the game as it is (no blur) so elements can be lined up with the real HUD.
		if (this.minecraft.level == null) {
			super.extractBackground(graphics);
		} else {
			graphics.fill(0, 0, this.width, this.height, 0x30000000);
		}
	}

	@Override
	public void extractRenderState(final GuiGraphicsExtractor graphics) {
		this.layoutElements();
		this.drawerOpen.target(this.drawer);
		this.drawerOpen.get();
		int mouseX = graphics.mouseX();
		int mouseY = graphics.mouseY();
		this.updateDock(mouseX, mouseY);
		boolean overUi = this.overDrawer(mouseX, mouseY) || this.toolbar.containsPoint(mouseX, mouseY);
		Placed hovered = this.dragging != null ? this.dragging : overUi ? null : this.elementAt(mouseX, mouseY);
		HudModule highlighted = hovered != null ? hovered.element : this.hoveredRowElement(mouseX, mouseY);

		int accent = Theme.accent();
		if (this.dragging != null) {
			if (this.guideX != null) {
				int gx = Math.round(this.guideX);
				graphics.fill(gx, 0, gx + 1, this.height, Theme.fade(accent, 0.8F));
			}

			if (this.guideY != null) {
				int gy = Math.round(this.guideY);
				graphics.fill(0, gy, this.width, gy + 1, Theme.fade(accent, 0.8F));
			}
		}

		long now = Util.getMillis();
		float focusPulse = 0.0F;
		if (this.focus != null && now - this.openedAt < 2200L) {
			focusPulse = 0.5F + 0.5F * (float) Math.sin((now - this.openedAt) / 140.0);
		}

		for (Placed element : this.placed) {
			Bounds bounds = element.bounds;
			int bx = Math.round(bounds.x());
			int by = Math.round(bounds.y());
			int bw = Math.round(bounds.w());
			int bh = Math.round(bounds.h());
			if (!Theme.hudBackgrounds()) {
				graphics.fill(bx, by, bx + bw, by + bh, 0x18FFFFFF);
			}

			HudManager.draw(graphics, element.element, bounds);
			boolean active = element.element == highlighted;
			boolean focused = this.focus != null && element.element.module() == this.focus && focusPulse > 0.0F;
			int outline = active ? accent : focused ? Theme.fade(accent, focusPulse) : 0x40FFFFFF;
			Draw.outline(graphics, bx - 2, by - 2, bw + 4, bh + 4, outline, 2);
		}

		// Everything below goes on top of the HUD elements (their text and items included).
		graphics.nextStratum();
		if (hovered != null) {
			this.drawNameChip(graphics, hovered, now);
			graphics.requestCursor(CursorTypes.RESIZE_ALL);
		}

		this.drawDrawer(graphics, mouseX, mouseY);

		// Fade the dock while something is dragged over it, so the element stays visible.
		boolean under = this.dragging != null && this.intersects(this.dragging.bounds, this.toolbar);
		float alpha = under ? 0.25F : 1.0F;
		Draw.round(graphics, this.toolbar.left(), this.toolbar.top(), this.toolbar.width(), this.toolbar.height(), Theme.fade(Theme.PANEL, 0.94F * alpha), 4);
		Draw.outline(graphics, this.toolbar.left(), this.toolbar.top(), this.toolbar.width(), this.toolbar.height(), Theme.fade(Theme.HAIRLINE, alpha), 4);
		if (!under) {
			super.extractRenderState(graphics);
			this.drawHints(graphics);
		}
	}

	private boolean intersects(final Bounds b, final ScreenRectangle rect) {
		return b.x() < rect.right() && b.x() + b.w() > rect.left() && b.y() < rect.bottom() && b.y() + b.h() > rect.top();
	}

	/** The element's name (and size while resizing) in a small accent chip above it. */
	private void drawNameChip(final GuiGraphicsExtractor graphics, final Placed element, final long now) {
		Component label = element.element.module().displayName();
		if (this.resized == element.element && now - this.resizedAt < SCALE_CHIP_MS) {
			int percent = (int) Math.round(element.element.position().scale() * 100.0);
			label = Component.translatable("imtweakin.gui.hud_layout.scaled", label, percent);
		}

		int w = this.font.width(label) + 8;
		int h = 12;
		Bounds bounds = element.bounds;
		int x = Math.clamp(Math.round(bounds.x()) - 2, 2, Math.max(2, this.width - w - 2));
		int y = Math.round(bounds.y()) - 2 - h - 2;
		if (y < 2) {
			y = Math.round(bounds.y() + bounds.h()) + 4;
		}

		Draw.round(graphics, x, y, w, h, Theme.accent(), 2);
		Draw.text(graphics, this.font, label, x + 4, y + 2, Theme.onAccent());
	}

	private void drawDrawer(final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY) {
		float open = this.drawerOpen.peek();
		for (ElementRow row : this.rows) {
			row.setVisible(open > 0.01F);
		}

		if (open <= 0.01F) {
			return;
		}

		ScreenRectangle rect = this.drawerRect();
		Draw.round(graphics, rect.left(), rect.top(), rect.width(), rect.height(), Theme.fade(Theme.PANEL, 0.96F), 4);
		Draw.outline(graphics, rect.left(), rect.top(), rect.width(), rect.height(), Theme.HAIRLINE, 4);
		Draw.text(graphics, this.font, Component.translatable("imtweakin.gui.hud_layout.elements"), rect.left() + 8, rect.top() + 8, Theme.TEXT_MUTED);

		ScreenRectangle list = this.listRect();
		this.drawerScroll = Math.clamp(this.drawerScroll, 0, this.maxDrawerScroll());
		graphics.enableScissor(list.left(), list.top(), list.right(), list.bottom());
		for (int i = 0; i < this.rows.size(); i++) {
			ElementRow row = this.rows.get(i);
			row.setClip(list);
			row.setRectangle(list.width(), ROW_H - 2, list.left(), list.top() + i * ROW_H - this.drawerScroll);
			row.extractRenderState(graphics);
		}

		graphics.disableScissor();
	}

	private static final Component[][] HINTS = {
		{Component.translatable("imtweakin.gui.hud_layout.key.drag"), Component.translatable("imtweakin.gui.hud_layout.move")},
		{Component.translatable("imtweakin.gui.hud_layout.key.scroll"), Component.translatable("imtweakin.gui.hud_layout.resize")},
		{Component.translatable("imtweakin.gui.hud_layout.key.right_click"), Component.translatable("imtweakin.gui.hud_layout.reset")}
	};

	private int hintsWidth() {
		int total = -HINT_GAP;
		for (Component[] hint : HINTS) {
			total += this.font.width(hint[0]) + 6 + 4 + this.font.width(hint[1]) + HINT_GAP;
		}

		return Math.max(total, this.font.width(Component.translatable("imtweakin.gui.hud_layout.empty")));
	}

	/** The shortcuts as small key caps under the buttons, or what to do first when the HUD is empty. */
	private void drawHints(final GuiGraphicsExtractor graphics) {
		int y = this.toolbar.top() + DOCK_PAD + ButtonWidget.HEIGHT + 6;
		if (this.placed.isEmpty()) {
			Draw.centered(graphics, this.font, Component.translatable("imtweakin.gui.hud_layout.empty"), this.toolbar.left() + this.dockW / 2, y + 1, Theme.TEXT_MUTED);
			return;
		}

		int total = -HINT_GAP;
		for (Component[] hint : HINTS) {
			total += this.font.width(hint[0]) + 6 + 4 + this.font.width(hint[1]) + HINT_GAP;
		}

		int x = this.toolbar.left() + (this.dockW - total) / 2;
		for (Component[] hint : HINTS) {
			int keyWidth = this.font.width(hint[0]) + 6;
			Draw.round(graphics, x, y - 1, keyWidth, 11, Theme.SURFACE_SELECTED, 2);
			Draw.text(graphics, this.font, hint[0], x + 3, y + 1, Theme.TEXT);
			x += keyWidth + 4;
			Draw.text(graphics, this.font, hint[1], x, y + 1, Theme.TEXT_MUTED);
			x += this.font.width(hint[1]) + HINT_GAP;
		}
	}

	private @Nullable HudModule hoveredRowElement(final int mouseX, final int mouseY) {
		if (!this.overDrawer(mouseX, mouseY)) {
			return null;
		}

		for (ElementRow row : this.rows) {
			if (row.isMouseOver(mouseX, mouseY)) {
				return row.element;
			}
		}

		return null;
	}

	// ---- Input ----

	@Override
	public boolean mouseClicked(final MouseButtonEvent event, final boolean doubleClick) {
		if (super.mouseClicked(event, doubleClick)) {
			return true;
		}

		if (this.overDrawer(event.x(), event.y()) || this.toolbar.containsPoint((int) event.x(), (int) event.y())) {
			return true;
		}

		this.layoutElements();
		Placed element = this.elementAt(event.x(), event.y());
		if (element == null) {
			return false;
		}

		if (event.isRightMouse()) {
			element.element.position().reset();
			return true;
		}

		if (event.isLeftMouse()) {
			this.dragging = element;
			this.grabX = event.x() - element.bounds.x();
			this.grabY = event.y() - element.bounds.y();
			return true;
		}

		return false;
	}

	@Override
	public boolean mouseDragged(final MouseButtonEvent event, final double dx, final double dy) {
		if (this.dragging == null) {
			return super.mouseDragged(event, dx, dy);
		}

		Bounds bounds = this.dragging.bounds;
		double freeX = this.width - bounds.w();
		double freeY = this.height - bounds.h();
		double left = this.snap(event.x() - this.grabX, bounds.w(), this.width, true);
		double top = this.snap(event.y() - this.grabY, bounds.h(), this.height, false);
		this.dragging.element.position().set(freeX <= 0.0 ? 0.0 : left / freeX, freeY <= 0.0 ? 0.0 : top / freeY);
		return true;
	}

	@Override
	public boolean mouseReleased(final MouseButtonEvent event) {
		if (this.dragging != null) {
			this.dragging = null;
			this.guideX = null;
			this.guideY = null;
			return true;
		}

		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseScrolled(final double x, final double y, final double scrollX, final double scrollY) {
		if (this.overDrawer(x, y)) {
			this.drawerScroll = Math.clamp(this.drawerScroll - (int) Math.round(scrollY * ROW_H), 0, this.maxDrawerScroll());
			return true;
		}

		this.layoutElements();
		Placed element = this.dragging != null ? this.dragging : this.elementAt(x, y);
		if (element == null || scrollY == 0.0) {
			return super.mouseScrolled(x, y, scrollX, scrollY);
		}

		HudPosition position = element.element.position();
		double scale = position.scale() + Math.signum(scrollY) * SCALE_STEP;
		position.setScale(Math.round(scale * 20.0) / 20.0);
		this.resized = element.element;
		this.resizedAt = Util.getMillis();
		return true;
	}

	@Override
	public boolean keyPressed(final KeyEvent event) {
		if (event.isEscape()) {
			this.onClose();
			return true;
		}

		return super.keyPressed(event);
	}

	@Override
	public void onClose() {
		ConfigManager.save();
		this.minecraft.gui.setScreen(this.lastScreen);
	}

	/**
	 * Snaps the element's start, centre or end to the screen's edges and centre, or to another element's edges
	 * and centre, when within a few pixels, and remembers the line it snapped to so it can be drawn.
	 */
	private double snap(final double start, final double size, final int screen, final boolean horizontal) {
		List<Double> lines = new ArrayList<>(List.of(0.0, screen / 2.0, (double) screen));
		for (Placed other : this.placed) {
			if (this.dragging != null && other.element == this.dragging.element) {
				continue;
			}

			Bounds b = other.bounds;
			double from = horizontal ? b.x() : b.y();
			double length = horizontal ? b.w() : b.h();
			lines.add(from);
			lines.add(from + length / 2.0);
			lines.add(from + length);
		}

		double best = SNAP;
		Double snapped = null;
		Double guide = null;
		for (double anchor : new double[] {0.0, size / 2.0, size}) {
			for (double line : lines) {
				double distance = Math.abs(start + anchor - line);
				if (distance < best) {
					best = distance;
					snapped = line - anchor;
					guide = line;
				}
			}
		}

		// Screen edges need no guide line: the edge itself shows it.
		boolean edge = guide != null && (guide <= 0.0 || guide >= screen);
		Float guideLine = guide == null || edge ? null : guide.floatValue();
		if (horizontal) {
			this.guideX = guideLine;
		} else {
			this.guideY = guideLine;
		}

		double result = snapped != null ? snapped : start;
		return Math.clamp(result, 0.0, Math.max(0.0, screen - size));
	}

	private void layoutElements() {
		this.placed.clear();
		for (HudModule element : HudManager.elements()) {
			if (element.shown()) {
				Bounds bounds = HudManager.layout(element, this.width, this.height, true);
				if (bounds != null) {
					Placed entry = new Placed(element, bounds);
					this.placed.add(entry);
					if (this.dragging != null && this.dragging.element == element) {
						this.dragging = entry;
					}
				}
			}
		}
	}

	private @Nullable Placed elementAt(final double x, final double y) {
		for (int i = this.placed.size() - 1; i >= 0; i--) {
			if (this.placed.get(i).bounds.contains(x, y)) {
				return this.placed.get(i);
			}
		}

		return null;
	}

	private record Placed(HudModule element, Bounds bounds) {
	}

	/** A HUD element in the Elements list: icon, name and switch. Clicking anywhere on it toggles the element. */
	private final class ElementRow extends UiWidget {
		private final HudModule element;
		private final Anim knob;

		ElementRow(final HudModule element) {
			super(DRAWER_W - 8, ROW_H - 2, element.name());
			this.element = element;
			this.knob = new Anim(22.0F, element.shown() ? 1.0F : 0.0F);
		}

		@Override
		protected void onPress() {
			this.element.setShown(!this.element.shown());
		}

		@Override
		protected void draw(final GuiGraphicsExtractor graphics, final float hover) {
			Module module = this.element.module();
			boolean pointed = HudEditorScreen.this.focus == module && Util.getMillis() - HudEditorScreen.this.openedAt < 2200L;
			int background = pointed ? Theme.fade(Theme.accent(), 0.2F) : Theme.fade(Theme.SURFACE_HOVER, hover);
			Draw.round(graphics, this.getX(), this.getY(), this.width, this.height, background, 2);
			Icons.of(module).draw(graphics, this.getX() + 2, this.getY() + (this.height - 16) / 2);
			int textColor = this.element.shown() ? Theme.TEXT : Theme.TEXT_MUTED;
			Draw.clipped(graphics, this.font, this.getMessage(), this.getX() + 21, this.getY() + (this.height - 8) / 2, this.width - 21 - 26, textColor);
			this.knob.target(this.element.shown());
			SwitchWidget.drawSwitch(graphics, this.getX() + this.width - 21, this.getY() + (this.height - 10) / 2, this.knob.get(), hover, true);
		}
	}
}
