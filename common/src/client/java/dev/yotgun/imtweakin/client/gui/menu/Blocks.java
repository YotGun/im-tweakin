package dev.yotgun.imtweakin.client.gui.menu;

import dev.yotgun.imtweakin.client.config.Module;
import dev.yotgun.imtweakin.client.feature.render.Crosshair;
import dev.yotgun.imtweakin.client.feature.survival.Waypoints;
import dev.yotgun.imtweakin.client.feature.survival.Waypoints.Waypoint;
import dev.yotgun.imtweakin.client.gui.ui.Anim;
import dev.yotgun.imtweakin.client.gui.ui.ButtonWidget;
import dev.yotgun.imtweakin.client.gui.ui.Draw;
import dev.yotgun.imtweakin.client.gui.ui.Glyph;
import dev.yotgun.imtweakin.client.gui.ui.IconButton;
import dev.yotgun.imtweakin.client.gui.ui.Icons;
import dev.yotgun.imtweakin.client.gui.ui.SliderWidget;
import dev.yotgun.imtweakin.client.gui.ui.SwitchWidget;
import dev.yotgun.imtweakin.client.gui.ui.TextField;
import dev.yotgun.imtweakin.client.gui.ui.Theme;
import dev.yotgun.imtweakin.client.gui.ui.Tooltips;
import dev.yotgun.imtweakin.client.gui.ui.UiWidget;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;

/** The kinds of blocks menu pages are made of. */
final class Blocks {
	private Blocks() {
	}

	/** A small muted heading above a group. */
	static final class Title extends Block {
		private final Component text;

		Title(final Component text) {
			this.text = text;
		}

		@Override
		protected int layout() {
			return 10;
		}

		@Override
		void draw(final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY) {
			Draw.clipped(graphics, this.font, this.text, this.x + 2, this.y + 1, this.width - 4, Theme.TEXT_MUTED);
		}

		@Override
		int gapAfter() {
			return 5;
		}
	}

	/** Features as a grid of tiles: two columns when there's room, one otherwise. */
	static final class Tiles extends Block {
		private static final int GAP = 4;
		private final List<ModuleTile> tiles;

		Tiles(final List<ModuleTile> tiles) {
			this.tiles = tiles;
			tiles.forEach(this::add);
		}

		@Override
		protected int layout() {
			int columns = this.width >= 270 ? 2 : 1;
			int tileWidth = (this.width - GAP * (columns - 1)) / columns;
			for (int i = 0; i < this.tiles.size(); i++) {
				ModuleTile tile = this.tiles.get(i);
				int column = i % columns;
				int row = i / columns;
				tile.setWidth(column == columns - 1 ? this.width - column * (tileWidth + GAP) : tileWidth);
				tile.setPosition(this.x + column * (tileWidth + GAP), this.y + row * (ModuleTile.HEIGHT + GAP));
			}

			int rows = (this.tiles.size() + columns - 1) / columns;
			return Math.max(0, rows * (ModuleTile.HEIGHT + GAP) - GAP);
		}

		@Override
		int gapAfter() {
			return 12;
		}
	}

	/** A rounded surface holding rows. Rows are separated by space, not lines. */
	static final class Card extends Block {
		private static final int PAD_X = 8;
		private static final int PAD_Y = 3;
		private final List<? extends Block> rows;
		private final List<SliderWidget> sliders = new ArrayList<>();

		Card(final List<? extends Block> rows) {
			this.rows = rows;
			for (Block row : rows) {
				this.widgets.addAll(row.widgets);
				for (AbstractWidget widget : row.widgets) {
					if (widget instanceof SliderWidget slider) {
						this.sliders.add(slider);
					}
				}
			}
		}

		List<? extends Block> rows() {
			return this.rows;
		}

		@Override
		protected int layout() {
			int cursor = this.y + PAD_Y;
			for (Block row : this.rows) {
				cursor += row.place(this.x + PAD_X, cursor, this.width - PAD_X * 2);
			}

			SliderWidget.alignValues(this.sliders);
			return cursor - this.y + PAD_Y;
		}

		@Override
		void draw(final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY) {
			Draw.round(graphics, this.x, this.y, this.width, this.height, Theme.SURFACE, 3);
			for (Block row : this.rows) {
				row.draw(graphics, mouseX, mouseY);
			}
		}

