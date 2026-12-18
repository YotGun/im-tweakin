package dev.yotgun.imtweakin.client.gui;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.cursor.CursorTypes;
import dev.yotgun.imtweakin.client.config.Choices.HudStyle;
import dev.yotgun.imtweakin.client.config.ConfigManager;
import dev.yotgun.imtweakin.client.config.HudPosition;
import dev.yotgun.imtweakin.client.config.Module;
import dev.yotgun.imtweakin.client.config.Modules;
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
 * #41: the HUD editor. Drag elements to move them, scroll over one to resize it, click to select and nudge with
 * arrow keys (Shift for 5px), R to reset, Delete/H to hide, right-click to reset. Displays faint vanilla HUD
 * exclusion zones (Hotbar, Boss Bars, Chat, Scoreboard) and snaps to the safe screen margin and hotbar edges.
 */
public final class HudEditorScreen extends Screen {
	private static final int SNAP = 5;
	private static final double SCALE_STEP = 0.1;
	private static final int DRAWER_W = 152;
	private static final int ROW_H = 20;
	private static final long SCALE_CHIP_MS = 900L;
	private static final int DOCK_PAD = 5;
	private static final int DOCK_H = DOCK_PAD + ButtonWidget.HEIGHT + 6 + 11 + DOCK_PAD;
	private static final int BUTTON_GAP = 4;
	private static final int HINT_GAP = 8;

	private final @Nullable Screen lastScreen;
	private final @Nullable Module focus;
	private final List<Placed> placed = new ArrayList<>();
	private final List<ElementRow> rows = new ArrayList<>();
	private final Anim drawerOpen = new Anim(16.0F);
	private final Anim dockYAnim = new Anim(14.0F);
	private final Anim dockAlpha = new Anim(16.0F, 1.0F);
	private boolean drawer;
	private int drawerScroll;
	private @Nullable Placed dragging;
	private @Nullable HudModule selected;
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
	private boolean dockInitialized;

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
		ButtonWidget styleBtn = new ButtonWidget(styleButtonLabel(), ButtonWidget.Style.GHOST, () -> {
			HudStyle[] values = HudStyle.values();
			HudStyle next = values[(Modules.INTERFACE_HUD_STYLE.get().ordinal() + 1) % values.length];
			Modules.INTERFACE_HUD_STYLE.set(next);
			this.rebuildWidgets();
		});
		ButtonWidget reset = new ButtonWidget(Component.translatable("imtweakin.gui.hud_layout.reset_all"), ButtonWidget.Style.GHOST, () -> {
			for (HudModule element : HudManager.elements()) {
				element.position().reset();
			}
		}).glyph(Glyph.RESET).confirm(Component.translatable("imtweakin.gui.confirm"));
		ButtonWidget done = new ButtonWidget(Component.translatable("gui.done"), ButtonWidget.Style.PRIMARY, this::onClose).glyph(Glyph.CHECK);
		this.buttons.clear();
		this.buttons.addAll(List.of(elements, styleBtn, reset, done));
		this.buttons.forEach(this::addRenderableWidget);
		this.dockW = Math.max(this.buttonsWidth(), this.hintsWidth()) + DOCK_PAD * 2;
		this.layoutElements();
		this.dockInitialized = false;
		this.placeDock(this.overlap(true) < this.overlap(false), true);

