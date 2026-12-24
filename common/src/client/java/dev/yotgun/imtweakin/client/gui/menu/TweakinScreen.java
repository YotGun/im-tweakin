package dev.yotgun.imtweakin.client.gui.menu;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.cursor.CursorTypes;
import dev.yotgun.imtweakin.ImTweakin;
import dev.yotgun.imtweakin.client.config.Category;
import dev.yotgun.imtweakin.client.config.CheatAccess;
import dev.yotgun.imtweakin.client.config.ConfigManager;
import dev.yotgun.imtweakin.client.config.HudPosition;
import dev.yotgun.imtweakin.client.config.Module;
import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.config.Presets;
import dev.yotgun.imtweakin.client.config.Setting;
import dev.yotgun.imtweakin.client.config.VanillaOptionSetting;
import dev.yotgun.imtweakin.client.config.VanillaToggleSetting;
import dev.yotgun.imtweakin.client.feature.survival.Waypoints;
import dev.yotgun.imtweakin.client.feature.world.Continuity;
import dev.yotgun.imtweakin.client.feature.survival.Waypoints.Waypoint;
import dev.yotgun.imtweakin.client.gui.EntryPoints;
import dev.yotgun.imtweakin.client.gui.ui.MenuFade;
import dev.yotgun.imtweakin.client.gui.HudEditorScreen;
import dev.yotgun.imtweakin.client.gui.SeedMapScreen;
import dev.yotgun.imtweakin.client.gui.ui.Anim;
import dev.yotgun.imtweakin.client.gui.ui.ButtonWidget;
import dev.yotgun.imtweakin.client.gui.ui.ChoiceWidget;
import dev.yotgun.imtweakin.client.gui.ui.ColorPicker;
import dev.yotgun.imtweakin.client.gui.ui.DropdownPicker;
import dev.yotgun.imtweakin.client.gui.ui.DropdownWidget;
import dev.yotgun.imtweakin.client.gui.ui.Popup;
import dev.yotgun.imtweakin.client.gui.ui.ColorSwatch;
import dev.yotgun.imtweakin.client.gui.ui.Draw;
import dev.yotgun.imtweakin.client.gui.ui.Glyph;
import dev.yotgun.imtweakin.client.gui.ui.IconButton;
import dev.yotgun.imtweakin.client.gui.ui.Icons;
import dev.yotgun.imtweakin.client.gui.ui.KeyBindWidget;
import dev.yotgun.imtweakin.client.gui.ui.SliderWidget;
import dev.yotgun.imtweakin.client.gui.ui.SwitchWidget;
import dev.yotgun.imtweakin.client.gui.ui.TextField;
import dev.yotgun.imtweakin.client.gui.ui.Theme;
import dev.yotgun.imtweakin.client.gui.ui.TweakinToast;
import dev.yotgun.imtweakin.client.gui.ui.Tween;
import dev.yotgun.imtweakin.client.gui.ui.UiWidget;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import dev.yotgun.imtweakin.platform.Platform;
import net.minecraft.client.InputType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;

/**
 * The I'm Tweakin menu: one window with a sidebar (search, categories, General and Edit HUD) and a content area.
 *
 * <ul>
 *   <li>Every feature is a tile with its switch right on it, so turning things on and off never needs a page.</li>
 *   <li>Clicking a tile opens the feature's page with its settings, actions and key binds.</li>
 *   <li>Search finds features by name, description or the name of any of their settings, and jumps straight to
 *       the matching setting.</li>
 *   <li>Back (or Esc) goes up one level; changes apply immediately and are saved when the menu closes.</li>
 * </ul>
 */
public final class TweakinScreen extends Screen {
	private static final int MAX_WIDTH = 600;
	private static final int MAX_HEIGHT = 380;
	private static final int HEADER = 30;
	private static final int PAD = 10;
	private static final Object PRESET_TOAST = new Object();

	/** Where the menu is. */
	public sealed interface Page permits AllPage, EnabledPage, CategoryPage, ModulePage, GeneralPage, SearchPage {
	}

	public record AllPage() implements Page {
	}

	/** Every feature that is switched on, to find and change them quickly. */
	public record EnabledPage() implements Page {
	}

	public record CategoryPage(Category category) implements Page {
	}

	/** @param focus a setting or key bind to scroll to and highlight, e.g. after a search */
	public record ModulePage(Module module, @Nullable Object focus) implements Page {
	}

	public record GeneralPage(@Nullable Object focus) implements Page {
	}

	public record SearchPage(String query) implements Page {
	}

	private record Visit(Page page, double scroll) {
	}

	private record Match(Module module, int rank, @Nullable Object focus, @Nullable Component subtitle) {
	}

	/** Reopening the menu returns to where it was left during this session. */
	private static Page rememberedPage = new AllPage();
	private static List<Visit> rememberedHistory = List.of();

	private final @Nullable Screen parent;
	private Page page;
	private final Deque<Visit> history = new ArrayDeque<>();
	private @Nullable Page beforeSearch;
	private List<Visit> beforeSearchHistory = List.of();
	private String query = "";
	private @Nullable FocusSnapshot pendingResizeFocus;

	private record FocusSnapshot(boolean isSearch, @Nullable Object key, @Nullable Waypoint waypoint, int cursor, int highlight, @Nullable String sliderTyped) {
	}

	private int panelX;
	private int panelY;
	private int panelW;
	private int panelH;
	private int sidebarW;
	private ScreenRectangle viewport = ScreenRectangle.empty();

	private @Nullable TextField search;
	/** The letter a key press typed into the search box, and when, so its own text event isn't typed again. */
	private int typedFirst;
	private long typedFirstAt;
	private @Nullable IconButton back;
	private final List<AbstractWidget> chrome = new ArrayList<>();
	private final List<Block> blocks = new ArrayList<>();
	private final List<AbstractWidget> pageWidgets = new ArrayList<>();
	private @Nullable Popup picker;
	private @Nullable KeyBindWidget listening;
	private boolean ignoreSearchChanges;
	/** Last seen {@link Continuity#changes()}, so the Connected Textures page redraws when an install finishes. */
	private int continuityChanges = Continuity.changes();
	/** Which cheat modules were locked (and whether they're hidden) when the page was built; see {@link #tick()}. */
	private long lockState = lockState();
	private boolean waypointsShown;
	private @Nullable ScreenRectangle parentCrumb;

	private double scrollTarget;
	private final Anim scroll = new Anim(18.0F);
	/** The window opening; closing plays the same curve backwards. */
	private final Tween openAnim = new Tween(0.18F);
	private double searchScroll;
	private int enabledCount;
	private boolean iconNav;
	private int navStart;
	/** Set once closing has started: the window shrinks back out before the parent screen is shown. */
	private boolean closing;
	private boolean closeQueued;
	private boolean opened;
	private int contentHeight;
	private boolean draggingScrollbar;
	private double scrollbarGrab;
	private @Nullable Object pendingFocus;

	public TweakinScreen(final @Nullable Screen parent) {
		super(Component.translatable("imtweakin.gui.title"));
		this.parent = parent;
		this.page = rememberedPage;
		rememberedHistory.forEach(this.history::addLast);
	}

	/** Opens the menu straight on a feature's page; Back leads to its category. */
	public static TweakinScreen forModule(final @Nullable Screen parent, final Module module) {
		TweakinScreen screen = new TweakinScreen(parent);
		screen.history.clear();
		if (!module.category().isTool()) {
			screen.history.push(new Visit(new CategoryPage(module.category()), 0.0));
		}
		screen.page = new ModulePage(module, null);
		return screen;
	}

	// ---- Setup ----