		@Override
		int gapAfter() {
			return 12;
		}
	}

	/**
	 * One setting: its name on the left, its control on the right, and a small reset arrow that only appears when
	 * the value differs from the default. Hovering the name shows what the setting does.
	 */
	static final class SettingRow extends Block {
		static final int HEIGHT = 22;
		private final Component label;
		private final Supplier<@Nullable Component> description;
		private final AbstractWidget control;
		private final BooleanSupplier active;
		private final BooleanSupplier isDefault;
		private final @Nullable IconButton reset;
		private final @Nullable Object key;
		private long flashUntil;

		SettingRow(final Component label, final Supplier<@Nullable Component> description, final AbstractWidget control,
			final BooleanSupplier active, final BooleanSupplier isDefault, final @Nullable Runnable reset, final @Nullable Object key) {
			this.label = label;
			this.description = description;
			this.control = control;
			this.active = active;
			this.isDefault = isDefault;
			this.key = key;
			this.reset = reset == null ? null : this.add(new IconButton(Glyph.RESET, Component.translatable("imtweakin.gui.reset_one"), 14, reset));
			this.add(control);
			this.syncState();
		}

		AbstractWidget control() {
			return this.control;
		}

		boolean isReset(final Object widget) {
			return this.reset != null && this.reset == widget;
		}

		private boolean syncState() {
			boolean active = this.active.getAsBoolean();
			this.control.active = active;
			if (this.reset != null) {
				this.reset.setVisible(active && !this.isDefault.getAsBoolean());
			}
			return active;
		}

		/** What this row edits (a setting or key bind), to find it again, e.g. after a search. */
		@Nullable Object key() {
			return this.key;
		}

		/** Briefly highlights the row, to point at it after jumping here from a search. */
		void flash() {
			this.flashUntil = Util.getMillis() + 1400L;
		}

		private int controlWidth() {
			if (this.control instanceof SwitchWidget) {
				return SwitchWidget.WIDTH;
			}

			return Math.clamp(Math.round(this.width * 0.46F), 80, 150);
		}

		@Override
		protected int layout() {
			int controlWidth = this.controlWidth();
			int controlX = this.x + this.width - controlWidth;
			if (this.control instanceof TextField field) {
				field.place(controlX, this.y + (HEIGHT - TextField.HEIGHT) / 2, controlWidth, TextField.HEIGHT);
			} else {
				if (this.control.getWidth() != controlWidth) {
					this.control.setWidth(controlWidth);
				}

				this.control.setPosition(controlX, this.y + (HEIGHT - this.control.getHeight()) / 2);
			}

			if (this.reset != null) {
				this.reset.setPosition(controlX - 18, this.y + (HEIGHT - 14) / 2);
			}

			this.syncState();
			return HEIGHT;
		}

		@Override
		void draw(final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY) {
			long flashLeft = this.flashUntil - Util.getMillis();
			if (flashLeft > 0L) {
				float strength = Math.min(1.0F, flashLeft / 500.0F);
				Draw.round(graphics, this.x - 4, this.y + 1, this.width + 8, HEIGHT - 2, Theme.fade(Theme.accent(), 0.18F * strength), 2);
			}

			boolean active = this.syncState();

			int labelRight = (this.reset != null && this.reset.isVisible() ? this.reset.getX() : this.control.getX()) - 4;
			int labelWidth = labelRight - this.x;
			Draw.clipped(graphics, this.font, this.label, this.x, this.y + (HEIGHT - 8) / 2, labelWidth, active ? Theme.TEXT : Theme.TEXT_DISABLED);
			int textWidth = Math.min(this.font.width(this.label), labelWidth);
			boolean hovered = Draw.inside(mouseX, mouseY, this.x, this.y, textWidth, HEIGHT) && graphics.containsPointInScissor(mouseX, mouseY);
			boolean show = hovered || this.control.isFocused() && Minecraft.getInstance().getLastInputType().isKeyboard();
			Component description = show ? this.description.get() : null;
			Tooltips.offer(graphics, this, show, !show ? null : description == null ? this.label : this.label.copy().append("\n").append(description));
		}

		@Override
		int gapAfter() {
			return 0;
		}
	}

	/** A preset or similar one-click action: a name, one short line about it, and a button. */
	static final class ActionRow extends Block {
		private final Component label;
		private final Component detail;
		private final ButtonWidget button;

