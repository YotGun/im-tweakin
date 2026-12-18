package dev.yotgun.imtweakin.client.gui.menu;

import com.mojang.blaze3d.platform.InputConstants;
import dev.yotgun.imtweakin.ImTweakin;
import dev.yotgun.imtweakin.client.config.Category;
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
import net.fabricmc.loader.api.FabricLoader;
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
	private String query = "";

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
	private boolean waypointsShown;
	private @Nullable ScreenRectangle parentCrumb;

	private double scrollTarget;
	private final Anim scroll = new Anim(18.0F);
	/** The window opening; closing plays the same curve backwards. */
	private final Tween openAnim = new Tween(0.18F);
	private final Anim pageSlide = new Anim(22.0F, 0.0F);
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
		screen.history.push(new Visit(new CategoryPage(module.category()), 0.0));
		screen.page = new ModulePage(module, null);
		return screen;
	}

	// ---- Setup ----

	@Override
	protected void init() {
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
		this.picker = null;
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
		int count = 2 + Category.FEATURES.size();
		int editHudTop = this.panelY + this.panelH - 6 - ButtonWidget.HEIGHT;
		int footerTop = editHudTop - 4 - 18;
		// On a short screen General moves next to Edit HUD as just its icon, so every category still fits.
		boolean compactFooter = (footerTop - 6 - navTop) / count < 16;
		if (compactFooter) {
			footerTop = editHudTop;
		}

		int rowHeight = Math.clamp((footerTop - 6 - navTop) / count, 16, 20);
		this.addNav(new NavItem(Component.translatable("imtweakin.gui.all"), Icons.ALL,
			() -> this.page instanceof AllPage, () -> this.navigate(new AllPage())), navTop, rowHeight);
		this.addNav(new NavItem(Component.translatable("imtweakin.gui.enabled"), Icons.ENABLED,
			() -> this.page instanceof EnabledPage, () -> this.navigate(new EnabledPage())), navTop + rowHeight, rowHeight);
		for (int i = 0; i < Category.FEATURES.size(); i++) {
			Category category = Category.FEATURES.get(i);
			this.addNav(new NavItem(category.displayName(), Icons.of(category), () -> this.isInCategory(category),
				() -> this.navigate(new CategoryPage(category))), navTop + (i + 2) * rowHeight, rowHeight);
		}

		NavItem general = new NavItem(Component.translatable("imtweakin.gui.general"), Icons.GENERAL,
			() -> this.page instanceof GeneralPage, () -> this.navigate(new GeneralPage(null)));
		int editHudWidth = this.sidebarW - 12;
		if (compactFooter) {
			editHudWidth -= ButtonWidget.HEIGHT + 2;
			general.setWidth(ButtonWidget.HEIGHT);
			general.setHeight(ButtonWidget.HEIGHT);
			general.setPosition(this.panelX + 6 + editHudWidth + 2, editHudTop);
			general.setDescription(() -> Component.translatable("imtweakin.gui.general"));
			this.chrome.add(this.addWidget(general));
		} else {
			this.addNav(general, footerTop, 18);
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
		if (!this.opened) {
			// Start the clock now, not when the screen object was made, so a slow first frame can't skip the animation.
			this.opened = true;
			this.openAnim.restart();
		}
		this.openAnim.play(!this.closing);
	}

	private void addNav(final NavItem item, final int y, final int rowHeight) {
		item.setWidth(this.sidebarW - 12);
		item.setHeight(rowHeight - 1);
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
		this.history.clear();
		// Slides in from the left, like going Back.
		this.pageSlide.set(-10.0F);
		this.pageSlide.target(0.0F);
		this.show(target, 0.0);
	}

	/** Goes one level deeper; Back returns here, at the same scroll position. */
	private void open(final Page target) {
		this.history.push(new Visit(this.page, this.scrollTarget));
		this.pageSlide.set(10.0F);
		this.pageSlide.target(0.0F);
		this.show(target, 0.0);
	}

	private void openModule(final Module module, final @Nullable Object focus) {
		this.open(module == Modules.INTERFACE ? new GeneralPage(focus) : new ModulePage(module, focus));
	}

	private void back() {
		if (!this.history.isEmpty()) {
			Visit visit = this.history.pop();
			this.pageSlide.set(-10.0F);
			this.pageSlide.target(0.0F);
			this.show(visit.page(), visit.scroll());
		} else if (this.page instanceof SearchPage) {
			this.clearSearchField();
			this.show(this.beforeSearch != null ? this.beforeSearch : new AllPage(), 0.0);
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
		this.scrollTarget = scrollTo;
		this.scroll.set((float) scrollTo);
		this.pendingFocus = switch (target) {
			case ModulePage(Module ignored, Object focus) -> focus;
			case GeneralPage(Object focus) -> focus;
			default -> null;
		};
	}

	/** Rebuilds the current page in place (e.g. after a waypoint was added), keeping the scroll position. */
	private void refresh() {
		this.buildPage();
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
				this.show(target, 0.0);
			}

			return;
		}

		if (!(this.page instanceof SearchPage)) {
			if (this.history.isEmpty()) {
				this.beforeSearch = this.page;
			}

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
					this.blocks.add(new Blocks.Title(category.displayName()));
					this.blocks.add(new Blocks.Tiles(this.tiles(Modules.in(category))));
				}
			}
			case EnabledPage ignored -> this.buildEnabled();
			case CategoryPage(Category category) -> this.blocks.add(new Blocks.Tiles(this.tiles(Modules.in(category))));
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
		boolean any = false;
		for (Category category : Category.FEATURES) {
			List<Module> on = Modules.in(category).stream().filter(module -> module.hasToggle() && module.enabled()).toList();
			if (!on.isEmpty()) {
				any = true;
				this.blocks.add(new Blocks.Title(category.displayName()));
				this.blocks.add(new Blocks.Tiles(this.tiles(on)));
			}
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
		for (Match match : matches) {
			tiles.add(new ModuleTile(match.module(), match.subtitle(), clicked -> this.openModule(clicked, match.focus())));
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
		SwitchWidget toggle = module.hasToggle() ? new SwitchWidget(module.displayName(), module::enabled, value -> {
			module.setEnabled(value);
			ConfigManager.save();
		}) : null;
		this.blocks.add(new Blocks.Header(module, toggle));

		List<ButtonWidget> actions = new ArrayList<>();
		if (module.hudPosition() != null) {
			actions.add(new ButtonWidget(Component.translatable("imtweakin.gui.edit_position"), ButtonWidget.Style.SECONDARY,
				() -> this.minecraft.gui.setScreen(new HudEditorScreen(this, module))).glyph(Glyph.MOVE));
		}

		if (module == Modules.SEED_MAP) {
			actions.add(new ButtonWidget(Component.translatable("imtweakin.gui.open_seed_map"), ButtonWidget.Style.PRIMARY,
				() -> this.minecraft.gui.setScreen(new SeedMapScreen(this))).glyph(Glyph.PIN));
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
					if (!setting.isHidden() && !(setting instanceof HudPosition)) {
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

		Continuity.State state = Continuity.state();
		this.blocks.add(switch (state) {
			case IDLE, WORKING -> new Blocks.Notice(Component.translatable("imtweakin.gui.continuity.offer"), Theme.accent());
			case INSTALLED -> new Blocks.Notice(Component.translatable("imtweakin.gui.continuity.installed", Continuity.detail()), Theme.GOOD);
			case UNAVAILABLE -> new Blocks.Notice(Component.translatable("imtweakin.gui.continuity.unavailable", Continuity.detail()), Theme.WARNING);
			case FAILED -> new Blocks.Notice(Component.translatable("imtweakin.gui.continuity.failed", Continuity.detail()), Theme.DANGER);
		});

		List<ButtonWidget> buttons = new ArrayList<>();
		if (state != Continuity.State.INSTALLED && state != Continuity.State.UNAVAILABLE) {
			boolean working = state == Continuity.State.WORKING;
			ButtonWidget install = new ButtonWidget(Component.translatable(working ? "imtweakin.gui.continuity.installing"
				: state == Continuity.State.FAILED ? "imtweakin.gui.continuity.retry" : "imtweakin.gui.continuity.install"),
				ButtonWidget.Style.PRIMARY, () -> {
					Continuity.install();
					this.refresh();
				}).glyph(Glyph.PLUS).activeWhen(() -> Continuity.state() != Continuity.State.WORKING);
			install.setDescription(() -> Component.translatable("imtweakin.gui.continuity.install.desc", Continuity.gameVersion()));
			buttons.add(install);
		}

		buttons.add(new ButtonWidget(Component.translatable("imtweakin.gui.continuity.page"), ButtonWidget.Style.SECONDARY,
			() -> ConfirmLinkScreen.confirmLinkNow(this, Continuity.PAGE, true)).glyph(Glyph.ARROW));
		this.blocks.add(new Blocks.Buttons(buttons, false));
	}

	@Override
	public void tick() {
		super.tick();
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
		});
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

		String version = FabricLoader.getInstance().getModContainer(ImTweakin.MOD_ID)
			.map(container -> container.getMetadata().getVersion().getFriendlyString()).orElse("");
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
			this.scrollTarget = Math.max(0.0, this.scrollTarget - (top - widget.getY()));
		} else if (widget.getBottom() > bottom) {
			this.scrollTarget = Math.min(this.maxScroll(), this.scrollTarget + (widget.getBottom() - bottom));
		}
	}

	private int scrollbarX() {
		return this.panelX + this.panelW - 5;
	}

	private int thumbHeight() {
		int track = this.viewport.height() - 4;
		return Math.max(18, track * this.viewport.height() / Math.max(1, this.contentHeight));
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
	protected void extractMenuBackground(final GuiGraphicsExtractor graphics) {
		// A light dim instead of vanilla's dark menu texture: the blurred world or panorama stays visible around the window.
		// Fades in and out with the window.
		int alpha = Math.round(0x66 * Math.clamp(this.openAnim.value(), 0.0F, 1.0F));
		graphics.fill(0, 0, this.width, this.height, alpha << 24);
	}

	@Override
	public void extractRenderState(final GuiGraphicsExtractor graphics) {
		if (this.closing) {
			// Input is ignored while closing; just play the window out, then hand over to the parent screen.
			this.drawWindow(graphics);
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

		if (this.picker != null) {
			// Nothing under the colour picker reacts to the pointer while it's open.
			graphics.extractWithoutMouse(() -> this.drawWindow(graphics));
			this.picker.render(graphics, graphics.mouseX(), graphics.mouseY());
		} else {
			this.drawWindow(graphics);
		}
	}

	private void drawWindow(final GuiGraphicsExtractor graphics) {
		int mouseX = graphics.mouseX();
		int mouseY = graphics.mouseY();
		float open = this.openAnim.get();
		boolean scaling = open < 0.995F;
		if (scaling) {
			float s = 0.96F + 0.04F * open;
			float cx = this.panelX + this.panelW * 0.5F;
			float cy = this.panelY + this.panelH * 0.5F;
			graphics.pose().pushMatrix();
			graphics.pose().translate(cx, cy);
			graphics.pose().scale(s, s);
			graphics.pose().translate(-cx, -cy);
		}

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
		float slide = this.pageSlide.get();
		boolean sliding = Math.abs(slide) > 0.05F;
		graphics.enableScissor(view.left(), view.top(), view.right(), view.bottom());
		if (sliding) {
			graphics.pose().pushMatrix();
			graphics.pose().translate(slide, 0.0F);
		}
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
		if (sliding) {
			graphics.pose().popMatrix();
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
		}

		if (scaling) {
			graphics.pose().popMatrix();
		}
	}

	private void drawHeader(final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY) {
		int left = this.viewport.left() + (this.back != null && this.back.isVisible() ? 26 : PAD + 2);
		int right = this.panelX + this.panelW - 28;
		int y = this.panelY + 11;
		this.parentCrumb = null;
		if (this.page instanceof ModulePage(Module module, Object ignored)) {
			Component parentTitle = this.history.isEmpty() ? module.category().displayName() : this.titleOf(this.history.peek().page());
			int parentWidth = Math.min(this.font.width(parentTitle), (right - left) / 2);
			boolean hovered = Draw.inside(mouseX, mouseY, left - 2, y - 4, parentWidth + 4, 16) && !this.history.isEmpty();
			Draw.clipped(graphics, this.font, parentTitle, left, y, parentWidth, hovered ? Theme.TEXT : Theme.TEXT_MUTED);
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

		if (this.picker != null) {
			if (!this.picker.mouseClicked(event, doubleClick) || this.picker.done()) {
				this.picker = null;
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

		if (this.maxScroll() > 0 && Draw.inside(event.x(), event.y(), this.scrollbarX() - 2, this.viewport.top(), 6, this.viewport.height())) {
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

		if (this.picker != null) {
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

		if (this.picker != null) {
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

		if (this.picker != null) {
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

		if (this.picker != null) {
			if (event.isEscape()) {
				this.picker = null;
			} else {
				this.picker.keyPressed(event);
				if (this.picker.done()) {
					this.picker = null;
				}
			}

			return true;
		}

		GuiEventListener focused = this.getFocused();
		if (focused instanceof SliderWidget slider && slider.isTypingValue()) {
			return slider.keyPressed(event);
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

		return super.keyPressed(event);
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

		if (this.picker != null) {
			return this.picker.charTyped(event);
		}

		// The key press that started a search already typed its letter; don't let the same press type it twice.
		if (this.typedFirst != 0) {
			boolean duplicate = event.codepoint() == this.typedFirst && Util.getMillis() - this.typedFirstAt < 100L;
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
		this.picker = null;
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
