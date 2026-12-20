package dev.yotgun.imtweakin.client.feature.inventory.recipes;

import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.feature.inventory.InventoryScreens;
import dev.yotgun.imtweakin.client.gui.RecipeViewScreen;
import dev.yotgun.imtweakin.client.gui.ui.Draw;
import dev.yotgun.imtweakin.client.gui.ui.Glyph;
import dev.yotgun.imtweakin.client.gui.ui.TextField;
import dev.yotgun.imtweakin.client.gui.ui.Theme;
import dev.yotgun.imtweakin.client.mixin.AbstractContainerScreenAccessor;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import dev.yotgun.imtweakin.client.platform.ClientPlatform;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * Recipe Lookup: a search bar centred in the space to the right of container screens. Nothing else shows until you type; then the
 * matching items appear in a list under it. Clicking one opens {@link RecipeViewScreen} with every way to get it;
 * right-clicking shows what it is used in.
 */
public final class RecipeLookup {
	/** Room taken by the sort buttons beside the container (2 px gap, 20 px buttons), when they are shown. */
	private static final int SORT_OFFSET = 2 + 20;
	/** With effects showing, vanilla's compact effect column (2 px gap, 32 px icons) goes first. */
	private static final int EFFECTS_OFFSET = 2 + 32;
	/** The space kept on each side of the panel inside the gap, when there is room for it. */
	private static final int MARGIN = 6;
	private static final int MIN_WIDTH = 80;
	private static final int MAX_WIDTH = 150;
	private static final int ROW = 18;
	private static final int MAX_RESULTS = 250;

	private static String query = "";
	private static @Nullable TextField field;
	private static @Nullable Results results;
	private static @Nullable AbstractContainerScreen<?> owner;
	private static boolean compactEffects;
	private static Button compact;
	private static Object language;
	private static boolean capped;
	private static List<Item> matches = List.of();
	private static @Nullable ClientLevel itemsLevel;
	private static List<Item> items = List.of();
	private static List<String> names = List.of();

	private RecipeLookup() {
	}

	public static void add(final AbstractContainerScreen<?> screen, final Minecraft minecraft) {
		field = null;
		results = null;
		owner = null;
		compactEffects = false;
		if (!Modules.RECIPE_LOOKUP.enabled() || minecraft.level == null) {
			return;
		}

		// Start indexing now so the first click is instant.
		RecipeIndex.start();
		TextField search = new TextField(Component.translatable("imtweakin.recipes.search"), 50)
			.glyph(Glyph.SEARCH)
			.hint(Component.translatable("imtweakin.recipes.search.hint"));
		search.setValue(query);
		Results list = new Results(screen);
		search.setResponder(value -> {
			query = value;
			list.scroll = 0;
			refresh(minecraft.level);
		});
		field = search;
		results = list;
		owner = screen;
		refresh(minecraft.level);
		compact = Button.builder(Component.translatable("imtweakin.recipes.open"), button -> open(screen))
			.bounds(0, 0, 54, 16).build();
		ClientPlatform.INSTANCE.widgets(screen).add(compact);
		ClientPlatform.INSTANCE.widgets(screen).add(list);
		ClientPlatform.INSTANCE.widgets(screen).add(search);
		position(screen);
	}

	/** Follows the container (the recipe book moves the inventory sideways), every frame. */
	public static void position(final AbstractContainerScreen<?> screen) {
		TextField search = field;
		Results list = results;
		if (screen != owner || search == null || list == null) {
			return;
		}

		AbstractContainerScreenAccessor access = (AbstractContainerScreenAccessor) screen;
		Minecraft minecraft = Minecraft.getInstance();
		boolean effects = screen.showsActiveEffects() && minecraft.player != null && !minecraft.player.getActiveEffects().isEmpty();
		// Centred in the gap between the container (and whatever sits beside it) and the right edge of the screen.
		// Screen sizes are in GUI pixels, so the gap, and with it the panel, follows the GUI scale.
		// Only what is really there counts, so the panel stays centred with the recipe book open (which moves the
		// inventory right and narrows the gap) and without sort buttons.
		int beside = Math.max(effects ? EFFECTS_OFFSET : 0, InventoryScreens.sortButtonsShown() ? SORT_OFFSET : 0);
		int gapLeft = access.imtweakin$leftPos() + access.imtweakin$imageWidth() + beside;
		int gap = screen.width - gapLeft;
		// In a tight gap the margins shrink before the panel gives up.
		int width = Math.min(MAX_WIDTH, Math.max(gap - 2 * MARGIN, Math.min(MIN_WIDTH, gap - 4)));
		int left = gapLeft + (gap - width) / 2;
		boolean fits = width >= MIN_WIDTH;
		compactEffects = effects && fits;
		if (compact != null) {
			compact.setVisible(!fits);
			int available = screen.width - access.imtweakin$leftPos() - access.imtweakin$imageWidth() - 4;
			compact.setWidth(Math.clamp(available, 20, 54));
			compact.setPosition(screen.width - compact.getWidth() - 2, screen.height - 19);
		}
		if (!fits && screen.getFocused() == search) {
			screen.setFocused(null);
			minecraft.execute(() -> {
				if (minecraft.gui.screen() == screen) {
					open(screen);
				}
			});
		}
		search.setVisible(fits);
		int top = Math.max(6, access.imtweakin$topPos());
		search.place(left, top, Math.max(width, 1), TextField.HEIGHT);
		int listTop = top + TextField.HEIGHT + 4;
		int rows = Math.max(1, (screen.height - 6 - listTop - 6) / ROW);
		int shown = Math.min(rows, Math.max(1, matches.size()));
		list.setRectangle(Math.max(width, 1), shown * ROW + 6, left, listTop);
		list.setVisible(fits && !query.isBlank());
	}