	@Override
	protected void init() {
		this.history.removeIf(visit -> unavailable(visit.page()) || visit.page() instanceof SearchPage && this.query.isEmpty());
		if (unavailable(this.page)) {
			this.page = new AllPage();
		}
		if (this.beforeSearch != null && unavailable(this.beforeSearch)) {
			this.beforeSearch = null;
		}
		if (!Modules.INTERFACE_MENU_OPENED.get()) {
			Modules.INTERFACE_MENU_OPENED.set(true);
			ConfigManager.save();
			EntryPoints.dismissHint();
		}

		this.panelW = Math.min(this.width - 12, MAX_WIDTH);
		this.panelH = Math.min(this.height - 12, MAX_HEIGHT);
		this.panelX = (this.width - this.panelW) / 2;
		this.panelY = (this.height - this.panelH) / 2;
		this.sidebarW = this.panelW >= 400 ? 112 : 96;
		int contentX = this.panelX + this.sidebarW;
		this.viewport = new ScreenRectangle(contentX, this.panelY + HEADER, this.panelW - this.sidebarW, this.panelH - HEADER - 4);
		this.chrome.clear();
		if (!this.closing) {
			this.picker = null;
		}
		this.listening = null;

		// Sidebar: search, then the pages.
		TextField searchField = new TextField(Component.translatable("imtweakin.gui.search"), 64)
			.glyph(Glyph.SEARCH)
			.hint(Component.translatable("imtweakin.gui.search"));
		searchField.place(this.panelX + 6, this.panelY + 25, this.sidebarW - 12, TextField.HEIGHT);
		searchField.setValue(this.query);
		searchField.setResponder(this::onSearchChanged);
		this.search = this.addWidget(searchField);

		int navTop = this.panelY + 47;
		List<Category> categories = Category.FEATURES.stream().filter(category -> !this.visible(Modules.in(category)).isEmpty()).toList();
		int count = 2 + categories.size();
		int editHudTop = this.panelY + this.panelH - 6 - ButtonWidget.HEIGHT;
		// Footer: the tools (Waypoints, Screenshots, Seed Map), then Settings, then Edit HUD.
		int footerRows = Category.TOOLS.size() + 1;
		int footerTop = editHudTop - 4 - 18 - 19 * (footerRows - 1);
		// On a short screen the tools and Settings become one row of icons above Edit HUD, so every category still fits.
		boolean compactFooter = (footerTop - 6 - navTop) / count < 16;
		if (compactFooter) {
			footerTop = editHudTop - 2 - 18;
		}

		this.navStart = navTop;
		this.iconNav = (footerTop - 2 - navTop) / count < 16;
		int rowHeight = Math.clamp((footerTop - 2 - navTop) / (this.iconNav ? (count + 1) / 2 : count), 1, 20);
		this.addNav(new NavItem(Component.translatable("imtweakin.gui.all"), Icons.ALL,
			() -> this.page instanceof AllPage, () -> this.navigate(new AllPage())), navTop, rowHeight);
		this.addNav(new NavItem(Component.translatable("imtweakin.gui.enabled"), Icons.ENABLED,
			() -> this.page instanceof EnabledPage, () -> this.navigate(new EnabledPage())), navTop + rowHeight, rowHeight);
		for (int i = 0; i < categories.size(); i++) {
			Category category = categories.get(i);
			this.addNav(new NavItem(category.displayName(), Icons.of(category), () -> this.isInCategory(category),
				() -> this.navigate(new CategoryPage(category))), navTop + (i + 2) * rowHeight, rowHeight);
		}

		List<NavItem> footer = new ArrayList<>();
		for (Category tool : Category.TOOLS) {
			Module toolModule = Modules.in(tool).getFirst();
			footer.add(new NavItem(tool.displayName(), Icons.of(tool),
				() -> this.page instanceof ModulePage(Module module, Object ignored) && module == toolModule,
				() -> this.navigate(new ModulePage(toolModule, null))));
		}
		NavItem general = new NavItem(Component.translatable("imtweakin.gui.general"), Icons.GENERAL,
			() -> this.page instanceof GeneralPage, () -> this.navigate(new GeneralPage(null)));
		footer.add(general);
		int editHudWidth = this.sidebarW - 12;
		if (compactFooter) {
			// Share the sidebar width evenly between the icons, spreading any leftover pixels from the left.
			int gaps = 2 * (footer.size() - 1);
			int base = (editHudWidth - gaps) / footer.size();
			int extra = (editHudWidth - gaps) % footer.size();
			int iconX = this.panelX + 6;
			for (int i = 0; i < footer.size(); i++) {
				NavItem item = footer.get(i);
				int width = base + (i < extra ? 1 : 0);
				item.setWidth(width);
				item.setHeight(18);
				item.setPosition(iconX, footerTop);
				item.setDescription(item::getMessage);
				this.chrome.add(this.addWidget(item));
				iconX += width + 2;
			}
		} else {
			for (int i = 0; i < footer.size(); i++) {
				this.addFooterNav(footer.get(i), footerTop + 19 * i);
			}
		}

		ButtonWidget editHud = new ButtonWidget(Component.translatable("imtweakin.gui.edit_hud"), ButtonWidget.Style.PRIMARY,
			() -> this.minecraft.gui.setScreen(new HudEditorScreen(this, null))).glyph(Glyph.MOVE);
		editHud.setDescription(() -> Component.translatable("imtweakin.gui.edit_hud.desc"));
		editHud.setWidth(editHudWidth);
		editHud.setPosition(this.panelX + 6, editHudTop);
		this.chrome.add(this.addWidget(editHud));

		// Content header.
		IconButton backButton = new IconButton(Glyph.BACK, Component.translatable("imtweakin.gui.back"), 16, this::back);
		backButton.setPosition(contentX + 6, this.panelY + 7);
		this.back = backButton;
		this.chrome.add(this.addWidget(backButton));
		IconButton close = new IconButton(Glyph.CLOSE, Component.translatable("imtweakin.gui.close"), 16, this::onClose);
		close.setPosition(this.panelX + this.panelW - 6 - 16, this.panelY + 7);
		this.chrome.add(this.addWidget(close));

		this.buildPage();
		this.layoutBlocks(this.scroll.peek());
		if (!this.opened) {
			// Start the clock now, not when the screen object was made, so a slow first frame can't skip the animation.
			this.opened = true;
			this.openAnim.restart();
		}
		this.openAnim.play(!this.closing);
	}

	@Override
	protected void repositionElements() {
		this.pendingResizeFocus = this.captureFocus();
		super.repositionElements();
		this.restoreFocus(this.pendingResizeFocus);
		this.pendingResizeFocus = null;
	}

	@Override
	protected void setInitialFocus() {
		if (this.pendingResizeFocus != null) {
			return;
		}
		super.setInitialFocus();
	}

	private @Nullable FocusSnapshot captureFocus() {
		GuiEventListener focused = this.getFocused();
		if (focused == null) {
			return null;
		}
		if (focused == this.search && this.search != null) {
			return new FocusSnapshot(true, null, null, this.search.getCursorPosition(), this.search.highlightPos(), null);
		}
		for (Block block : this.blocks) {
			List<? extends Block> rows = block instanceof Blocks.Card card ? cardRows(card) : List.of(block);
			for (Block row : rows) {
				if (row instanceof Blocks.SettingRow setting && setting.isReset(focused) && this.minecraft.getLastInputType().isKeyboard()) {
					// The reset button hides once pressed; carry on from the control next to it.
					return new FocusSnapshot(false, setting.key(), null, 0, 0, null);
				}
				if (row instanceof Blocks.SettingRow setting && setting.control() == focused) {
					if (focused instanceof TextField field) {
						return new FocusSnapshot(false, setting.key(), null, field.getCursorPosition(), field.highlightPos(), null);
					}
					if (focused instanceof SliderWidget slider && slider.isTypingValue()) {
						return new FocusSnapshot(false, setting.key(), null, 0, 0, slider.typedBuffer());
					}
					return new FocusSnapshot(false, setting.key(), null, 0, 0, null);
				}
				if (row instanceof Blocks.WaypointRow wp && wp.nameField() == focused) {
					return new FocusSnapshot(false, null, wp.waypoint(), wp.nameField().getCursorPosition(), wp.nameField().highlightPos(), null);
				}
			}
		}
		return null;
	}

	private void restoreFocus(final @Nullable FocusSnapshot snapshot) {
		if (snapshot == null) {
			return;
		}
		if (snapshot.isSearch() && this.search != null) {
			this.search.restoreCursor(snapshot.cursor(), snapshot.highlight());
			this.setFocused(this.search);
			return;
		}
		for (Block block : this.blocks) {
			List<? extends Block> rows = block instanceof Blocks.Card card ? cardRows(card) : List.of(block);
			for (Block row : rows) {
				if (snapshot.key() != null && row instanceof Blocks.SettingRow setting && Objects.equals(setting.key(), snapshot.key())) {
					AbstractWidget control = setting.control();
					if (control instanceof TextField field) {
						field.restoreCursor(snapshot.cursor(), snapshot.highlight());
					} else if (control instanceof SliderWidget slider && snapshot.sliderTyped() != null) {
						slider.restoreTyping(snapshot.sliderTyped());
					}
					this.setFocused(control);
					return;
				}
				if (snapshot.waypoint() != null && row instanceof Blocks.WaypointRow wp && wp.waypoint() == snapshot.waypoint()) {
					wp.nameField().restoreCursor(snapshot.cursor(), snapshot.highlight());
					this.setFocused(wp.nameField());
					return;
				}
			}
		}
	}