		for (HudModule element : HudManager.elements()) {
			ElementRow row = new ElementRow(element);
			this.rows.add(row);
			this.addWidget(row);
		}
	}

	private static Component styleButtonLabel() {
		return Component.translatable("imtweakin.choice." + Modules.INTERFACE_HUD_STYLE.get().name().toLowerCase(java.util.Locale.ROOT));
	}

	// ---- Geometry ----

	private int buttonsWidth() {
		int total = -BUTTON_GAP;
		for (ButtonWidget button : this.buttons) {
			total += button.getWidth() + BUTTON_GAP;
		}

		return total;
	}

	private int targetDockY(final boolean bottom) {
		return bottom ? this.height - DOCK_H - 6 : 6;
	}

	/** Sets the dock target edge (top or bottom) and smoothly eases its vertical position. */
	private void placeDock(final boolean bottom, final boolean snap) {
		this.dockAtBottom = bottom;
		int targetY = this.targetDockY(bottom);
		if (snap || !this.dockInitialized) {
			this.dockYAnim.set(targetY);
			this.dockInitialized = true;
		} else {
			this.dockYAnim.target(targetY);
		}
		this.applyDockPosition(Math.round(this.dockYAnim.peek()));
	}

	private void applyDockPosition(final int y) {
		int x = (this.width - this.dockW) / 2;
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
		int y = this.targetDockY(bottom);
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

	private void updateDock(final int mouseX, final int mouseY) {
		if (this.dragging != null) {
			// Immediately glide the dock to the opposite edge whenever a dragged element approaches it,
			// so nothing ever blocks placing HUD elements at the very top or bottom of the screen.
			// Tests the dock's resting place at each edge, not its animated position: while it glides across, the
			// moving rectangle would otherwise hit the element again and send it straight back.
			if (this.intersects(this.dragging.bounds, this.dockZone(this.dockAtBottom))
				&& !this.intersects(this.dragging.bounds, this.dockZone(!this.dockAtBottom))) {
				this.placeDock(!this.dockAtBottom, false);
			}
		} else if (!this.toolbar.containsPoint(mouseX, mouseY)) {
			if (this.overlap(!this.dockAtBottom) < this.overlap(this.dockAtBottom)) {
				this.placeDock(!this.dockAtBottom, false);
			}
		}

		this.dockYAnim.target(this.targetDockY(this.dockAtBottom));
		this.applyDockPosition(Math.round(this.dockYAnim.get()));
	}

	/** The area the dock covers when resting at the top or bottom edge, with a little room around it. */
	private ScreenRectangle dockZone(final boolean bottom) {
		int pad = 10;
		int x = (this.width - this.dockW) / 2;
		return new ScreenRectangle(x - pad, this.targetDockY(bottom) - pad, this.dockW + pad * 2, DOCK_H + pad * 2);
	}

	private int drawerX() {
		// No double-easing: drawerOpen is already an exponential Anim.
		return Math.round(6 - (DRAWER_W + 10) * (1.0F - this.drawerOpen.peek()));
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

		// Faint vanilla exclusion zones (Hotbar, Boss Bars, Chat, Scoreboard) so players can avoid collisions.
		this.drawExclusionZones(graphics);

		boolean overUi = this.overDrawer(mouseX, mouseY) || this.toolbar.containsPoint(mouseX, mouseY);
		Placed hovered = this.dragging != null ? this.dragging : overUi ? null : this.elementAt(mouseX, mouseY);
		HudModule highlighted = hovered != null ? hovered.element : this.hoveredRowElement(mouseX, mouseY);

		int accent = Theme.accent();
		if (this.dragging != null) {
			if (this.guideX != null) {
				int gx = Math.round(this.guideX);
				graphics.fill(gx, 0, gx + 1, this.height, Theme.fade(accent, 0.85F));
			}

			if (this.guideY != null) {
				int gy = Math.round(this.guideY);
				graphics.fill(0, gy, this.width, gy + 1, Theme.fade(accent, 0.85F));
			}
		}

		long now = Util.getMillis();
		float focusPulse = 0.0F;
		if (this.focus != null && now - this.openedAt < 2200L) {
			focusPulse = 0.5F + 0.5F * (float) Math.sin((now - this.openedAt) / 140.0);
		}

		if (Theme.hudStyle() == HudStyle.UNIFIED) {
			HudManager.drawUnifiedBar(graphics, this.minecraft, true);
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
			boolean active = element.element == highlighted || element.element == this.selected;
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

		// Smoothly fade the dock while something is dragged over it, so the element stays visible.
		boolean under = this.dragging != null && this.intersects(this.dragging.bounds, this.toolbar);
		this.dockAlpha.target(under ? 0.25F : 1.0F);
		float alpha = this.dockAlpha.get();
		Draw.round(graphics, this.toolbar.left(), this.toolbar.top(), this.toolbar.width(), this.toolbar.height(), Theme.fade(Theme.PANEL, 0.94F * alpha), 4);
		Draw.outline(graphics, this.toolbar.left(), this.toolbar.top(), this.toolbar.width(), this.toolbar.height(), Theme.fade(Theme.HAIRLINE, alpha), 4);
		if (alpha > 0.45F) {
			super.extractRenderState(graphics);
			this.drawHints(graphics);
		}
	}

	/** Draws faint wireframe guides for vanilla HUD regions (Hotbar, Boss Bar, Chat, Scoreboard). */
	private void drawExclusionZones(final GuiGraphicsExtractor graphics) {
		int fill = 0x0CFFFFFF;
		int border = 0x22FFFFFF;
		int labelColor = 0x55EEF0F3;
		int midX = this.width / 2;

		// Hotbar + health/food/XP area
		this.zone(graphics, midX - 91, this.height - 40, 182, 40, Component.literal("Hotbar"), fill, border, labelColor);
		// Boss Bar zone
		this.zone(graphics, midX - 91, 4, 182, 20, Component.literal("Boss Bar"), fill, border, labelColor);
		// Chat zone
		int chatW = Math.min(200, Math.max(120, this.width / 3));
		this.zone(graphics, 4, this.height - 108, chatW, 64, Component.literal("Chat"), fill, border, labelColor);
		// Safe screen margin guide
		int m = Theme.hudMargin();
		if (m > 0) {
			Draw.outline(graphics, m, m, Math.max(2, this.width - m * 2), Math.max(2, this.height - m * 2), 0x16FFFFFF, 0);
		}
	}

	private void zone(final GuiGraphicsExtractor graphics, final int x, final int y, final int w, final int h,
		final Component label, final int fill, final int border, final int labelColor) {
		Draw.round(graphics, x, y, w, h, fill, 2);
		Draw.outline(graphics, x, y, w, h, border, 2);
		Draw.centered(graphics, this.font, label, x + w / 2, y + (h - 8) / 2, labelColor);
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
		{Component.translatable("imtweakin.gui.hud_layout.key.arrows"), Component.translatable("imtweakin.gui.hud_layout.nudge")},
		{Component.translatable("imtweakin.gui.hud_layout.key.right_click"), Component.translatable("imtweakin.gui.hud_layout.reset")}
	};

	private int hintsWidth() {
		int total = -HINT_GAP;
		for (Component[] hint : HINTS) {
			total += this.font.width(hint[0]) + 6 + 4 + this.font.width(hint[1]) + HINT_GAP;
		}

		return Math.max(total, this.font.width(Component.translatable("imtweakin.gui.hud_layout.empty")));
	}

	private void drawHints(final GuiGraphicsExtractor graphics) {
		int y = this.toolbar.top() + DOCK_PAD + ButtonWidget.HEIGHT + 6;
		if (this.placed.isEmpty() && Theme.hudStyle() != HudStyle.UNIFIED) {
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
			this.selected = null;
			return false;
		}

		this.selected = element.element;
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
		int margin = Theme.hudMargin();
		double left = this.snap(event.x() - this.grabX, bounds.w(), this.width, margin, true);
		double top = this.snap(event.y() - this.grabY, bounds.h(), this.height, margin, false);
		this.dragging.element.position().setFromScreen(left, top, bounds.w(), bounds.h(), this.width, this.height, margin);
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

		if (this.selected != null) {
			int step = event.hasShiftDown() ? 5 : 1;
			int key = event.key();
			if (key == InputConstants.KEY_LEFT) {
				this.selected.position().nudge(-step, 0);
				return true;
			}
			if (key == InputConstants.KEY_RIGHT) {
				this.selected.position().nudge(step, 0);
				return true;
			}
			if (key == InputConstants.KEY_UP) {
				this.selected.position().nudge(0, -step);
				return true;
			}
			if (key == InputConstants.KEY_DOWN) {
				this.selected.position().nudge(0, step);
				return true;
			}
			if (key == InputConstants.KEY_R) {
				this.selected.position().reset();
				return true;
			}
			if (key == InputConstants.KEY_DELETE || key == InputConstants.KEY_H) {
				this.selected.setShown(false);
				this.selected = null;
				return true;
			}
		}

		return super.keyPressed(event);
	}

	@Override
	public void onClose() {
		ConfigManager.save();
		this.minecraft.gui.setScreen(this.lastScreen);
	}

	/**
	 * Snaps the element's start, centre or end to the safe screen margin, screen centre, hotbar edges,
	 * or to another element's edges/centre when within a few pixels.
	 */
	private double snap(final double start, final double size, final int screen, final int margin, final boolean horizontal) {
		List<Double> lines = new ArrayList<>();
		lines.add((double) margin);
		lines.add(screen / 2.0);
		lines.add((double) (screen - margin));
		if (horizontal) {
			lines.add(screen / 2.0 - 91.0);
			lines.add(screen / 2.0 + 91.0);
		} else {
			lines.add((double) (screen - 22));
		}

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
			// Also snap with a tidy 4px gap next to sibling elements.
			lines.add(from - 4.0);
			lines.add(from + length + 4.0);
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

		Float guideLine = guide == null ? null : guide.floatValue();
		if (horizontal) {
			this.guideX = guideLine;
		} else {
			this.guideY = guideLine;
		}

		double result = snapped != null ? snapped : start;
		return Math.clamp(result, margin, Math.max(margin, screen - margin - size));
	}

	private void layoutElements() {
		this.placed.clear();
		boolean unified = Theme.hudStyle() == HudStyle.UNIFIED;
		for (HudModule element : HudManager.elements()) {
			if (!element.shown()) {
				continue;
			}
			if (unified && HudManager.isMergedIntoUnifiedBar(element)) {
				continue;
			}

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