	public static void clear() {
		closed();
		itemsLevel = null;
		items = matches = List.of();
		names = List.of();
		query = "";
	}

	public static void closed() {
		compact = null;
		field = null;
		results = null;
		owner = null;
		compactEffects = false;
	}

	/** Whether vanilla's effect list beside {@code screen} should use its narrow icon-only layout to make room. */
	public static boolean compactEffects(final AbstractContainerScreen<?> screen) {
		return compactEffects && screen == owner;
	}

	private static void refresh(final @Nullable ClientLevel level) {
		if (level == null) {
			return;
		}

		if (level != itemsLevel || language != net.minecraft.locale.Language.getInstance()) {
			language = net.minecraft.locale.Language.getInstance();
			itemsLevel = level;
			items = RecipeIndex.searchable(level);
			List<String> lower = new ArrayList<>(items.size());
			for (Item item : items) {
				lower.add(new ItemStack(item).getHoverName().getString().toLowerCase(Locale.ROOT));
			}

			names = lower;
		}

		capped = false;
		String text = query.trim().toLowerCase(Locale.ROOT);
		if (text.isEmpty()) {
			matches = List.of();
			return;
		}

		// Names that start with the text first, then names that contain it.
		List<Item> starts = new ArrayList<>();
		List<Item> contains = new ArrayList<>();
		for (int i = 0; i < items.size(); i++) {
			String name = names.get(i);
			if (name.startsWith(text)) {
				starts.add(items.get(i));
			} else if (name.contains(text)) {
				contains.add(items.get(i));
			}
		}

		starts.addAll(contains);
		capped = starts.size() > MAX_RESULTS;
		matches = capped ? List.copyOf(starts.subList(0, MAX_RESULTS)) : starts;
	}

	/** The result list under the search bar. */
	public static void open(AbstractContainerScreen<?> parent) {
		Minecraft client = Minecraft.getInstance();
		if (client.player != null && client.player.containerMenu == parent.getMenu() && parent.getMenu().getCarried().isEmpty()) {
			client.gui.setScreen(new Browser(parent));
		}
	}

	public static boolean validParent(Screen screen, Minecraft client) {
		Screen source = screen instanceof Browser browser ? browser.parent : screen;
		return client.player != null && source instanceof AbstractContainerScreen<?> container && client.player.containerMenu == container.getMenu();
	}

	private static final class Browser extends Screen {
		private final AbstractContainerScreen<?> parent;
		private Results list;
		private TextField search;

		Browser(AbstractContainerScreen<?> parent) {
			super(Component.translatable("imtweakin.recipes.search"));
			this.parent = parent;
		}

		@Override
		protected void init() {
			int width = Math.min(this.width - 16, 260);
			int x = (this.width - width) / 2;
			int caret = search == null ? query.length() : search.getCursorPosition();
			search = new TextField(this.title, 50).glyph(Glyph.SEARCH).hint(this.title);
			search.place(x, 8, width - 56, 16);
			search.setValue(query);
			search.moveCursorTo(caret, false);
			addRenderableWidget(search);
			addRenderableWidget(Button.builder(Component.translatable("gui.back"), b -> onClose()).bounds(x + width - 52, 8, 52, 16).build());
			Results previous = list;
			list = addRenderableWidget(new Results(this));
			list.setRectangle(width, Math.max(1, (height - 56) / ROW) * ROW + 6, x, 28);
			list.selected = previous == null ? 0 : previous.selected;
			list.scroll = previous == null ? 0 : previous.scroll;
			search.setResponder(value -> {
				query = value;
				list.scroll = list.selected = 0;
				refresh(minecraft.level);
			});
			refresh(minecraft.level);
			setInitialFocus(search);
		}

		@Override
		public boolean isPauseScreen() {
			return false;
		}

		@Override
		public void extractRenderState(GuiGraphicsExtractor graphics) {
			super.extractRenderState(graphics);
			Component hint = Component.translatable("imtweakin.recipes.keys", matches.size() + (capped ? "+" : ""));
			Draw.clipped(graphics, font, hint, list.getX(), list.getBottom() + 4, list.getWidth(), Theme.TEXT);
		}