	private void addNav(final NavItem item, final int y, final int rowHeight) {
		item.setWidth(this.sidebarW - 12);
		item.setHeight(rowHeight - 1);
		if (this.iconNav) {
			int index = (y - this.navStart) / rowHeight;
			int colW = 36;
			int gap = 6;
			int gridLeft = this.panelX + (this.sidebarW - (colW * 2 + gap)) / 2;
			item.setWidth(colW);
			item.setPosition(gridLeft + (index % 2) * (colW + gap), this.navStart + (index / 2) * rowHeight);
			item.setDescription(item::getMessage);
		} else {
			item.setPosition(this.panelX + 6, y);
		}
		this.chrome.add(this.addWidget(item));
	}

	/** A full-width footer row below the categories; never part of the two-column icon grid. */
	private void addFooterNav(final NavItem item, final int y) {
		item.setWidth(this.sidebarW - 12);
		item.setHeight(18);
		item.setPosition(this.panelX + 6, y);
		this.chrome.add(this.addWidget(item));
	}

	private boolean isInCategory(final Category category) {
		return this.page instanceof CategoryPage(Category shown) && shown == category
			|| this.page instanceof ModulePage(Module module, Object ignored) && module.category() == category;
	}

	// ---- Navigation ----

	/** Goes to a top-level page (from the sidebar): clears the search and the Back history. */
	private void navigate(final Page target) {
		this.clearSearchField();
		this.beforeSearch = null;
		this.beforeSearchHistory = List.of();
		this.history.clear();
		this.show(target, 0.0);
	}

	/** Goes one level deeper; Back returns here, at the same scroll position. */
	private void open(final Page target) {
		this.history.push(new Visit(this.page, this.scrollTarget));
		this.show(target, 0.0);
	}

	private void openModule(final Module module, final @Nullable Object focus) {
		this.open(module == Modules.INTERFACE ? new GeneralPage(focus) : new ModulePage(module, focus));
	}

	private void back() {
		if (!this.history.isEmpty()) {
			Visit visit = this.history.pop();
			this.show(visit.page(), visit.scroll());
		} else if (this.page instanceof SearchPage) {
			this.clearSearchField();
			this.history.clear();
			this.beforeSearchHistory.forEach(this.history::addLast);
			this.beforeSearchHistory = List.of();
			this.show(this.beforeSearch != null ? this.beforeSearch : new AllPage(), this.searchScroll);
			this.beforeSearch = null;
		} else {
			this.onClose();
		}
	}

	private void show(final Page target, final double scrollTo) {
		this.page = target;
		this.picker = null;
		this.stopListening();
		this.buildPage();
		this.layoutBlocks(scrollTo);
		double clamped = Math.clamp(scrollTo, 0.0, this.maxScroll());
		this.scrollTarget = clamped;
		this.scroll.set((float) clamped);
		this.layoutBlocks(clamped);
		this.pendingFocus = switch (target) {
			case ModulePage(Module ignored, Object focus) -> focus;
			case GeneralPage(Object focus) -> focus;
			default -> null;
		};
	}

	/** Rebuilds the current page in place (e.g. after a waypoint was added), keeping the scroll position and focus. */
	private void refresh() {
		FocusSnapshot focus = this.captureFocus();
		this.buildPage();
		this.restoreFocus(focus);
	}

	private void clearSearchField() {
		this.query = "";
		if (this.search != null) {
			this.ignoreSearchChanges = true;
			this.search.setValue("");
			this.ignoreSearchChanges = false;
		}
	}

	private void onSearchChanged(final String text) {
		if (this.ignoreSearchChanges) {
			return;
		}

		this.query = text;
		String trimmed = text.trim();
		if (trimmed.isEmpty()) {
			if (this.page instanceof SearchPage) {
				Page target = this.beforeSearch != null ? this.beforeSearch : new AllPage();
				this.beforeSearch = null;
				this.history.clear();
				this.beforeSearchHistory.forEach(this.history::addLast);
				this.beforeSearchHistory = List.of();
				this.show(target, this.searchScroll);
			} else {
				this.history.removeIf(visit -> visit.page() instanceof SearchPage);
				if (this.back != null) {
					this.back.setVisible(!this.history.isEmpty());
				}
			}

			return;
		}

		if (!(this.page instanceof SearchPage)) {
			this.beforeSearch = this.page;
			this.beforeSearchHistory = List.copyOf(this.history);
			this.searchScroll = this.scrollTarget;

			this.history.clear();
		}

		this.show(new SearchPage(trimmed), 0.0);
	}

	// ---- Pages ----

	private void buildPage() {
		for (AbstractWidget widget : this.pageWidgets) {
			this.removeWidget(widget);
		}

		this.pageWidgets.clear();
		this.blocks.clear();
		switch (this.page) {
			case AllPage ignored -> {
				for (Category category : Category.FEATURES) {
					List<Module> modules = this.visible(Modules.in(category));
					if (!modules.isEmpty()) {
						this.blocks.add(new Blocks.Title(category.displayName()));
						this.blocks.add(new Blocks.Tiles(this.tiles(modules)));
					}
				}
			}
			case EnabledPage ignored -> this.buildEnabled();
			case CategoryPage(Category category) -> {
				if (category == Category.CHEATS) {
					this.blocks.add(new Blocks.Notice(Component.translatable("imtweakin.gui.cheats.notice"), Theme.CHEAT_NOTICE, Theme.CHEAT_NOTICE));
				}
				List<Module> modules = this.visible(Modules.in(category));
				if (modules.isEmpty()) {
					this.blocks.add(new Blocks.Text(Component.translatable("imtweakin.gui.locked.all_hidden"), Theme.TEXT_MUTED, true));
				} else {
					this.blocks.add(new Blocks.Tiles(this.tiles(modules)));
				}
			}
			case SearchPage(String text) -> this.buildSearch(text);
			case ModulePage(Module module, Object ignored) -> this.buildModule(module);
			case GeneralPage ignored -> this.buildGeneral();
		}

		for (Block block : this.blocks) {
			for (AbstractWidget widget : block.widgets) {
				this.addWidget(widget);
				this.pageWidgets.add(widget);
				if (widget instanceof UiWidget ui) {
					ui.setClip(this.viewport);
				} else if (widget instanceof TextField field) {
					field.setClip(this.viewport);
				}
			}
		}

		if (this.back != null) {
			this.back.setVisible(!this.history.isEmpty() || this.page instanceof SearchPage);
		}
	}

	/**
	 * The modules to list, in order, with locked cheat modules moved to the end, or left out when Hide Disabled
	 * Modules is on.
	 */
	private List<Module> visible(final List<Module> modules) {
		boolean hide = Modules.INTERFACE_HIDE_LOCKED.get();
		List<Module> unlocked = new ArrayList<>();
		List<Module> locked = new ArrayList<>();
		for (Module module : modules) {
			(module.locked() ? locked : unlocked).add(module);
		}

		if (!hide) {
			unlocked.addAll(locked);
		}

		return unlocked;
	}

	private List<ModuleTile> tiles(final List<Module> modules) {
		List<ModuleTile> tiles = new ArrayList<>();
		for (Module module : modules) {
			tiles.add(new ModuleTile(module, null, clicked -> this.openModule(clicked, null)));
		}

		return tiles;
	}

	/**
	 * The features that are on, grouped by category. A feature switched off here stays listed until the page is
	 * opened again, so it can be switched straight back on.
	 */
	private void buildEnabled() {
		this.enabledCount = enabledCount();
		boolean any = false;
		for (Category category : Category.FEATURES) {
			List<Module> on = Modules.in(category).stream().filter(module -> module.hasToggle() && module.shownOn()).toList();
			if (!on.isEmpty()) {
				any = true;
				this.blocks.add(new Blocks.Title(category.displayName()));
				this.blocks.add(new Blocks.Tiles(this.tiles(on)));
			}
		}

		List<Module> tools = Category.TOOLS.stream().flatMap(tool -> Modules.in(tool).stream())
			.filter(module -> module.hasToggle() && module.shownOn()).toList();
		if (!tools.isEmpty()) {
			any = true;
			this.blocks.add(new Blocks.Title(Component.translatable("imtweakin.gui.tools")));
			this.blocks.add(new Blocks.Tiles(this.tiles(tools)));
		}

		if (!any) {
			this.blocks.add(new Blocks.Text(Component.translatable("imtweakin.gui.enabled.none"), Theme.TEXT_MUTED, true));
		}
	}