		ActionRow(final Component label, final Component detail, final ButtonWidget button) {
			this.label = label;
			this.detail = detail;
			this.button = this.add(button);
		}

		@Override
		protected int layout() {
			this.button.setPosition(this.x + this.width - this.button.getWidth(), this.y + 6);
			return 30;
		}

		@Override
		void draw(final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY) {
			int textWidth = this.button.getX() - 8 - this.x;
			Draw.clipped(graphics, this.font, this.label, this.x, this.y + 5, textWidth, Theme.TEXT);
			Draw.clipped(graphics, this.font, this.detail, this.x, this.y + 16, textWidth, Theme.TEXT_MUTED);
		}

		@Override
		int gapAfter() {
			return 0;
		}
	}

	/** The top of a feature's page: big icon, name, what it does, and the main switch. */
	static final class Header extends Block {
		private final Module module;
		private final @Nullable SwitchWidget toggle;
		private List<FormattedCharSequence> lines = List.of();

		Header(final Module module, final @Nullable SwitchWidget toggle) {
			this.module = module;
			this.toggle = toggle == null ? null : this.add(toggle);
		}

		@Override
		protected int layout() {
			int textX = this.x + 50;
			int textWidth = this.width - 50 - (this.toggle != null ? SwitchWidget.WIDTH + 14 : 10);
			Component description = this.module.description();
			// Every line is kept: at big GUI scales the page is narrow and descriptions wrap onto many lines.
			this.lines = description == null ? List.of() : this.font.split(description, Math.max(40, textWidth));

			int height = Math.max(48, 14 + 10 + this.lines.size() * 10 + 12);
			if (this.toggle != null) {
				this.toggle.setPosition(this.x + this.width - SwitchWidget.WIDTH - 8, this.y + (height - SwitchWidget.HEIGHT) / 2);
			}

			return height;
		}

		@Override
		void draw(final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY) {
			Draw.round(graphics, this.x, this.y, this.width, this.height, Theme.SURFACE, 3);
			Icons.of(this.module).draw(graphics, this.x + 10, this.y + (this.height - 32) / 2, 2);
			int textBlock = 10 + this.lines.size() * 10;
			int textY = this.y + (this.height - textBlock) / 2;
			int textWidth = this.width - 50 - (this.toggle != null ? SwitchWidget.WIDTH + 14 : 10);
			Draw.clipped(graphics, this.font, this.module.displayName(), this.x + 50, textY, textWidth, Theme.TEXT);
			for (int i = 0; i < this.lines.size(); i++) {
				Draw.text(graphics, this.font, this.lines.get(i), this.x + 50, textY + 12 + i * 10, Theme.TEXT_MUTED);
			}
		}

		@Override
		int gapAfter() {
			return 8;
		}
	}

	/** A row of buttons, wrapping onto more lines if needed. */
	static final class Buttons extends Block {
		private final List<ButtonWidget> buttons;
		private final boolean alignRight;

		Buttons(final List<ButtonWidget> buttons, final boolean alignRight) {
			this.buttons = buttons;
			this.alignRight = alignRight;
			buttons.forEach(this::add);
		}

		@Override
		protected int layout() {
			int cursorX = 0;
			int cursorY = 0;
			for (ButtonWidget button : this.buttons) {
				if (cursorX > 0 && cursorX + button.getWidth() > this.width) {
					cursorX = 0;
					cursorY += ButtonWidget.HEIGHT + 4;
				}

				int bx = this.alignRight ? this.x + this.width - cursorX - button.getWidth() : this.x + cursorX;
				button.setPosition(bx, this.y + cursorY);
				cursorX += button.getWidth() + 6;
			}

			return this.buttons.isEmpty() ? 0 : cursorY + ButtonWidget.HEIGHT;
		}

		@Override
		int gapAfter() {
			return 12;
		}
	}

	/** Plain wrapped text, e.g. an empty state. */
	static final class Text extends Block {
		private final Component text;
		private final int color;
		private final boolean centered;
		private List<FormattedCharSequence> lines = List.of();

		Text(final Component text, final int color, final boolean centered) {
			this.text = text;
			this.color = color;
			this.centered = centered;
		}

		@Override
		protected int layout() {
			this.lines = this.font.split(this.text, Math.max(20, this.width - 8));
			return this.lines.size() * 10 + (this.centered ? 24 : 0);
		}