		@Override
		public boolean keyPressed(KeyEvent event) {
			if (!matches.isEmpty() && (event.isUp() || event.isDown())) {
				list.selected = Math.clamp(list.selected + (event.isDown() ? 1 : -1), 0, matches.size() - 1);
				list.scroll = Math.clamp(list.scroll, Math.max(0, list.selected - list.rows() + 1), list.selected);
				return true;
			}
			if (event.isConfirmation() && getFocused() == search && list.selected >= 0 && list.selected < matches.size()) {
				minecraft.gui.setScreen(new RecipeViewScreen(this, matches.get(list.selected), event.hasShiftDown()));
				return true;
			}
			return super.keyPressed(event);
		}

		@Override
		public void onClose() {
			minecraft.gui.setScreen(validParent(parent, minecraft) ? parent : null);
		}
	}

	private static final class Results extends AbstractWidget {
		private final Screen screen;
		private int selected = -1;
		private int scroll;

		Results(final Screen screen) {
			super(0, 0, 0, 0, Component.translatable("imtweakin.recipes.results"));
			this.screen = screen;
		}

		private int rows() {
			return Math.max(1, (this.height - 6) / ROW);
		}

		@Override
		protected void extractWidgetRenderState(final GuiGraphicsExtractor graphics) {
			Minecraft minecraft = Minecraft.getInstance();
			Draw.round(graphics, this.getX(), this.getY(), this.width, this.height, Theme.PANEL, 3);
			Draw.outline(graphics, this.getX(), this.getY(), this.width, this.height, Theme.HAIRLINE, 3);
			if (matches.isEmpty()) {
				Draw.text(graphics, minecraft.font, Component.translatable("imtweakin.recipes.no_matches"), this.getX() + 6, this.getY() + 8, Theme.TEXT_MUTED);
				return;
			}

			this.scroll = Math.clamp(this.scroll, 0, Math.max(0, matches.size() - this.rows()));
			int mouseX = graphics.mouseX();
			int mouseY = graphics.mouseY();
			for (int i = 0; i < this.rows() && this.scroll + i < matches.size(); i++) {
				Item item = matches.get(this.scroll + i);
				int rowY = this.getY() + 3 + i * ROW;
				boolean hovered = this.isHovered() && mouseY >= rowY && mouseY < rowY + ROW && mouseX >= this.getX() && mouseX < this.getX() + this.width;
				if (hovered || this.scroll + i == this.selected) {
					Draw.round(graphics, this.getX() + 2, rowY, this.width - 4, ROW, Theme.SURFACE_HOVER, 2);
				}

				ItemStack stack = new ItemStack(item);
				graphics.item(stack, this.getX() + 4, rowY + 1);
				Draw.clipped(graphics, minecraft.font, stack.getHoverName(), this.getX() + 24, rowY + 5, this.width - 30, hovered ? Theme.TEXT : Theme.TEXT_MUTED);
			}

			if (matches.size() > this.rows()) {
				int track = this.height - 6;
				int thumb = Math.max(8, track * this.rows() / matches.size());
				int thumbY = this.getY() + 3 + (track - thumb) * this.scroll / Math.max(1, matches.size() - this.rows());
				graphics.fill(this.getX() + this.width - 3, thumbY, this.getX() + this.width - 2, thumbY + thumb, Theme.TEXT_DISABLED);
			}
		}

		private @Nullable Item itemAt(final double mouseY) {
			int index = (int) Math.floor((mouseY - this.getY() - 3) / ROW);
			if (index < 0 || index >= this.rows() || this.scroll + index >= matches.size()) {
				return null;
			}

			return matches.get(this.scroll + index);
		}

		@Override
		public boolean mouseClicked(final MouseButtonEvent event, final boolean doubleClick) {
			if (!this.visible || !this.isMouseOver(event.x(), event.y())) {
				return false;
			}

			Item item = this.itemAt(event.y());
			if (item != null && (event.isLeftMouse() || event.isRightMouse())) {
				Minecraft minecraft = Minecraft.getInstance();
				if (this.screen instanceof AbstractContainerScreen<?> container
					&& (minecraft.player == null || minecraft.player.containerMenu != container.getMenu() || !container.getMenu().getCarried().isEmpty())) {
					return true;
				}
				this.playDownSound(minecraft.getSoundManager());
				minecraft.gui.setScreen(new RecipeViewScreen(this.screen, item, event.isRightMouse()));
			}

			return true;
		}

		@Override
		public boolean mouseScrolled(final double x, final double y, final double scrollX, final double scrollY) {
			if (!this.visible || !this.isMouseOver(x, y)) {
				return false;
			}

			this.scroll = Math.clamp(this.scroll - (int) Math.signum(scrollY), 0, Math.max(0, matches.size() - this.rows()));
			return true;
		}

		@Override
		protected void updateWidgetNarration(final NarrationElementOutput output) {
			this.defaultButtonNarrationText(output);
		}
	}
}