	private void buildSearch(final String text) {
		List<Match> matches = search(text);
		if (matches.isEmpty()) {
			this.blocks.add(new Blocks.Text(Component.translatable("imtweakin.gui.search.none", text), Theme.TEXT_MUTED, true));
			return;
		}

		List<ModuleTile> tiles = new ArrayList<>();
		List<ModuleTile> lockedTiles = new ArrayList<>();
		boolean hide = Modules.INTERFACE_HIDE_LOCKED.get();
		for (Match match : matches) {
			if (match.module().locked()) {
				if (!hide) {
					lockedTiles.add(new ModuleTile(match.module(), match.subtitle(), clicked -> this.openModule(clicked, match.focus())));
				}

				continue;
			}

			tiles.add(new ModuleTile(match.module(), match.subtitle(), clicked -> this.openModule(clicked, match.focus())));
		}

		tiles.addAll(lockedTiles);
		if (tiles.isEmpty()) {
			this.blocks.add(new Blocks.Text(Component.translatable("imtweakin.gui.search.none", text), Theme.TEXT_MUTED, true));
			return;
		}

		this.blocks.add(new Blocks.Tiles(tiles));
	}

	/**
	 * Finds features whose name, settings, key binds, category or description contain every word typed.
	 * Name matches come first, then setting matches (which open the page right at that setting).
	 */
	private static List<Match> search(final String text) {
		String query = text.toLowerCase(Locale.ROOT);
		String[] words = query.split("\\s+");
		List<Match> matches = new ArrayList<>();
		for (Module module : Modules.all()) {
			String name = lower(module.displayName());
			if (name.startsWith(query)) {
				matches.add(new Match(module, 0, null, null));
				continue;
			}

			if (containsAll(name, words)) {
				matches.add(new Match(module, 1, null, null));
				continue;
			}

			Match settingMatch = null;
			for (Setting setting : module.settings()) {
				if (!setting.isHidden() && !(setting instanceof HudPosition) && containsAll(lower(setting.displayName()), words)) {
					settingMatch = new Match(module, 2, setting, setting.displayName());
					break;
				}
			}

			if (settingMatch == null) {
				for (String keyName : module.keyNames()) {
					KeyMapping mapping = KeyMapping.get(keyName);
					if (mapping != null && containsAll(lower(Component.translatable(mapping.getName())), words)) {
						settingMatch = new Match(module, 2, mapping, Component.translatable(mapping.getName()));
						break;
					}
				}
			}

			if (settingMatch != null) {
				matches.add(settingMatch);
				continue;
			}

			Component description = module.description();
			String category = module.category() == Category.GENERAL ? lower(Component.translatable("imtweakin.gui.general")) : lower(module.category().displayName());
			String haystack = name + " " + category + " " + (description == null ? "" : lower(description));
			if (containsAll(haystack, words)) {
				matches.add(new Match(module, 3, null, null));
			}
		}

		matches.sort(Comparator.comparingInt(Match::rank).thenComparing(match -> lower(match.module().displayName())));
		return matches;
	}

	private static String lower(final Component text) {
		return text.getString().toLowerCase(Locale.ROOT);
	}

	private static boolean containsAll(final String haystack, final String[] words) {
		for (String word : words) {
			if (!haystack.contains(word)) {
				return false;
			}
		}

		return true;
	}

	private void buildModule(final Module module) {
		SwitchWidget toggle = module.hasToggle() ? new SwitchWidget(module.displayName(), module::shownOn, value -> {
			if (!module.locked()) {
				module.setEnabled(value);
				ConfigManager.save();
			}
		}) : null;
		if (toggle != null) {
			toggle.active = !module.locked() && !(module == Modules.CONNECTED_TEXTURES && Continuity.loaded() && !Continuity.controllable());
		}

		this.blocks.add(new Blocks.Header(module, toggle));
		if (module.isCheat()) {
			CheatAccess.Restriction restriction = module.restriction();
			if (restriction != null) {
				this.blocks.add(new Blocks.Notice(restriction.message(), Theme.WARNING));
			} else if (!CheatAccess.inWorld()) {
				this.blocks.add(new Blocks.Notice(Component.translatable("imtweakin.gui.locked.note"), Theme.TEXT_MUTED));
			}
		}

		List<ButtonWidget> actions = new ArrayList<>();
		if ((module == Modules.SIGN_COPY || module == Modules.SHULKER_PREVIEW) && this.minecraft.player != null) {
			actions.add(new ButtonWidget(Component.translatable("imtweakin.data.clear"), ButtonWidget.Style.SECONDARY, () -> {
				if (module == Modules.SIGN_COPY) {
					dev.yotgun.imtweakin.client.config.DataStore.rememberSign("");
				} else {
					dev.yotgun.imtweakin.client.feature.inventory.EnderChestCache.clear();
					dev.yotgun.imtweakin.client.config.DataStore.forgetChest();
				}
			}).confirm(Component.translatable("imtweakin.gui.confirm")));
		}
		if (module.hudPosition() != null) {
			actions.add(new ButtonWidget(Component.translatable("imtweakin.gui.edit_position"), ButtonWidget.Style.SECONDARY,
				() -> this.minecraft.gui.setScreen(new HudEditorScreen(this, module))).glyph(Glyph.MOVE));
		}

		if (module == Modules.SEED_MAP) {
			actions.add(new ButtonWidget(Component.translatable("imtweakin.gui.open_seed_map"), ButtonWidget.Style.PRIMARY,
				() -> this.minecraft.gui.setScreen(new SeedMapScreen(this))).glyph(Glyph.PIN));
		}

		if (module == Modules.SCREENSHOT_MANAGER) {
			actions.add(new ButtonWidget(Component.translatable("imtweakin.gui.open_screenshots"), ButtonWidget.Style.PRIMARY,
				() -> dev.yotgun.imtweakin.client.feature.survival.ScreenshotManager.open(this.minecraft, this, null)).glyph(Glyph.PIN));
		}

		if (module == Modules.RADIUS_OVERLAYS) {
			actions.add(new ButtonWidget(
				Component.translatable(dev.yotgun.imtweakin.client.feature.survival.RadiusOverlays.isAnchored()
					? "imtweakin.radius_overlays.unpin_button" : "imtweakin.radius_overlays.pin_button"),
				ButtonWidget.Style.SECONDARY,
				() -> {
					dev.yotgun.imtweakin.client.feature.survival.RadiusOverlays.toggleAnchor(this.minecraft);
					this.refresh();
				}).glyph(Glyph.PIN).activeWhen(() -> this.minecraft.player != null && this.minecraft.level != null));
		}

		if (!actions.isEmpty()) {
			this.blocks.add(new Blocks.Buttons(actions, false));
		}

		if (module == Modules.DARK_MODE) {
			this.blocks.add(new Blocks.Notice(Component.translatable("imtweakin.gui.dark_mode.warning"), Theme.WARNING));
			List<Component> conflicts = dev.yotgun.imtweakin.client.feature.world.DarkMode.conflicts();
			if (!conflicts.isEmpty()) {
				Component names = net.minecraft.network.chat.ComponentUtils.formatList(conflicts, Component.literal(", "));
				this.blocks.add(new Blocks.Notice(Component.translatable("imtweakin.gui.dark_mode.conflicts", names), Theme.DANGER));
			}
		}

		if (module == Modules.CONNECTED_TEXTURES) {
			this.buildContinuity();
		}

		if (module == Modules.BETTER_CROSSHAIR) {
			this.blocks.add(new Blocks.Title(Component.translatable("imtweakin.gui.crosshair_preview")));
			this.blocks.add(new Blocks.CrosshairPreview());
		}

		// Settings come in titled groups when a module marks sections (e.g. Main Hand / Offhand).
		String title = "imtweakin.gui.settings";
		List<Block> group = new ArrayList<>();
		for (Setting setting : module.settings()) {
			Block row = this.settingRow(setting);
			if (row == null) {
				continue;
			}

			if (setting.section() != null) {
				if (!group.isEmpty()) {
					this.blocks.add(new Blocks.Title(Component.translatable(title)));
					this.blocks.add(new Blocks.Card(group));
					group = new ArrayList<>();
				}

				title = setting.section();
			}

			group.add(row);
		}

		if (!group.isEmpty()) {
			this.blocks.add(new Blocks.Title(Component.translatable(title)));
			this.blocks.add(new Blocks.Card(group));
		}

		if (module == Modules.WAYPOINTS) {
			this.buildWaypoints();
		}

		List<Block> keys = new ArrayList<>();
		for (String name : module.keyNames()) {
			Block row = this.keyRow(KeyMapping.get(name));
			if (row != null) {
				keys.add(row);
			}
		}

		if (!keys.isEmpty()) {
			this.blocks.add(new Blocks.Title(Component.translatable("imtweakin.gui.key_binds")));
			this.blocks.add(new Blocks.Card(keys));
		}

		boolean resettable = module.settings().stream().anyMatch(setting -> !setting.isHidden() && !(setting instanceof HudPosition)
			&& !(setting instanceof VanillaOptionSetting) && !(setting instanceof VanillaToggleSetting));
		if (resettable) {
			ButtonWidget reset = new ButtonWidget(Component.translatable("imtweakin.gui.reset_defaults"), ButtonWidget.Style.GHOST, () -> {
				for (Setting setting : module.settings()) {
					if (!setting.isHidden() && !(setting instanceof HudPosition)
						&& !(setting instanceof VanillaOptionSetting) && !(setting instanceof VanillaToggleSetting)) {
						setting.reset();
					}
				}

				ConfigManager.save();
				this.refresh();
			}).glyph(Glyph.RESET).confirm(Component.translatable("imtweakin.gui.reset_defaults.confirm"));
			reset.setDescription(() -> Component.translatable("imtweakin.gui.reset_defaults.desc"));
			this.blocks.add(new Blocks.Buttons(List.of(reset), false));
		}
	}

