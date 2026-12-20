package dev.yotgun.imtweakin.client.gui.ui;

import com.mojang.blaze3d.platform.cursor.CursorTypes;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * The list a {@link DropdownWidget} opens: a search box on top (focused, so you can type right away) and the
 * matching values below, scrolled with the wheel or the arrow keys. Click a value or press Enter to pick it; click
 * outside or press Esc to close without changing anything. In multi mode each click picks or unpicks a value
 * (shown with a check box) and the list stays open; the values picked when it opened are listed first.
 */
public final class DropdownPicker implements Popup {
	private static final int PAD = 4;
	private static final int ROW = 12;
	private static final int SEARCH_H = 14;
	private static final int MAX_ROWS = 10;
	private static final int CHECK = 7;

	private final Font font = Minecraft.getInstance().font;
	private final DropdownWidget dropdown;
	private final List<String> all;
	private final List<String> shown = new ArrayList<>();
	private final TextField search;
	private final int x;
	private final int y;
	private final int width;
	private final int height;
	private final Tween openAnim = new Tween(0.14F);
	private final Anim scrollAnim = new Anim(20.0F, 0.0F);
	private boolean closing;
	private boolean draggingScrollbar;
	private double scrollbarGrab;
	private int scroll;
	private int highlighted;
	private double wheel;
	private final int capacity;
	private boolean done;

	/** Opens below the dropdown (or above it if there's no room), kept inside {@code bounds}. */
	public DropdownPicker(final DropdownWidget dropdown, final int boundsX, final int boundsY, final int boundsW, final int boundsH) {
		this.dropdown = dropdown;
		this.all = new ArrayList<>(dropdown.values());
		if (dropdown.isMulti()) {
			// Picked values first, including any that aren't in the list (so they can still be unpicked).
			List<String> picked = dropdown.picked();
			this.all.removeAll(picked);
			this.all.addAll(0, picked);
		} else if (!this.all.contains(dropdown.value())) {
			this.all.add(0, dropdown.value());
		}

		int widest = 0;
		for (String value : this.all) {
			widest = Math.max(widest, this.font.width(dropdown.name(value)));
		}

		this.width = Math.min(boundsW - 4, Math.max(dropdown.getWidth(), Math.min(widest + PAD * 2 + 8 + this.checkWidth(), 200)));
		this.capacity = Math.clamp((boundsH - 4 - 3 * PAD - SEARCH_H) / ROW, 1, MAX_ROWS);
		this.height = PAD + SEARCH_H + PAD + Math.min(this.capacity, Math.max(1, this.all.size())) * ROW + PAD;
		int px = dropdown.getX() + dropdown.getWidth() - this.width;
		int py = dropdown.getY() + dropdown.getHeight() + 3;
		if (py + this.height > boundsY + boundsH) {
			py = dropdown.getY() - this.height - 3;
		}

		this.x = Math.clamp(px, boundsX + 2, Math.max(boundsX + 2, boundsX + boundsW - this.width - 2));
		this.y = Math.clamp(py, boundsY + 2, Math.max(boundsY + 2, boundsY + boundsH - this.height - 2));

		this.search = new TextField(Component.translatable("imtweakin.gui.search"), 64).glyph(Glyph.SEARCH)
			.hint(Component.translatable("imtweakin.gui.search"));
		this.search.place(this.x + PAD, this.y + PAD, this.width - PAD * 2, SEARCH_H);
		this.search.setResponder(text -> this.filter());
		this.search.setFocused(true);
		this.filter();

		// Start with the current value in view.
		int current = this.shown.indexOf(dropdown.value());
		if (current >= 0) {
			this.highlighted = current;
			this.scroll = Math.clamp(current - this.capacity / 2, 0, this.maxScroll());
			this.scrollAnim.set(this.scroll * ROW);
		}
		this.openAnim.restart();
	}

	private void filter() {
		String query = this.search.getValue().trim().toLowerCase(Locale.ROOT);
		this.shown.clear();
		for (String value : this.all) {
			if (query.isEmpty() || this.dropdown.name(value).getString().toLowerCase(Locale.ROOT).contains(query)
				|| value.toLowerCase(Locale.ROOT).contains(query)) {
				this.shown.add(value);
			}
		}

		this.scroll = 0;
		this.scrollAnim.set(0.0F);
		this.highlighted = 0;
	}

