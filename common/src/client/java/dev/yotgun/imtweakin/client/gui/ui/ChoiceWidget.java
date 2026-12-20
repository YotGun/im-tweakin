package dev.yotgun.imtweakin.client.gui.ui;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/**
 * Picks one of a few values. With up to three short options every choice is visible at once as a segmented
 * control (one click, nothing hidden). Longer lists become a compact "‹ value ›" cycler: click the right side
 * (or left-click) for the next value, the left side (or right-click) for the previous one.
 */
public final class ChoiceWidget<T> extends UiWidget {
	public static final int HEIGHT = 14;
	private static final int SEGMENT_PADDING = 8;

	private final List<T> values;
	private final Supplier<T> getter;
	private final Consumer<T> setter;
	private final Function<T, Component> names;
	private final Anim selection;
	private boolean segmented;

	public ChoiceWidget(final Component name, final List<T> values, final Supplier<T> getter, final Consumer<T> setter, final Function<T, Component> names, final int width) {
		super(width, HEIGHT, name);
		this.values = List.copyOf(values);
		this.getter = getter;
		this.setter = setter;
		this.names = names;
		this.selection = new Anim(22.0F, Math.max(0, this.values.indexOf(getter.get())));
		this.updateMode();
	}

	private void updateMode() {
		if (this.values.size() > 3 || this.values.isEmpty()) {
			this.segmented = false;
			return;
		}

		int segment = this.width / this.values.size();
		boolean fits = true;
		for (T value : this.values) {
			fits &= this.font.width(this.names.apply(value)) + SEGMENT_PADDING <= segment;
		}

		this.segmented = fits;
	}

	@Override
	public void setWidth(final int width) {
		super.setWidth(width);
		this.updateMode();
	}

	private int index() {
		return Math.max(0, this.values.indexOf(this.getter.get()));
	}

	private void select(final int index) {
		int count = this.values.size();
		if (count == 0) {
			return;
		}
		this.setter.accept(this.values.get(Math.floorMod(index, count)));
	}

	@Override
	protected void draw(final GuiGraphicsExtractor graphics, final float hover) {
		int x = this.getX();
		int y = this.getY();
		Draw.round(graphics, x, y, this.width, this.height, Theme.mix(Theme.FIELD, Theme.SURFACE, hover * 0.6F), 2);
		if (this.segmented) {
			this.drawSegments(graphics, x, y);
		} else {
			this.drawCycler(graphics, x, y, hover);
		}
	}

	private void drawSegments(final GuiGraphicsExtractor graphics, final int x, final int y) {
		int count = this.values.size();
		int selected = this.index();
		this.selection.target(selected);
		float position = this.selection.get();
		int segment = this.width / count;
		float exactEnd = (position + 1.0F >= count)
			? this.width - 1.0F
			: (position + 1.0F) * segment + Math.max(0.0F, position - (count - 2)) * (this.width - count * segment) - 1.0F;
		int pillLeft = x + 1 + Math.round(position * segment);
		int pillRight = x + Math.round(Math.min(this.width - 1.0F, exactEnd));
		int pillW = Math.max(2, pillRight - pillLeft);
		Draw.round(graphics, pillLeft, y + 1, pillW, this.height - 2, this.active ? Theme.SURFACE_SELECTED : Theme.SURFACE, 2);

		int mouseX = this.isHovered() ? graphics.mouseX() : -1;
		for (int i = 0; i < count; i++) {
			int segX = x + i * segment;
			int segW = i == count - 1 ? this.width - i * segment : segment;
			boolean chosen = i == selected;
			boolean pointed = mouseX >= segX && mouseX < segX + segW;
			int color = !this.active ? Theme.TEXT_DISABLED : chosen ? Theme.TEXT : pointed ? Theme.mix(Theme.TEXT_MUTED, Theme.TEXT, 0.6F) : Theme.TEXT_MUTED;
			Component label = this.names.apply(this.values.get(i));
			Draw.text(graphics, this.font, Draw.ellipsize(this.font, label, segW - 4), segX + (segW - Math.min(this.font.width(label), segW - 4)) / 2, y + (this.height - 8) / 2, color);
		}
	}

	private void drawCycler(final GuiGraphicsExtractor graphics, final int x, final int y, final float hover) {
		int arrows = this.labelColor(hover);
		Glyph.BACK.drawCentered(graphics, x + 2, y, 8, this.height, arrows);
		Glyph.CHEVRON.drawCentered(graphics, x + this.width - 10, y, 8, this.height, arrows);
		Component label = this.names.apply(this.getter.get());
		int maxWidth = this.width - 24;
		int textWidth = Math.min(this.font.width(label), maxWidth);
		Draw.text(graphics, this.font, Draw.ellipsize(this.font, label, maxWidth), x + (this.width - textWidth) / 2, y + (this.height - 8) / 2, this.active ? Theme.TEXT : Theme.TEXT_DISABLED);
	}

	/** Long lists (like the enchantments) also scroll with the mouse wheel, so you don't have to click through them. */
	@Override
	public boolean mouseScrolled(final double x, final double y, final double scrollX, final double scrollY) {
		if (!this.active || this.values.size() <= 8 || scrollY == 0.0) {
			return false;
		}

		this.select(this.index() + (scrollY > 0.0 ? -1 : 1));
		return true;
	}

	@Override
	protected boolean isValidClickButton(final MouseButtonInfo buttonInfo) {
		return buttonInfo.isLeftMouse() || buttonInfo.isRightMouse();
	}

	@Override
	public void onClick(final MouseButtonEvent event, final boolean doubleClick) {
		if (this.values.isEmpty()) {
			return;
		}
		if (this.segmented) {
			int segment = this.width / this.values.size();
			this.select(Math.min(this.values.size() - 1, (int) ((event.x() - this.getX()) / segment)));
		} else {
			boolean previous = event.isRightMouse() || event.x() < this.getX() + this.width / 3.0;
			this.select(this.index() + (previous ? -1 : 1));
		}
	}

	@Override
	protected void onPress() {
		this.select(this.index() + 1);
	}

	@Override
	public boolean keyPressed(final KeyEvent event) {
		if (this.active && this.isFocused() && (event.isLeft() || event.isRight())) {
			this.select(this.index() + (event.isLeft() ? -1 : 1));
			return true;
		}

		return super.keyPressed(event);
	}

	@Override
	protected void updateWidgetNarration(final NarrationElementOutput output) {
		output.add(NarratedElementType.TITLE, CommonComponents.optionNameValue(this.getMessage(), this.names.apply(this.getter.get())));
	}
}