	/** Connected Textures hands over to Continuity when it's installed, and offers to install it when it isn't. */
	private void buildContinuity() {
		if (Continuity.loaded()) {
			boolean controllable = Continuity.controllable();
			this.blocks.add(new Blocks.Notice(Component.translatable(controllable ? "imtweakin.gui.continuity.active" : "imtweakin.gui.continuity.unreachable"),
				controllable ? Theme.GOOD : Theme.WARNING));
			return;
		}

		if (!Continuity.offered()) {
			return;
		}

		Continuity.State state = Continuity.state();
		this.blocks.add(switch (state) {
			case REVIEW -> new Blocks.Notice(Component.translatable("imtweakin.gui.continuity.review", Continuity.detail()), Theme.WARNING);
			case IDLE, WORKING -> new Blocks.Notice(Component.translatable("imtweakin.gui.continuity.offer"), Theme.accent());
			case INSTALLED -> new Blocks.Notice(Component.translatable("imtweakin.gui.continuity.installed", Continuity.detail()), Theme.GOOD);
			case UNAVAILABLE -> new Blocks.Notice(Component.translatable("imtweakin.gui.continuity.unavailable", Continuity.detail()), Theme.WARNING);
			case FAILED -> new Blocks.Notice(Component.translatable("imtweakin.gui.continuity.failed", Continuity.detail()), Theme.DANGER);
		});

		List<ButtonWidget> buttons = new ArrayList<>();
		if (state != Continuity.State.INSTALLED && state != Continuity.State.UNAVAILABLE) {
			boolean working = state == Continuity.State.WORKING;
			ButtonWidget install = new ButtonWidget(Component.translatable(working ? "imtweakin.gui.continuity.installing"
				: state == Continuity.State.REVIEW ? "imtweakin.gui.continuity.confirm" : state == Continuity.State.FAILED ? "imtweakin.gui.continuity.retry" : "imtweakin.gui.continuity.install"),
				ButtonWidget.Style.PRIMARY, () -> {
					Continuity.install(state);
					this.refresh();
				}).glyph(Glyph.PLUS).activeWhen(() -> Continuity.state() != Continuity.State.WORKING);
			install.setDescription(() -> Component.translatable("imtweakin.gui.continuity.install.desc", Continuity.gameVersion()));
			buttons.add(install);
			if (state == Continuity.State.REVIEW) {
				buttons.add(new ButtonWidget(Component.translatable("gui.cancel"), ButtonWidget.Style.SECONDARY, Continuity::cancelReview));
			}
		}

		if (state != Continuity.State.REVIEW) {
			buttons.add(new ButtonWidget(Component.translatable("imtweakin.gui.continuity.page"), ButtonWidget.Style.SECONDARY,
				() -> ConfirmLinkScreen.confirmLinkNow(this, Continuity.PAGE, true)).glyph(Glyph.ARROW));
		}
		this.blocks.add(new Blocks.Buttons(buttons, false));
	}

	private boolean unavailable(Page page) {
		return page instanceof CategoryPage(Category category) && this.visible(Modules.in(category)).isEmpty()
			|| page instanceof ModulePage(Module module, Object ignored) && Modules.INTERFACE_HIDE_LOCKED.get() && module.locked();
	}

	private static int enabledCount() {
		return (int) Modules.all().stream().filter(module -> module.hasToggle() && module.shownOn()).count();
	}

	private static long lockState() {
		return CheatAccess.signature() ^ (Modules.INTERFACE_HIDE_LOCKED.get() ? Long.MIN_VALUE : 0L);
	}

	@Override
	public void tick() {
		super.tick();
		if (this.page instanceof EnabledPage) {
			int currentEnabled = enabledCount();
			if (currentEnabled > this.enabledCount) {
				int previous = this.pageWidgets.indexOf(this.getFocused());
				this.refresh();
				if (previous >= 0 && !this.pageWidgets.isEmpty()) {
					this.setFocused(this.pageWidgets.get(Math.min(previous, this.pageWidgets.size() - 1)));
				}
			} else {
				this.enabledCount = currentEnabled;
			}
		}
		long locks = lockState();
		if (locks != this.lockState) {
			// Cheats got allowed or taken away (or Hide Disabled Modules changed): the sidebar and the lists change.
			this.lockState = locks;
			if (this.page instanceof CategoryPage(Category category) && this.visible(Modules.in(category)).isEmpty()) {
				this.page = new AllPage();
				this.history.clear();
			}

			this.rebuildWidgets();
		}

		int changes = Continuity.changes();
		if (changes != this.continuityChanges) {
			this.continuityChanges = changes;
			if (this.page instanceof ModulePage(Module module, Object ignored) && module == Modules.CONNECTED_TEXTURES) {
				this.refresh();
			}
		}
	}

	private @Nullable Block settingRow(final Setting setting) {
		if (setting.isHidden() || setting instanceof HudPosition) {
			return null;
		}

		AbstractWidget control = Controls.create(setting, 120, this::openColorPicker, this::openDropdown);
		if (control == null) {
			return null;
		}

		// Vanilla's own options aren't ours to reset: they are reset in vanilla's screens.
		boolean vanilla = setting instanceof VanillaOptionSetting || setting instanceof VanillaToggleSetting;
		Runnable reset = vanilla ? null : () -> {
			setting.reset();
			ConfigManager.save();
			this.refresh();
		};
		return new Blocks.SettingRow(setting.displayName(), setting::description, control, setting::isActive, setting::isDefault, reset, setting);
	}

	private @Nullable Block keyRow(final @Nullable KeyMapping mapping) {
		if (mapping == null) {
			return null;
		}

		KeyBindWidget widget = new KeyBindWidget(mapping, 120, this::startListening);
		return new Blocks.SettingRow(Component.translatable(mapping.getName()), () -> null, widget, () -> true, mapping::isDefault,
			widget::resetToDefault, mapping);
	}

	private void buildWaypoints() {
		this.waypointsShown = true;
		List<Waypoint> waypoints = Waypoints.list(this.minecraft);
		this.blocks.add(new Blocks.Title(Component.translatable("imtweakin.waypoints.title")));
		if (waypoints.isEmpty()) {
			String key = this.minecraft.level == null ? "imtweakin.waypoints.no_world" : "imtweakin.waypoints.none";
			this.blocks.add(new Blocks.Card(List.of(new Blocks.Text(Component.translatable(key), Theme.TEXT_MUTED, true))));
		} else {
			List<Block> rows = new ArrayList<>();
			for (Waypoint waypoint : List.copyOf(waypoints)) {
				rows.add(new Blocks.WaypointRow(waypoint, () -> {
					waypoints.remove(waypoint);
					Waypoints.save(this.minecraft);
					this.refresh();
				}));
			}

			this.blocks.add(new Blocks.Card(rows));
		}

		ButtonWidget add = new ButtonWidget(Component.translatable("imtweakin.waypoints.add"), ButtonWidget.Style.SECONDARY, () -> {
			Waypoints.addHere(this.minecraft);
			this.refresh();
		}).glyph(Glyph.PLUS).activeWhen(() -> this.minecraft.player != null && Modules.WAYPOINTS.enabled());
		add.setDescription(() -> add.active ? null : Component.translatable(this.minecraft.player == null
			? "imtweakin.waypoints.add.no_world" : "imtweakin.waypoints.add.disabled"));
		this.blocks.add(new Blocks.Buttons(List.of(add), false));
	}