		@Override
		void draw(final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY) {
			int top = this.y + (this.centered ? 12 : 0);
			for (int i = 0; i < this.lines.size(); i++) {
				FormattedCharSequence line = this.lines.get(i);
				int lineX = this.centered ? this.x + (this.width - this.font.width(line)) / 2 : this.x + 2;
				Draw.text(graphics, this.font, line, lineX, top + i * 10, this.color);
			}
		}
	}

	/** A highlighted note, e.g. a warning about resource packs. A coloured bar on the left marks how serious it is. */
	static final class Notice extends Block {
		private final Component text;
		private final int color;
		private final int textColor;
		private List<FormattedCharSequence> lines = List.of();

		Notice(final Component text, final int color) {
			this(text, color, Theme.TEXT);
		}

		Notice(final Component text, final int color, final int textColor) {
			this.text = text;
			this.color = color;
			this.textColor = textColor;
		}

		@Override
		protected int layout() {
			this.lines = this.font.split(this.text, Math.max(20, this.width - 22));
			return this.lines.size() * 10 + 12;
		}

		@Override
		void draw(final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY) {
			Draw.round(graphics, this.x, this.y, this.width, this.height, Theme.mix(Theme.SURFACE, this.color, 0.10F), 3);
			graphics.fill(this.x + 5, this.y + 5, this.x + 7, this.y + this.height - 5, this.color);
			for (int i = 0; i < this.lines.size(); i++) {
				Draw.text(graphics, this.font, this.lines.get(i), this.x + 14, this.y + 7 + i * 10, this.textColor);
			}
		}

		@Override
		int gapAfter() {
			return 10;
		}
	}

	/** Better Crosshair: the crosshair as it looks right now, over a dark, a sky and a bright background. */
	static final class CrosshairPreview extends Block {
		private static final int HEIGHT = 60;
		private static final int[] BACKGROUNDS = {0xFF2A2C31, 0xFF7FA9E8, 0xFFE4DCB4};

		@Override
		protected int layout() {
			return HEIGHT;
		}

		@Override
		void draw(final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY) {
			Draw.round(graphics, this.x, this.y, this.width, this.height, Theme.SURFACE, 3);
			int gap = 4;
			int panelW = (this.width - 8 - gap * (BACKGROUNDS.length - 1)) / BACKGROUNDS.length;
			int scale = Math.max(1, Minecraft.getInstance().getWindow().getGuiScale());
			for (int i = 0; i < BACKGROUNDS.length; i++) {
				int panelX = this.x + 4 + i * (panelW + gap);
				Draw.round(graphics, panelX, this.y + 4, panelW, this.height - 8, BACKGROUNDS[i], 2);
				graphics.enableScissor(panelX, this.y + 4, panelX + panelW, this.y + this.height - 4);
				Crosshair.draw(graphics, panelX + panelW / 2.0F, this.y + this.height / 2.0F, scale);
				graphics.disableScissor();
			}
		}

		@Override
		int gapAfter() {
			return 12;
		}
	}

	/**
	 * A waypoint, edited in place: colour dot (click for the next colour), name, where it is, show/hide and
	 * delete.
	 */
	static final class WaypointRow extends Block {
		private static final int HEIGHT = 22;
		private final Waypoint waypoint;
		private final ColorDot color;
		private final TextField name;
		private final IconButton visibility;
		private final IconButton delete;

		WaypointRow(final Waypoint waypoint, final Runnable onDelete) {
			this.waypoint = waypoint;
			this.color = this.add(new ColorDot(waypoint));
			this.name = this.add(new TextField(Component.translatable("imtweakin.waypoints.name"), 32));
			this.name.setValue(waypoint.name);
			this.name.setResponder(value -> {
				waypoint.name = value;
				Waypoints.save(Minecraft.getInstance());
			});
			this.visibility = this.add(new IconButton(waypoint.visible ? Glyph.EYE : Glyph.EYE_OFF, visibilityName(waypoint.visible), 14, () -> {
				waypoint.visible = !waypoint.visible;
				this.refreshVisibility();
				Waypoints.save(Minecraft.getInstance());
			}));
			this.delete = this.add(new IconButton(Glyph.TRASH, Component.translatable("imtweakin.waypoints.delete"), 14, onDelete));
		}