	/** Room for the check box in front of each value in multi mode. */
	private int checkWidth() {
		return this.dropdown.isMulti() ? CHECK + 4 : 0;
	}

	private int rows() {
		return Math.min(this.capacity, Math.max(1, this.all.size()));
	}

	private int maxScroll() {
		return Math.max(0, this.shown.size() - this.rows());
	}

	private int listY() {
		return this.y + PAD + SEARCH_H + PAD;
	}

	private int rowW() {
		return this.width - PAD * 2 - (this.maxScroll() > 0 ? 5 : 0);
	}

	private int scrollbarX() {
		return this.x + this.width - PAD - 2;
	}

	private int thumbHeight() {
		int listH = this.rows() * ROW;
		return Math.min(listH, Math.max(8, listH * this.rows() / Math.max(1, this.shown.size())));
	}

	private int thumbY(final float scrollPx) {
		int listH = this.rows() * ROW;
		int thumbH = this.thumbHeight();
		int max = this.maxScroll();
		float frac = max == 0 ? 0.0F : Math.clamp(scrollPx / (max * (float) ROW), 0.0F, 1.0F);
		return this.listY() + Math.round((listH - thumbH) * frac);
	}

	private void dragScrollbar(final double mouseY) {
		int track = this.rows() * ROW - this.thumbHeight();
		double frac = track <= 0 ? 0.0 : Math.clamp((mouseY - this.scrollbarGrab - this.listY()) / track, 0.0, 1.0);
		this.scroll = (int) Math.round(frac * this.maxScroll());
		this.scrollAnim.set(this.scroll * (float) ROW);
	}

	private int rowAt(final double mouseX, final double mouseY) {
		if (!Draw.inside(mouseX, mouseY, this.x + PAD, this.listY(), this.rowW(), this.rows() * ROW)) {
			return -1;
		}

		int row = (int) Math.floor((mouseY - this.listY() + this.scrollAnim.peek()) / ROW);
		return row >= 0 && row < this.shown.size() ? row : -1;
	}

	private void pick(final int row) {
		if (row >= 0 && row < this.shown.size()) {
			this.dropdown.select(this.shown.get(row));
			this.done = !this.dropdown.isMulti();
		}
	}

	@Override
	public void close() {
		if (!this.closing) {
			this.closing = true;
			this.draggingScrollbar = false;
			this.search.setFocused(false);
			this.openAnim.play(false);
		}
	}

	@Override
	public boolean closing() {
		return this.closing;
	}

	@Override
	public boolean closed() {
		return this.closing && this.openAnim.closed();
	}

	@Override
	public void render(final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY) {
		graphics.nextStratum();
		try (var fade = new MenuFade(this.openAnim.get())) {
			if (this.closing) {
				graphics.extractWithoutMouse(() -> this.drawContents(graphics, -1, -1));
			} else {
				this.drawContents(graphics, mouseX, mouseY);
			}
		}
	}

	private void drawContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		Draw.round(graphics, this.x - 1, this.y + 1, this.width + 2, this.height + 2, 0x50000000, 3);
		Draw.round(graphics, this.x, this.y, this.width, this.height, 0xFF1A1C21, 3);
		Draw.outline(graphics, this.x, this.y, this.width, this.height, 0x2EFFFFFF, 3);
		this.search.extractRenderState(graphics);

		int listY = this.listY();
		int listH = this.rows() * ROW;
		int rowW = this.rowW();
		if (this.shown.isEmpty()) {
			Draw.text(graphics, this.font, Component.translatable("imtweakin.gui.no_results"), this.x + PAD + 3, listY + 2, Theme.TEXT_DISABLED);
		}

		this.scrollAnim.target(this.scroll * ROW);
		float scrollPx = this.scrollAnim.get();
		int firstRow = Math.max(0, (int) Math.floor(scrollPx / ROW));
		int lastRow = Math.min(this.shown.size() - 1, firstRow + this.rows() + 1);