	private void buildGeneral() {
		if (ConfigManager.hasSaveProblem() || dev.yotgun.imtweakin.client.config.DataStore.hasSaveProblem()) {
			this.blocks.add(new Blocks.Text(Component.translatable("imtweakin.data.problem"), Theme.TEXT, true));
		}
		if (dev.yotgun.imtweakin.client.config.DataStore.hasLegacy()) {
			ButtonWidget migrate = new ButtonWidget(Component.translatable("imtweakin.data.import"), ButtonWidget.Style.SECONDARY, () -> {
				dev.yotgun.imtweakin.client.config.DataStore.importLegacy();
				this.refresh();
			}).confirm(Component.translatable("imtweakin.gui.confirm"));
			this.blocks.add(new Blocks.Buttons(List.of(migrate), false));
		}
		this.blocks.add(new Blocks.Title(Component.translatable("imtweakin.gui.presets")));
		ButtonWidget vanilla = new ButtonWidget(Component.translatable("imtweakin.gui.apply"), ButtonWidget.Style.SECONDARY, () -> {
			Presets.applyVanilla();
			TweakinToast.show(PRESET_TOAST, Component.translatable("imtweakin.gui.preset.vanilla.done"), null, 3000L);
		}).confirm(Component.translatable("imtweakin.gui.confirm"));
		vanilla.setDescription(() -> Component.translatable("imtweakin.gui.preset.vanilla.desc"));
		List<Module> pvpModules = Presets.pvpModules();
		ButtonWidget pvp = new ButtonWidget(Component.translatable("imtweakin.gui.apply"), ButtonWidget.Style.SECONDARY, () -> {
			Presets.applyPvp();
			TweakinToast.show(PRESET_TOAST, Component.translatable("imtweakin.gui.preset.pvp.done"), null, 3000L);
		}).confirm(Component.translatable("imtweakin.gui.confirm"));
		pvp.setDescription(() -> {
			MutableComponent text = Component.translatable("imtweakin.gui.preset.pvp.desc");
			for (Module module : pvpModules) {
				text.append("\n• ").append(module.displayName());
			}

			return text;
		});
		ButtonWidget resetAll = new ButtonWidget(Component.translatable("imtweakin.gui.reset"), ButtonWidget.Style.SECONDARY, () -> {
			Presets.resetEverything();
			TweakinToast.show(PRESET_TOAST, Component.translatable("imtweakin.gui.preset.reset.done"), null, 3000L);
			this.refresh();
		}).confirm(Component.translatable("imtweakin.gui.confirm"));
		resetAll.setDescription(() -> Component.translatable("imtweakin.gui.preset.reset.desc"));
		// Same width, so the buttons line up.
		int buttonWidth = Math.max(resetAll.getWidth(), Math.max(vanilla.getWidth(), pvp.getWidth()));
		vanilla.width(buttonWidth);
		pvp.width(buttonWidth);
		resetAll.width(buttonWidth);
		this.blocks.add(new Blocks.Card(List.of(
			new Blocks.ActionRow(Component.translatable("imtweakin.gui.preset.vanilla"), Component.translatable("imtweakin.gui.preset.vanilla.short"), vanilla),
			new Blocks.ActionRow(Component.translatable("imtweakin.gui.preset.pvp"), Component.translatable("imtweakin.gui.preset.pvp.short", pvpModules.size()), pvp),
			new Blocks.ActionRow(Component.translatable("imtweakin.gui.preset.reset"), Component.translatable("imtweakin.gui.preset.reset.short"), resetAll)
		)));

		String sectionTitle = "imtweakin.gui.interface";
		List<Block> group = new ArrayList<>();
		for (Setting setting : Modules.INTERFACE.settings()) {
			Block row = this.settingRow(setting);
			if (row == null) {
				continue;
			}
			if (setting.section() != null) {
				if (!group.isEmpty()) {
					this.blocks.add(new Blocks.Title(Component.translatable(sectionTitle)));
					this.blocks.add(new Blocks.Card(group));
					group = new ArrayList<>();
				}
				sectionTitle = setting.section();
			}
			group.add(row);
		}
		if (!group.isEmpty()) {
			this.blocks.add(new Blocks.Title(Component.translatable(sectionTitle)));
			this.blocks.add(new Blocks.Card(group));
		}

		Block menuKey = this.keyRow(KeyMapping.get("key.imtweakin.open_menu"));
		if (menuKey != null) {
			this.blocks.add(new Blocks.Title(Component.translatable("imtweakin.gui.key_binds")));
			this.blocks.add(new Blocks.Card(List.of(menuKey)));
		}

		String version = Platform.INSTANCE.modVersion(ImTweakin.MOD_ID).orElse("");
		this.blocks.add(new Blocks.Text(Component.translatable("imtweakin.gui.version", version), Theme.TEXT_DISABLED, true));
	}

	// ---- Modals: colour picker and key capture ----

	private void openColorPicker(final ColorSwatch swatch) {
		this.stopListening();
		this.picker = new ColorPicker(swatch.setting(), swatch.getX(), swatch.getY(), swatch.getWidth(), swatch.getHeight(),
			this.panelX, this.panelY, this.panelW, this.panelH);
	}

	private void openDropdown(final DropdownWidget dropdown) {
		this.stopListening();
		this.picker = new DropdownPicker(dropdown, this.panelX, this.panelY, this.panelW, this.panelH);
	}

	private void startListening(final KeyBindWidget widget) {
		if (this.listening != null && this.listening != widget) {
			this.listening.setListening(false);
		}

		this.listening = widget;
	}

	private void stopListening() {
		if (this.listening != null) {
			this.listening.setListening(false);
			this.listening = null;
		}
	}

	// ---- Layout and scrolling ----

	private int maxScroll() {
		return Math.max(0, this.contentHeight - this.viewport.height());
	}

	private void layoutBlocks(final double offset) {
		int x = this.viewport.left() + PAD;
		int width = this.viewport.width() - PAD * 2;
		int top = this.viewport.top() + 4 - (int) Math.round(offset);
		int y = top;
		for (Block block : this.blocks) {
			y += block.place(x, y, width);
			y += block.gapAfter();
		}

		this.contentHeight = y - top + 4;
	}

	/** After jumping to a setting from a search, scroll it into view and flash it once. */
	private void applyPendingFocus() {
		if (this.pendingFocus == null) {
			return;
		}

		for (Block block : this.blocks) {
			List<? extends Block> rows = block instanceof Blocks.Card card ? cardRows(card) : List.of(block);
			for (Block row : rows) {
				if (row instanceof Blocks.SettingRow setting && Objects.equals(setting.key(), this.pendingFocus)) {
					double wanted = row.y - this.viewport.top() + this.scroll.peek() - this.viewport.height() / 3.0;
					this.scrollTarget = Math.clamp(wanted, 0.0, this.maxScroll());
					setting.flash();
				}
			}
		}

		this.pendingFocus = null;
	}

	private static List<? extends Block> cardRows(final Blocks.Card card) {
		return card.rows();
	}

	/** Keeps the widget focused with Tab or the arrow keys on screen. */
	private void followKeyboardFocus() {
		if (!this.minecraft.getLastInputType().isKeyboard() || !(this.getFocused() instanceof AbstractWidget widget) || !this.pageWidgets.contains(widget)) {
			return;
		}

		int top = this.viewport.top() + 4;
		int bottom = this.viewport.bottom() - 4;
		if (widget.getY() < top) {
			this.scrollTarget = Math.max(0.0, this.scroll.peek() - (top - widget.getY()));
		} else if (widget.getBottom() > bottom) {
			this.scrollTarget = Math.min(this.maxScroll(), this.scroll.peek() + (widget.getBottom() - bottom));
		}
	}

	private int scrollbarX() {
		return this.panelX + this.panelW - 5;
	}

	private int thumbHeight() {
		int track = Math.max(1, this.viewport.height() - 4);
		return Math.min(track, Math.max(18, track * this.viewport.height() / Math.max(1, this.contentHeight)));
	}

	private int thumbY(final double offset) {
		int track = this.viewport.height() - 4;
		int max = this.maxScroll();
		return this.viewport.top() + 2 + (max == 0 ? 0 : (int) Math.round((track - this.thumbHeight()) * offset / max));
	}

	private void dragScrollbar(final double mouseY) {
		int track = this.viewport.height() - 4 - this.thumbHeight();
		double fraction = track <= 0 ? 0.0 : (mouseY - this.scrollbarGrab - this.viewport.top() - 2) / track;
		this.scrollTarget = Math.clamp(fraction, 0.0, 1.0) * this.maxScroll();
		this.scroll.set((float) this.scrollTarget);
	}