		Waypoint waypoint() {
			return this.waypoint;
		}

		TextField nameField() {
			return this.name;
		}

		private static Component visibilityName(final boolean visible) {
			return Component.translatable(visible ? "imtweakin.waypoints.hide" : "imtweakin.waypoints.show");
		}

		private void refreshVisibility() {
			this.visibility.setGlyph(this.waypoint.visible ? Glyph.EYE : Glyph.EYE_OFF);
			this.visibility.setMessage(visibilityName(this.waypoint.visible));
		}

		@Override
		protected int layout() {
			this.color.setPosition(this.x, this.y + (HEIGHT - 14) / 2);
			int nameWidth = Math.clamp(Math.round(this.width * 0.42F), 70, 150);
			this.name.place(this.x + 18, this.y + (HEIGHT - TextField.HEIGHT) / 2, nameWidth, TextField.HEIGHT);
			this.delete.setPosition(this.x + this.width - 14, this.y + (HEIGHT - 14) / 2);
			this.visibility.setPosition(this.x + this.width - 32, this.y + (HEIGHT - 14) / 2);
			return HEIGHT;
		}

		@Override
		void draw(final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY) {
			int textX = this.name.fieldX() + this.name.fieldWidth() + 8;
			int textWidth = this.visibility.getX() - 6 - textX;
			Component where = this.describe();
			Draw.clipped(graphics, this.font, where, textX, this.y + (HEIGHT - 8) / 2, textWidth, this.waypoint.visible ? Theme.TEXT_MUTED : Theme.TEXT_DISABLED);
			boolean show = this.font.width(where) > textWidth && mouseX >= textX && mouseX < textX + textWidth && mouseY >= this.y && mouseY < this.y + HEIGHT;
			Tooltips.offer(graphics, this, show, show ? where : null);
		}

		/** "120, 64, -30 | 42 m" here, or "120, 64, -30 | The Nether" for another dimension. */
		private Component describe() {
			MutableComponent line = Waypoints.coordinates(this.waypoint.pos()).copy().append(" | ");
			LocalPlayer player = Minecraft.getInstance().player;
			if (player != null && player.level().dimension().identifier().toString().equals(this.waypoint.dimension)) {
				int distance = (int) Math.round(Math.sqrt(player.blockPosition().distSqr(this.waypoint.pos())));
				return line.append(Component.translatable("imtweakin.waypoints.meters", distance));
			}

			return line.append(Waypoints.dimensionName(this.waypoint.dimension));
		}

		@Override
		int gapAfter() {
			return 0;
		}
	}

	/** The waypoint's colour; click for the next dye colour, right-click for the previous one. */
	private static final class ColorDot extends UiWidget {
		private final Waypoint waypoint;
		private final Anim pulse = new Anim(14.0F);

		ColorDot(final Waypoint waypoint) {
			super(14, 14, Component.translatable("imtweakin.waypoints.color"));
			this.waypoint = waypoint;
			this.setDescription(this::getMessage);
		}

		@Override
		protected boolean isValidClickButton(final MouseButtonInfo buttonInfo) {
			return buttonInfo.isLeftMouse() || buttonInfo.isRightMouse();
		}

		@Override
		public void onClick(final MouseButtonEvent event, final boolean doubleClick) {
			this.cycle(event.isRightMouse() ? -1 : 1);
		}

		@Override
		protected void onPress() {
			this.cycle(1);
		}

		private void cycle(final int direction) {
			int index = 0;
			for (int i = 0; i < Waypoints.COLORS.length; i++) {
				if (Waypoints.COLORS[i] == this.waypoint.color) {
					index = i;
				}
			}

			this.waypoint.color = Waypoints.COLORS[Math.floorMod(index + direction, Waypoints.COLORS.length)];
			Waypoints.save(Minecraft.getInstance());
		}

		@Override
		protected void draw(final GuiGraphicsExtractor graphics, final float hover) {
			this.pulse.target(hover);
			Draw.round(graphics, this.getX(), this.getY(), this.width, this.height, Theme.fade(Theme.SURFACE_HOVER, hover), 2);
			int size = 8 + Math.round(this.pulse.get() * 2.0F);
			int offset = (this.width - size) / 2;
			Draw.round(graphics, this.getX() + offset, this.getY() + offset, size, size, 0xFF000000 | this.waypoint.color, 2);
		}
	}
}