		int hovered = this.rowAt(mouseX, mouseY);
		int check = this.checkWidth();
		graphics.enableScissor(this.x + PAD, listY, this.x + PAD + rowW, listY + listH);
		for (int index = firstRow; index <= lastRow; index++) {
			String value = this.shown.get(index);
			float rowYf = listY + index * ROW - scrollPx;
			int rowY = Math.round(rowYf);
			if (index == hovered || index == this.highlighted) {
				Draw.round(graphics, this.x + PAD, rowY, rowW, ROW, index == hovered ? Theme.SURFACE_HOVER : Theme.SURFACE, 2);
			}

			boolean chosen = this.dropdown.isPicked(value);
			if (check > 0) {
				int boxX = this.x + PAD + 3;
				int boxY = rowY + (ROW - CHECK) / 2;
				if (chosen) {
					Draw.round(graphics, boxX, boxY, CHECK, CHECK, Theme.accent(), 1);
				} else {
					Draw.outline(graphics, boxX, boxY, CHECK, CHECK, Theme.TEXT_MUTED, 1);
				}
			}

			Draw.clipped(graphics, this.font, this.dropdown.name(value), this.x + PAD + 3 + check, rowY + 2, rowW - 6 - check,
				chosen ? Theme.accentText() : index == hovered ? Theme.TEXT : Theme.mix(Theme.TEXT_MUTED, Theme.TEXT, 0.4F));
		}
		graphics.disableScissor();

		boolean overBar = this.maxScroll() > 0 && Draw.inside(mouseX, mouseY, this.scrollbarX() - 2, listY, 6, listH);
		if (this.maxScroll() > 0) {
			int thumbH = this.thumbHeight();
			int thumbY = this.thumbY(scrollPx);
			int barX = this.scrollbarX();
			graphics.fill(barX, listY, barX + 2, listY + listH, Theme.TRACK);
			graphics.fill(barX, thumbY, barX + 2, thumbY + thumbH, overBar || this.draggingScrollbar ? Theme.TEXT : Theme.TEXT_MUTED);
		}

		if (hovered >= 0 || overBar || this.draggingScrollbar) {
			graphics.requestCursor(CursorTypes.POINTING_HAND);
		}
	}

	@Override
	public boolean mouseClicked(final MouseButtonEvent event, final boolean doubleClick) {
		if (!Draw.inside(event.x(), event.y(), this.x, this.y, this.width, this.height)) {
			return false;
		}

		if (this.search.mouseClicked(event, doubleClick)) {
			this.search.setFocused(true);
			return true;
		}

		if (event.isLeftMouse() && this.maxScroll() > 0 && Draw.inside(event.x(), event.y(), this.scrollbarX() - 2, this.listY(), 6, this.rows() * ROW)) {
			int thumbY = this.thumbY(this.scrollAnim.peek());
			int thumbH = this.thumbHeight();
			this.scrollbarGrab = event.y() >= thumbY && event.y() < thumbY + thumbH ? event.y() - thumbY : thumbH / 2.0;
			this.draggingScrollbar = true;
			this.dragScrollbar(event.y());
			return true;
		}

		this.pick(this.rowAt(event.x(), event.y()));
		return true;
	}

	@Override
	public void mouseDragged(final MouseButtonEvent event) {
		if (this.draggingScrollbar) {
			this.dragScrollbar(event.y());
		} else if (this.search.isFocused()) {
			this.search.mouseDragged(event, 0, 0);
		}
	}

	@Override
	public void mouseReleased(final MouseButtonEvent event) {
		this.draggingScrollbar = false;
	}

	@Override
	public void mouseScrolled(final double mouseX, final double mouseY, final double scrollY) {
		this.wheel += scrollY * 2;
		int steps = (int) this.wheel;
		this.wheel -= steps;
		this.scroll = Math.clamp(this.scroll - steps, 0, this.maxScroll());
		this.highlighted = Math.clamp(this.highlighted, this.scroll, this.scroll + this.rows() - 1);
	}

	@Override
	public boolean keyPressed(final KeyEvent event) {
		if (event.isConfirmation()) {
			this.pick(this.highlighted);
			return true;
		}

		if (event.isUp() || event.isDown()) {
			if (!this.shown.isEmpty()) {
				this.highlighted = Math.clamp(this.highlighted + (event.isUp() ? -1 : 1), 0, this.shown.size() - 1);
				if (this.highlighted < this.scroll) {
					this.scroll = this.highlighted;
				} else if (this.highlighted >= this.scroll + this.rows()) {
					this.scroll = this.highlighted - this.rows() + 1;
				}
			}

			return true;
		}

		return this.search.keyPressed(event);
	}

	@Override
	public boolean charTyped(final CharacterEvent event) {
		this.search.setFocused(true);
		return this.search.charTyped(event);
	}

	@Override
	public boolean done() {
		return this.done;
	}
}