	// ---- Drawing ----

	@Override
	public void extractBackground(final GuiGraphicsExtractor graphics) {
		this.openAnim.get();
		super.extractBackground(graphics);
	}

	@Override
	protected void extractMenuBackground(final GuiGraphicsExtractor graphics) {
		// A light dim instead of vanilla's dark menu texture: the blurred world or panorama stays visible around the window.
		// Fades in and out with the window.
		int alpha = Math.round(0x66 * Math.clamp(this.openAnim.value(), 0.0F, 1.0F));
		graphics.fill(0, 0, this.width, this.height, alpha << 24);
	}

	@Override
	public void extractRenderState(final GuiGraphicsExtractor graphics) {
		try (var fade = new MenuFade(this.openAnim.value())) {
			this.extractMenu(graphics);
		}
	}

	private void extractMenu(final GuiGraphicsExtractor graphics) {
		if (this.closing) {
			// Input is ignored while closing; just play the window (and any open popup) out cleanly.
			graphics.extractWithoutMouse(() -> {
				this.drawWindow(graphics);
				if (this.picker != null) {
					this.picker.render(graphics, -1, -1);
				}
			});
			if (this.openAnim.closed()) {
				this.queueFinishClose();
			}
			return;
		}

		this.scrollTarget = Math.clamp(this.scrollTarget, 0.0, this.maxScroll());
		this.scroll.target((float) this.scrollTarget);
		this.layoutBlocks(this.scroll.get());
		this.applyPendingFocus();
		this.followKeyboardFocus();

		if (this.picker != null && this.picker.closed()) {
			this.picker = null;
		}

		if (this.picker != null) {
			if (this.picker.closing()) {
				this.drawWindow(graphics);
				this.picker.render(graphics, -1, -1);
			} else {
				// Nothing under the popup reacts to the pointer while it's open.
				graphics.extractWithoutMouse(() -> this.drawWindow(graphics));
				this.picker.render(graphics, graphics.mouseX(), graphics.mouseY());
			}
		} else {
			this.drawWindow(graphics);
		}
	}

	private void drawWindow(final GuiGraphicsExtractor graphics) {
		int mouseX = graphics.mouseX();
		int mouseY = graphics.mouseY();
		Draw.round(graphics, this.panelX - 1, this.panelY + 1, this.panelW + 2, this.panelH + 2, 0x40000000, 4);
		Draw.round(graphics, this.panelX, this.panelY, this.panelW, this.panelH, Theme.PANEL, 4);
		Draw.round(graphics, this.panelX, this.panelY, this.sidebarW + 4, this.panelH, Theme.SIDEBAR, 4);
		graphics.fill(this.panelX + this.sidebarW, this.panelY, this.panelX + this.sidebarW + 4, this.panelY + this.panelH, Theme.PANEL);
		Draw.outline(graphics, this.panelX, this.panelY, this.panelW, this.panelH, Theme.HAIRLINE, 4);

		Glyph.logo(graphics, this.panelX + 9, this.panelY + 9, Theme.TEXT_MUTED, Theme.accent());
		Draw.clipped(graphics, this.font, this.title, this.panelX + 25, this.panelY + 10, this.sidebarW - 30, Theme.TEXT);

		this.drawHeader(graphics, mouseX, mouseY);
		if (this.search != null) {
			this.search.extractRenderState(graphics);
		}

		for (AbstractWidget widget : this.chrome) {
			widget.extractRenderState(graphics);
		}

		ScreenRectangle view = this.viewport;
		graphics.enableScissor(view.left(), view.top(), view.right(), view.bottom());
		for (Block block : this.blocks) {
			if (block.y + block.height >= view.top() && block.y <= view.bottom()) {
				block.draw(graphics, mouseX, mouseY);
			}
		}

		for (AbstractWidget widget : this.pageWidgets) {
			if (widget.getBottom() >= view.top() && widget.getY() <= view.bottom()) {
				widget.extractRenderState(graphics);
			}
		}

		graphics.disableScissor();

		if (this.scroll.peek() > 0.5F) {
			graphics.fill(view.left(), view.top(), view.right(), view.top() + 1, Theme.HAIRLINE);
		}

		if (this.maxScroll() > 0) {
			boolean hovered = Draw.inside(mouseX, mouseY, this.scrollbarX() - 2, view.top(), 6, view.height());
			int thumbY = this.thumbY(this.scroll.peek());
			int color = Theme.fade(Theme.TEXT_MUTED, hovered || this.draggingScrollbar ? 0.7F : 0.3F);
			Draw.round(graphics, this.scrollbarX(), thumbY, 2, this.thumbHeight(), color, 1);
			if (hovered || this.draggingScrollbar) {
				graphics.requestCursor(CursorTypes.POINTING_HAND);
			}
		}

	}

	private void drawHeader(final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY) {
		int left = this.viewport.left() + (this.back != null && this.back.isVisible() ? 26 : PAD + 2);
		int right = this.panelX + this.panelW - 28;
		int y = this.panelY + 11;
		this.parentCrumb = null;
		if (this.page instanceof ModulePage(Module module, Object ignored) && (!module.category().isTool() || !this.history.isEmpty())) {
			Component parentTitle = this.history.isEmpty() ? module.category().displayName() : this.titleOf(this.history.peek().page());
			int parentWidth = Math.min(this.font.width(parentTitle), (right - left) / 2);
			boolean hovered = Draw.inside(mouseX, mouseY, left - 2, y - 4, parentWidth + 4, 16) && !this.history.isEmpty();
			Draw.clipped(graphics, this.font, parentTitle, left, y, parentWidth, hovered ? Theme.TEXT : Theme.TEXT_MUTED);
			if (hovered) {
				graphics.requestCursor(CursorTypes.POINTING_HAND);
			}
			if (!this.history.isEmpty()) {
				this.parentCrumb = new ScreenRectangle(left - 2, y - 4, parentWidth + 4, 16);
			}

			int chevronX = left + parentWidth + 5;
			Glyph.CHEVRON.draw(graphics, chevronX, y, Theme.TEXT_DISABLED);
			Draw.clipped(graphics, this.font, module.displayName(), chevronX + 9, y, right - chevronX - 9, Theme.TEXT);
		} else {
			Draw.clipped(graphics, this.font, this.titleOf(this.page), left, y, right - left, Theme.TEXT);
		}
	}

	private Component titleOf(final Page shown) {
		return switch (shown) {
			case AllPage ignored -> Component.translatable("imtweakin.gui.all_features");
			case EnabledPage ignored -> Component.translatable("imtweakin.gui.enabled.title");
			case CategoryPage(Category category) -> category.displayName();
			case ModulePage(Module module, Object ignored) -> module.displayName();
			case GeneralPage ignored -> Component.translatable("imtweakin.gui.general");
			case SearchPage(String text) -> Component.translatable("imtweakin.gui.search.results", text);
		};
	}

	// ---- Input ----

	@Override
	public boolean mouseClicked(final MouseButtonEvent event, final boolean doubleClick) {
		if (this.closing) {
			return true;
		}

		if (this.picker != null && !this.picker.closing()) {
			if (!this.picker.mouseClicked(event, doubleClick) || this.picker.done()) {
				this.picker.close();
			}

			return true;
		}

		if (this.listening != null) {
			// Left click cancels (that's how people "click away"); other mouse buttons get bound, like vanilla.
			if (event.isLeftMouse()) {
				this.stopListening();
			} else {
				KeyBindWidget widget = this.listening;
				this.listening = null;
				widget.bind(InputConstants.Type.MOUSE.getOrCreate(event.button()));
			}

			return true;
		}

		// The menu key can be a mouse button too, and the mouse's own Back button goes up a level, like in a browser.
		KeyMapping menuKey = KeyMapping.get("key.imtweakin.open_menu");
		if (!event.isLeftMouse() && menuKey != null && menuKey.matchesMouse(event)) {
			this.onClose();
			return true;
		}

		if (event.button() == InputConstants.MOUSE_BUTTON_4) {
			UiWidget.playButtonClickSound(this.minecraft.getSoundManager());
			this.back();
			return true;
		}

		if (event.isLeftMouse() && this.maxScroll() > 0 && Draw.inside(event.x(), event.y(), this.scrollbarX() - 2, this.viewport.top(), 6, this.viewport.height())) {
			int thumbY = this.thumbY(this.scroll.peek());
			this.scrollbarGrab = event.y() >= thumbY && event.y() < thumbY + this.thumbHeight() ? event.y() - thumbY : this.thumbHeight() / 2.0;
			this.draggingScrollbar = true;
			this.dragScrollbar(event.y());
			return true;
		}

		if (this.parentCrumb != null && this.parentCrumb.containsPoint((int) event.x(), (int) event.y())) {
			UiWidget.playButtonClickSound(this.minecraft.getSoundManager());
			this.back();
			return true;
		}

		if (super.mouseClicked(event, doubleClick)) {
			return true;
		}

		this.setFocused(null);
		return false;
	}

	@Override
	public boolean mouseReleased(final MouseButtonEvent event) {
		if (this.closing) {
			return true;
		}

		if (this.picker != null && !this.picker.closing()) {
			this.picker.mouseReleased(event);
			return true;
		}

		this.draggingScrollbar = false;
		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseDragged(final MouseButtonEvent event, final double dx, final double dy) {
		if (this.closing) {
			return true;
		}

		if (this.picker != null && !this.picker.closing()) {
			this.picker.mouseDragged(event);
			return true;
		}

		if (this.draggingScrollbar) {
			this.dragScrollbar(event.y());
			return true;
		}

		return super.mouseDragged(event, dx, dy);
	}

	@Override
	public boolean mouseScrolled(final double x, final double y, final double scrollX, final double scrollY) {
		if (this.closing) {
			return true;
		}

		if (this.picker != null && !this.picker.closing()) {
			this.picker.mouseScrolled(x, y, scrollY);
			return true;
		}

		if (this.viewport.containsPoint((int) x, (int) y)) {
			if (this.getChildAt(x, y).orElse(null) instanceof ChoiceWidget<?> choice && choice.mouseScrolled(x, y, scrollX, scrollY)) {
				return true;
			}

			this.scrollTarget = Math.clamp(this.scrollTarget - scrollY * 32.0, 0.0, this.maxScroll());
			return true;
		}

		return super.mouseScrolled(x, y, scrollX, scrollY);
	}

	@Override
	public boolean keyPressed(final KeyEvent event) {
		if (this.closing) {
			return true;
		}

		if (this.listening != null) {
			KeyBindWidget widget = this.listening;
			if (event.isEscape()) {
				this.stopListening();
				return true;
			}

			InputConstants.Key key = event.key() == InputConstants.KEY_BACKSPACE || event.key() == InputConstants.KEY_DELETE
				? InputConstants.UNKNOWN : InputConstants.getKey(event);
			if (key.equals(InputConstants.UNKNOWN) && event.key() != InputConstants.KEY_BACKSPACE && event.key() != InputConstants.KEY_DELETE) {
				return true;
			}

			this.listening = null;
			widget.bind(key);
			return true;
		}

		if (this.picker != null && !this.picker.closing()) {
			if (event.isEscape()) {
				this.picker.close();
			} else {
				this.picker.keyPressed(event);
				if (this.picker.done()) {
					this.picker.close();
				}
			}

			return true;
		}

		GuiEventListener focused = this.getFocused();
		if (focused instanceof SliderWidget slider && slider.isTypingValue()) {
			return slider.keyPressed(event) || super.keyPressed(event);
		}

		boolean typing = focused instanceof EditBox;
		if (event.hasControlDown() && event.key() == InputConstants.KEY_F && this.search != null) {
			this.setFocused(this.search);
			return true;
		}

		if (event.isEscape()) {
			if (focused == this.search && this.search != null && !this.search.getValue().isEmpty()) {
				this.search.setValue("");
				this.setFocused(null);
			} else if (typing) {
				this.setFocused(null);
			} else {
				this.back();
			}

			return true;
		}

		if (focused == this.search && event.isConfirmation() && this.page instanceof SearchPage) {
			// Enter in the search box opens the best match.
			for (AbstractWidget widget : this.pageWidgets) {
				if (widget instanceof ModuleTile tile) {
					UiWidget.playButtonClickSound(this.minecraft.getSoundManager());
					tile.activate();
					return true;
				}
			}
		}

		// The menu key closes the menu again, unless someone is typing.
		KeyMapping menuKey = KeyMapping.get("key.imtweakin.open_menu");
		if (!typing && menuKey != null && menuKey.matches(event)) {
			this.onClose();
			return true;
		}

		// Typing anywhere outside a module starts a search. The game only receives typed characters while a
		// text box is active, so the first letter comes from the key press itself; the box takes the rest.
		if (!typing && this.searchByTyping() && !event.hasControlDown() && !event.hasAltDown()) {
			int code = event.keycode(); // follows the keyboard layout: a printable key's code is its character
			if (code > 0 && code < 0x7F && Character.isLetterOrDigit(code)) {
				int character = event.hasShiftDown() ? Character.toUpperCase(code) : code;
				this.setFocused(this.search);
				this.search.insertText(Character.toString(character));
				this.typedFirst = character;
				this.typedFirstAt = Util.getMillis();
				return true;
			}
		}

		if (!typing && this.scrollByKey(event.key())) {
			return true;
		}

		return super.keyPressed(event);
	}

	/** Page Up/Down, Home and End scroll the page. */
	private boolean scrollByKey(final int key) {
		double page = Math.max(32.0, this.viewport.height() - 24.0);
		double wanted;
		switch (key) {
			case InputConstants.KEY_PAGEUP -> wanted = this.scrollTarget - page;
			case InputConstants.KEY_PAGEDOWN -> wanted = this.scrollTarget + page;
			case InputConstants.KEY_HOME -> wanted = 0.0;
			case InputConstants.KEY_END -> wanted = this.maxScroll();
			default -> {
				return false;
			}
		}

		// Like the wheel: the page may leave the focused control behind.
		this.minecraft.setLastInputType(InputType.MOUSE);
		this.scrollTarget = Math.clamp(wanted, 0.0, this.maxScroll());
		return true;
	}

	/** Whether typing without clicking the search box searches: on every page except a module's own page. */
	private boolean searchByTyping() {
		return this.search != null && !(this.page instanceof ModulePage) && !(this.page instanceof GeneralPage);
	}

	@Override
	public boolean charTyped(final CharacterEvent event) {
		if (this.closing) {
			return true;
		}

		if (this.listening != null) {
			return true;
		}

		if (this.picker != null && !this.picker.closing()) {
			return this.picker.charTyped(event);
		}

		// The key press that started a search already typed its letter; don't let the same press type it twice.
		if (this.typedFirst != 0) {
			boolean duplicate = Character.toLowerCase(event.codepoint()) == Character.toLowerCase(this.typedFirst)
				&& Util.getMillis() - this.typedFirstAt < 100L;
			this.typedFirst = 0;
			if (duplicate) {
				return true;
			}
		}

		if (this.getFocused() instanceof SliderWidget slider && slider.isTypingValue()) {
			return slider.charTyped(event);
		}

		// Typing anywhere outside a module starts a search.
		if (!(this.getFocused() instanceof EditBox) && this.searchByTyping() && Character.isLetterOrDigit(event.codepoint())) {
			this.setFocused(this.search);
			return this.search.charTyped(event);
		}

		return super.charTyped(event);
	}

	// ---- Closing ----

	/** Plays the window out (the reverse of opening), then returns to the parent screen. */
	@Override
	public void onClose() {
		if (this.closing) {
			return;
		}

		if (!Theme.animations() || this.openAnim.value() <= 0.0F) {
			this.finishClose();
			return;
		}

		this.closing = true;
		this.stopListening();
		this.draggingScrollbar = false;
		this.setFocused(null);
		this.openAnim.play(false);
	}

	/** Switches screens on the next client task run, not in the middle of extracting this frame. */
	private void queueFinishClose() {
		if (!this.closeQueued) {
			this.closeQueued = true;
			this.minecraft.schedule(this::finishClose);
		}
	}

	private void finishClose() {
		// Something else (a disconnect, another mod) may have replaced the screen meanwhile.
		if (this.minecraft.gui.screen() == this) {
			this.minecraft.gui.setScreen(this.parent);
		}
	}

	@Override
	public void removed() {
		super.removed();
		dev.yotgun.imtweakin.client.gui.ui.Tooltips.clear();
		ConfigManager.save();
		if (this.waypointsShown) {
			Waypoints.save(this.minecraft);
		}

		if (this.page instanceof SearchPage) {
			rememberedPage = this.beforeSearch != null ? this.beforeSearch : new AllPage();
			rememberedHistory = List.of();
		} else {
			rememberedPage = this.page instanceof ModulePage(Module module, Object ignored) ? new ModulePage(module, null) : this.page;
			rememberedHistory = List.copyOf(this.history);
		}
	}
}
