package dev.yotgun.imtweakin.client.gui;

import com.mojang.blaze3d.platform.InputConstants;
import dev.yotgun.imtweakin.client.config.ConfigManager;
import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.feature.WorldOverlays;
import dev.yotgun.imtweakin.client.feature.seedmap.SeedMaps;
import dev.yotgun.imtweakin.client.feature.seedmap.SeedMaps.Found;
import dev.yotgun.imtweakin.client.feature.seedmap.StructureKind;
import dev.yotgun.imtweakin.client.feature.survival.Waypoints;
import dev.yotgun.imtweakin.client.feature.survival.Waypoints.Waypoint;
import dev.yotgun.imtweakin.client.gui.ui.Anim;
import dev.yotgun.imtweakin.client.gui.ui.ButtonWidget;
import dev.yotgun.imtweakin.client.gui.ui.ChoiceWidget;
import dev.yotgun.imtweakin.client.gui.ui.Draw;
import dev.yotgun.imtweakin.client.gui.ui.Tooltips;
import dev.yotgun.imtweakin.client.gui.ui.Glyph;
import dev.yotgun.imtweakin.client.gui.ui.IconButton;
import dev.yotgun.imtweakin.client.gui.ui.MenuFade;
import dev.yotgun.imtweakin.client.gui.ui.SwitchWidget;
import dev.yotgun.imtweakin.client.gui.ui.TextField;
import dev.yotgun.imtweakin.client.gui.ui.Theme;
import dev.yotgun.imtweakin.client.gui.ui.UiWidget;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.OptionalLong;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.WorldOptions;
import org.jspecify.annotations.Nullable;

/**
 * #39 Seed Map: a built-in Chunkbase. The biomes, structures and slime chunks of any seed in the Overworld, the
 * Nether and the End, worked out with the game's own world generation, so it works offline and matches what
 * generates.
 *
 * <p>In singleplayer it shows the world's own seed (another seed can be typed in to look around). On servers and the
 * title screen it shows the seed typed in at the top, which the in-world slime chunk outline uses too. Drag to move,
 * scroll to zoom, click a structure for its coordinates, a waypoint or to copy them.
 */
public final class SeedMapScreen extends Screen {
	private static final int HEADER = 30;
	private static final int FOOTER = 20;
	private static final double MIN_BLOCKS_PER_PIXEL = 0.25;
	private static final double MAX_BLOCKS_PER_PIXEL = 32.0;
	private static final double ZOOM_STEP = 1.25;
	private static final int DRAG_THRESHOLD = 3;
	private static final int ROW_HEIGHT = 18;
	/** Keypad minus (SDL_SCANCODE_KP_MINUS); vanilla only names the keypad's plus. */
	private static final int KEYPAD_SUBTRACT = 86;
	private static final List<ResourceKey<Level>> DIMENSIONS = List.of(Level.OVERWORLD, Level.NETHER, Level.END);
	private static final int SLIME_FILL = 0x7838E05A;
	private static final int SLIME_EDGE = 0xD038E05A;
	private static final int GRID = 0x22FFFFFF;
	private static final int AXIS = 0x66FFFFFF;

	/** Where the map was left this session, so it reopens on the same spot. */
	private record View(long seed, ResourceKey<Level> dimension, double x, double z, double blocksPerPixel) {
	}

	private static @Nullable View lastView;
	/** In singleplayer: another seed typed in to look at, for this session. Empty means the world's own seed. */
	private static String exploreSeed = "";

	private final @Nullable Screen lastScreen;
	private ResourceKey<Level> dimension;
	private double centerX;
	private double centerZ;
	private double blocksPerPixel = 4.0;
	/** Where the zoom is easing to, and the point that stays under the pointer meanwhile. */
	private double targetBlocksPerPixel = 4.0;
	private double zoomAnchorX;
	private double zoomAnchorY;
	private double zoomAnchorBlockX;
	private double zoomAnchorBlockZ;
	private long lastZoomFrame = System.nanoTime();
	/** The seed and dimension the view was last placed for; a new one gets placed again. */
	private @Nullable String placedFor;

	private boolean dragging;
	/** The mouse button holding the map: any of them drags. */
	private int dragButton;
	private boolean dragMoved;
	private double dragMouseX;
	private double dragMouseY;
	private double dragCenterX;
	private double dragCenterZ;

	private int panelX;
	private int panelY;
	private int panelW;
	private int panelH;
	private int sidebarW;
	private int mapLeft;
	private int mapTop;
	private int mapRight;
	private int mapBottom;
	private ScreenRectangle sidebarView = ScreenRectangle.empty();
	private double sidebarScroll;
	private int sidebarContent;

	private @Nullable TextField seedField;
	private @Nullable TextField goToField;
	private long goToErrorUntil;
	private final List<UiWidget> sidebarRows = new ArrayList<>();
	/** How far down the sidebar's content each row sits, before scrolling. */
	private final List<Integer> sidebarOffsets = new ArrayList<>();
	private final List<SidebarTitle> sidebarTitles = new ArrayList<>();
	private @Nullable Set<StructureKind> sidebarKinds;
	private @Nullable ResourceKey<Level> sidebarDimension;
	private final EnumSet<StructureKind> shown = EnumSet.noneOf(StructureKind.class);
	private final int[] counts = new int[StructureKind.values().length];
	private @Nullable ResizeState resizeState;

	private record ResizeState(String seedValue, int seedCursor, int seedHighlight, boolean seedFocused,
		String goToValue, int goToCursor, int goToHighlight, boolean goToFocused, @Nullable Found selected) {
	}

	private SeedMaps.@Nullable Content content;
	private final List<Marker> markers = new ArrayList<>();
	private @Nullable Marker hovered;
	private @Nullable Found selected;
	private @Nullable ButtonWidget waypointButton;
	private @Nullable ButtonWidget copyButton;
	private long copiedUntil;
	private boolean waypointAdded;
	private final Anim popup = new Anim(18.0F);

	private record Marker(Found found, int x, int y, boolean icon) {
	}

	private record SidebarTitle(Component text, int offset) {
	}

	public SeedMapScreen(final @Nullable Screen lastScreen) {
		super(Component.translatable("imtweakin.gui.seed_map"));
		this.lastScreen = lastScreen;
		LocalPlayer player = this.minecraft.player;
		ResourceKey<Level> here = player != null ? player.level().dimension() : Level.OVERWORLD;
		this.dimension = DIMENSIONS.contains(here) ? here : Level.OVERWORLD;
		for (StructureKind kind : StructureKind.values()) {
			if (!hiddenKinds().contains(kind.id())) {
				this.shown.add(kind);
			}
		}
	}

	private static List<String> hiddenKinds() {
		String text = Modules.SEED_MAP_HIDDEN.get();
		return text.isBlank() ? List.of() : List.of(text.split(","));
	}

	private void saveShownKinds() {
		List<String> hidden = new ArrayList<>();
		for (StructureKind kind : StructureKind.values()) {
			if (!this.shown.contains(kind)) {
				hidden.add(kind.id());
			}
		}

		Modules.SEED_MAP_HIDDEN.set(String.join(",", hidden));
	}

	// ---- Layout ----

	@Override
	protected void repositionElements() {
		if (this.seedField != null && this.goToField != null) {
			this.resizeState = new ResizeState(
				this.seedField.getValue(), this.seedField.getCursorPosition(), this.seedField.highlightPos(), this.getFocused() == this.seedField,
				this.goToField.getValue(), this.goToField.getCursorPosition(), this.goToField.highlightPos(), this.getFocused() == this.goToField,
				this.selected
			);
		}
		super.repositionElements();
		if (this.resizeState != null && this.seedField != null && this.goToField != null) {
			ResizeState state = this.resizeState;
			this.resizeState = null;
			this.seedField.setValue(state.seedValue());
			this.seedField.restoreCursor(state.seedCursor(), state.seedHighlight());
			this.goToField.setValue(state.goToValue());
			this.goToField.restoreCursor(state.goToCursor(), state.goToHighlight());
			this.selected = state.selected();
			if (this.selected != null) {
				this.popup.set(1.0F);
			}
			if (state.seedFocused()) {
				this.setFocused(this.seedField);
			} else if (state.goToFocused()) {
				this.setFocused(this.goToField);
			}
		}
	}

	@Override
	protected void setInitialFocus() {
		if (this.resizeState != null) {
			return;
		}
		super.setInitialFocus();
	}

	@Override
	protected void init() {
		this.panelW = Math.min(this.width - 12, 920);
		this.panelH = Math.min(this.height - 12, 560);
		this.panelX = (this.width - this.panelW) / 2;
		this.panelY = (this.height - this.panelH) / 2;
		this.sidebarW = this.panelW >= 520 ? 140 : 124;
		int contentX = this.panelX + this.sidebarW;
		this.mapLeft = contentX + 6;
		boolean twoRows = this.width < 460;
		this.mapTop = this.panelY + HEADER + (twoRows ? 20 : 0);
		this.mapRight = this.panelX + this.panelW - 6;
		this.mapBottom = this.panelY + this.panelH - FOOTER;
		this.sidebarView = new ScreenRectangle(this.panelX, this.panelY + 26, this.sidebarW, this.panelH - 30);
		this.sidebarKinds = null;
		this.sidebarDimension = null;
		this.sidebarRows.clear();

		int right = this.panelX + this.panelW - 6;
		IconButton close = new IconButton(Glyph.CLOSE, Component.translatable("imtweakin.gui.close"), 16, this::onClose);
		close.setPosition(right - 16, this.panelY + 7);
		this.addRenderableWidget(close);

		// Header: dimension, seed, go to. Narrow windows get narrower fields.
		int space = Math.max(48, close.getX() - 8 - this.mapLeft);
		int dimensionWidth = twoRows ? Math.min(180, space) : Math.clamp(space * 2 / 5, Math.min(96, space), 180);
		int fieldX = twoRows ? this.mapLeft : this.mapLeft + dimensionWidth + 6;
		int fieldY = this.panelY + (twoRows ? 27 : 7);
		int fieldWidth = Math.max(24, Math.min(150, ((twoRows ? right : close.getX() - 8) - fieldX - 6) / 2));
		ChoiceWidget<ResourceKey<Level>> dimensions = new ChoiceWidget<>(Component.translatable("imtweakin.seed_map.dimension"), DIMENSIONS,
			() -> this.dimension, this::switchDimension, SeedMapScreen::dimensionName, dimensionWidth);
		dimensions.setPosition(this.mapLeft, this.panelY + 8);
		this.addRenderableWidget(dimensions);

		TextField seed = new TextField(Component.translatable("imtweakin.seed_map.seed"), 32)
			.glyph(Glyph.TARGET)
			.hint(Component.translatable("imtweakin.seed_map.seed.hint"));
		seed.place(fieldX, fieldY, fieldWidth, TextField.HEIGHT);
		IntegratedServer server = this.minecraft.getSingleplayerServer();
		if (server != null) {
			seed.setValue(exploreSeed.isEmpty() ? Long.toString(worldSeed(server)) : exploreSeed);
			seed.setResponder(text -> exploreSeed = parse(text).orElse(worldSeed(server)) == worldSeed(server) ? "" : text.trim());
		} else {
			seed.setValue(Modules.SEED_MAP_SEED.get());
			seed.setResponder(Modules.SEED_MAP_SEED::set);
		}

		// A long seed in a narrow box: show where it starts, not where it ends.
		seed.moveCursorToStart(false);
		this.seedField = this.addRenderableWidget(seed);

		TextField goTo = new TextField(Component.translatable("imtweakin.seed_map.go_to"), 40)
			.glyph(Glyph.PIN)
			.hint(Component.translatable("imtweakin.seed_map.go_to.hint"));
		goTo.place(fieldX + fieldWidth + 6, fieldY, fieldWidth, TextField.HEIGHT);
		this.goToField = this.addRenderableWidget(goTo);

		// Map controls, bottom right inside the map (2x2 on very short viewports so they stay inside the map).
		int buttonX = this.mapRight - 20;
		int buttonY = this.mapBottom - 20;
		boolean compactControls = this.mapBottom - this.mapTop < 84;
		this.addRenderableWidget(this.mapButton(Glyph.MINUS, "imtweakin.seed_map.zoom_out", buttonX, buttonY, () -> this.zoomBy(1.0 / ZOOM_STEP / ZOOM_STEP, null)));
		this.addRenderableWidget(this.mapButton(Glyph.PLUS, "imtweakin.seed_map.zoom_in", buttonX, buttonY - 18, () -> this.zoomBy(ZOOM_STEP * ZOOM_STEP, null)));
		IconButton spawn = this.mapButton(Glyph.HOUSE, "imtweakin.seed_map.spawn",
			compactControls ? buttonX - 20 : buttonX, compactControls ? buttonY : buttonY - 42, this::centerOnSpawn);
		this.addRenderableWidget(spawn);
		IconButton me = this.mapButton(Glyph.TARGET, "imtweakin.seed_map.center",
			compactControls ? buttonX - 20 : buttonX, compactControls ? buttonY - 18 : buttonY - 60, this::centerOnPlayer);
		this.addRenderableWidget(me);

		if (this.resizeState == null) {
			this.selected = null;
		}
		this.waypointButton = null;
		this.copyButton = null;
		EntryPoints.dismissHint();
		if (this.resizeState == null && server == null && Modules.SEED_MAP_SEED.get().isBlank()) {
			this.setInitialFocus(seed);
		}
	}

	private IconButton mapButton(final Glyph glyph, final String name, final int x, final int y, final Runnable action) {
		// On top of the map's colours the buttons need a solid backing to stay visible.
		IconButton button = new IconButton(glyph, Component.translatable(name), 16, action).backed();
		button.setPosition(x, y);
		return button;
	}

	private static Component dimensionName(final ResourceKey<Level> dimension) {
		return Component.translatable("imtweakin.seed_map.dimension." + dimension.identifier().getPath());
	}

	private static long worldSeed(final IntegratedServer server) {
		return server.getWorldGenSettings().options().seed();
	}

	private static OptionalLong parse(final String text) {
		String trimmed = text.trim();
		return trimmed.isEmpty() ? OptionalLong.empty() : WorldOptions.parseSeed(trimmed);
	}

	/** The seed the map shows, and the server whose world it is (if it's the world's own seed). */
	private record Source(@Nullable IntegratedServer server, long seed) {
		String id(final ResourceKey<Level> dimension) {
			return (this.server != null ? "world:" : "seed:") + this.seed + "/" + dimension.identifier();
		}
	}

	/** In singleplayer, whether the map shows a typed-in seed rather than this world's; its structures aren't in this world. */
	private boolean otherSeed() {
		Source source = this.source();
		return this.minecraft.getSingleplayerServer() != null && source != null && source.server() == null;
	}

	private @Nullable Source source() {
		IntegratedServer server = this.minecraft.getSingleplayerServer();
		String text = this.seedField != null ? this.seedField.getValue() : "";
		if (server != null) {
			long world = worldSeed(server);
			OptionalLong typed = parse(text);
			return typed.isEmpty() || typed.getAsLong() == world ? new Source(server, world) : new Source(null, typed.getAsLong());
		}

		OptionalLong typed = parse(text);
		return typed.isPresent() ? new Source(null, typed.getAsLong()) : null;
	}

	// ---- Moving around ----

	private void switchDimension(final ResourceKey<Level> target) {
		if (target == this.dimension) {
			return;
		}

		this.settleZoom();
		// The Nether is 8 times smaller: keep looking at the same place, like a portal would.
		if (this.dimension == Level.OVERWORLD && target == Level.NETHER) {
			this.centerX /= 8.0;
			this.centerZ /= 8.0;
		} else if (this.dimension == Level.NETHER && target == Level.OVERWORLD) {
			this.centerX *= 8.0;
			this.centerZ *= 8.0;
		}

		this.dimension = target;
		this.selected = null;
		Source source = this.source();
		this.placedFor = source == null ? null : source.id(target);
		if (target == Level.END && !this.playerHere()) {
			this.centerX = 0.0;
			this.centerZ = 0.0;
		}
	}

	private boolean playerHere() {
		return this.minecraft.player != null && this.minecraft.player.level().dimension() == this.dimension;
	}

	private void centerOnPlayer() {
		this.settleZoom();
		LocalPlayer player = this.minecraft.player;
		if (player != null && this.playerHere()) {
			this.centerX = player.getX();
			this.centerZ = player.getZ();
		} else if (player != null && this.dimension == Level.NETHER && player.level().dimension() == Level.OVERWORLD) {
			this.centerX = player.getX() / 8.0;
			this.centerZ = player.getZ() / 8.0;
		} else if (player != null && this.dimension == Level.OVERWORLD && player.level().dimension() == Level.NETHER) {
			this.centerX = player.getX() * 8.0;
			this.centerZ = player.getZ() * 8.0;
		}
	}

	private void centerOnSpawn() {
		this.settleZoom();
		BlockPos spawn = this.content != null ? this.content.spawn() : null;
		if (spawn != null) {
			this.centerX = spawn.getX() + 0.5;
			this.centerZ = spawn.getZ() + 0.5;
		} else {
			this.centerX = 0.0;
			this.centerZ = 0.0;
		}
	}

	/** Places the view for a newly shown seed or dimension: where it was left, else on the player, else on spawn. */
	private void placeView(final Source source, final SeedMaps.Content shown) {
		String id = source.id(this.dimension);
		if (id.equals(this.placedFor)) {
			return;
		}

		this.placedFor = id;
		this.selected = null;
		this.settleZoom();
		View view = lastView;
		if (view != null && view.seed() == source.seed() && view.dimension() == this.dimension) {
			this.centerX = view.x();
			this.centerZ = view.z();
			this.blocksPerPixel = view.blocksPerPixel();
			this.targetBlocksPerPixel = this.blocksPerPixel;
		} else if (this.playerHere()) {
			this.centerOnPlayer();
		} else if (shown.spawn() != null) {
			this.centerOnSpawn();
		}
	}

	/** Zooms by {@code factor} (more than 1 is closer), keeping the point under the pointer where it is. */
	private void zoomBy(final double factor, final double @Nullable [] anchor) {
		this.zoomAnchorX = anchor != null ? anchor[0] : this.mapCenterX();
		this.zoomAnchorY = anchor != null ? anchor[1] : this.mapCenterY();
		this.zoomAnchorBlockX = this.blockX(this.zoomAnchorX);
		this.zoomAnchorBlockZ = this.blockZ(this.zoomAnchorY);
		this.targetBlocksPerPixel = Math.clamp(this.targetBlocksPerPixel / factor, MIN_BLOCKS_PER_PIXEL, MAX_BLOCKS_PER_PIXEL);
		if (!Theme.animations()) {
			this.blocksPerPixel = this.targetBlocksPerPixel;
			this.keepZoomAnchor();
		}
	}

	/** Eases the zoom towards where scrolling asked for (evenly in scale, so every notch feels the same). */
	private void animateZoom() {
		long now = System.nanoTime();
		double seconds = Math.min(Math.max(0L, now - this.lastZoomFrame) / 1_000_000_000.0, 0.1);
		this.lastZoomFrame = now;
		if (this.blocksPerPixel == this.targetBlocksPerPixel) {
			return;
		}
		if (!Theme.animations()) {
			this.blocksPerPixel = this.targetBlocksPerPixel;
			this.keepZoomAnchor();
			return;
		}

		double current = Math.log(this.blocksPerPixel);
		double target = Math.log(this.targetBlocksPerPixel);
		double next = Math.exp(current + (target - current) * (1.0 - Math.exp(-16.0 * seconds)));
		this.blocksPerPixel = Math.abs(next - this.targetBlocksPerPixel) < this.targetBlocksPerPixel * 0.002 ? this.targetBlocksPerPixel : next;
		this.keepZoomAnchor();
	}

	private void keepZoomAnchor() {
		this.centerX = this.zoomAnchorBlockX - (this.zoomAnchorX - this.mapCenterX()) * this.blocksPerPixel;
		this.centerZ = this.zoomAnchorBlockZ - (this.zoomAnchorY - this.mapCenterY()) * this.blocksPerPixel;
	}

	/** Ends a zoom still easing in, e.g. before the map is moved some other way. */
	private void settleZoom() {
		this.targetBlocksPerPixel = this.blocksPerPixel;
	}

	public static void clearSession() {
		lastView = null;
		exploreSeed = "";
	}

	private void clampCenter() {
		this.centerX = MapCoordinates.clamp(this.centerX);
		this.centerZ = MapCoordinates.clamp(this.centerZ);
	}

	private void goTo() {
		if (this.goToField == null) {
			return;
		}

		double[] point = MapCoordinates.parse(this.goToField.getValue());
		if (point != null) {
			this.settleZoom();
			this.centerX = point[0];
			this.centerZ = point[1];
			this.selected = null;
			this.setFocused(null);
			return;
		}
		this.goToErrorUntil = Util.getMillis() + 1200L;
	}

	// ---- Coordinates ----

	private double mapCenterX() {
		return (this.mapLeft + this.mapRight) / 2.0;
	}

	private double mapCenterY() {
		return (this.mapTop + this.mapBottom) / 2.0;
	}

	private double blockX(final double screenX) {
		return this.centerX + (screenX - this.mapCenterX()) * this.blocksPerPixel;
	}

	private double blockZ(final double screenY) {
		return this.centerZ + (screenY - this.mapCenterY()) * this.blocksPerPixel;
	}

	private int screenX(final double blockX) {
		return (int) Math.floor(this.mapCenterX() + (blockX - this.centerX) / this.blocksPerPixel);
	}

	private int screenY(final double blockZ) {
		return (int) Math.floor(this.mapCenterY() + (blockZ - this.centerZ) / this.blocksPerPixel);
	}

	private boolean inMap(final double x, final double y) {
		return x >= this.mapLeft && x < this.mapRight && y >= this.mapTop && y < this.mapBottom;
	}

	// ---- Drawing ----

	@Override
	protected void extractMenuBackground(final GuiGraphicsExtractor graphics) {
		graphics.fill(0, 0, this.width, this.height, 0x66000000);
	}

	@Override
	public void extractRenderState(final GuiGraphicsExtractor graphics) {
		int mouseX = graphics.mouseX();
		int mouseY = graphics.mouseY();
		Source source = this.source();
		SeedMaps.Content shownContent = source == null ? null : SeedMaps.get(source.server(), source.seed(), this.dimension);
		this.content = shownContent;
		if (source != null && shownContent != null) {
			this.placeView(source, shownContent);
		}

		this.animateZoom();
		this.clampCenter();
		this.updateSidebar(shownContent);

		Draw.round(graphics, this.panelX - 1, this.panelY + 1, this.panelW + 2, this.panelH + 2, 0x40000000, 4);
		Draw.round(graphics, this.panelX, this.panelY, this.panelW, this.panelH, Theme.PANEL, 4);
		Draw.round(graphics, this.panelX, this.panelY, this.sidebarW + 4, this.panelH, Theme.SIDEBAR, 4);
		graphics.fill(this.panelX + this.sidebarW, this.panelY, this.panelX + this.sidebarW + 4, this.panelY + this.panelH, Theme.PANEL);
		Draw.outline(graphics, this.panelX, this.panelY, this.panelW, this.panelH, Theme.HAIRLINE, 4);
		Glyph.logo(graphics, this.panelX + 9, this.panelY + 9, Theme.TEXT_MUTED, Theme.accent());
		Draw.clipped(graphics, this.font, this.title, this.panelX + 25, this.panelY + 10, this.sidebarW - 30, Theme.TEXT);

		Draw.round(graphics, this.mapLeft, this.mapTop, this.mapRight - this.mapLeft, this.mapBottom - this.mapTop, Theme.FIELD, 3);
		boolean overUi = this.overWidget(mouseX, mouseY) || this.overPopup(mouseX, mouseY);
		this.markers.clear();
		this.hovered = null;
		if (shownContent != null) {
			this.drawMap(graphics, shownContent, mouseX, mouseY, overUi);
		} else {
			Component message = source == null ? Component.translatable("imtweakin.seed_map.enter_seed")
				: SeedMaps.status() == SeedMaps.Status.FAILED ? Component.translatable("imtweakin.seed_map.failed")
				: Component.translatable("imtweakin.seed_map.loading");
			Draw.centered(graphics, this.font, message, (int) this.mapCenterX(), (int) this.mapCenterY() - 4, Theme.TEXT_MUTED);
		}

		this.drawSidebar(graphics, mouseX, mouseY);
		this.drawFooter(graphics, shownContent, mouseX, mouseY, overUi);
		this.updatePopupButtons();
		super.extractRenderState(graphics);
		if (shownContent != null && this.selected != null) {
			this.drawPopup(graphics, this.selected);
		}
		if (this.goToField != null && Util.getMillis() < this.goToErrorUntil) {
			Draw.outline(graphics, this.goToField.fieldX(), this.goToField.fieldY(), this.goToField.fieldWidth(), TextField.HEIGHT, Theme.DANGER, 2);
		}

		// A long seed doesn't fit the header box; show all of it on hover.
		if (this.seedField != null && !this.seedField.isFocused()) {
			String seed = this.seedField.getValue().trim();
			boolean cut = this.font.width(seed) > this.seedField.getInnerWidth();
			Tooltips.offer(graphics, this.seedField, cut && this.seedField.isMouseOver(mouseX, mouseY), Component.literal(seed));
		}
	}

	private boolean overWidget(final int mouseX, final int mouseY) {
		for (var child : this.children()) {
			if (child instanceof AbstractWidget widget && widget.isVisible() && widget.isMouseOver(mouseX, mouseY) && !this.sidebarRows.contains(widget)) {
				return true;
			}
		}

		return false;
	}

	private void drawMap(final GuiGraphicsExtractor graphics, final SeedMaps.Content shownContent, final int mouseX, final int mouseY, final boolean overUi) {
		graphics.enableScissor(this.mapLeft + 1, this.mapTop + 1, this.mapRight - 1, this.mapBottom - 1);
		if (Modules.SEED_MAP_BIOMES.get()) {
			shownContent.drawBiomes(graphics, this.mapLeft, this.mapTop, this.mapRight, this.mapBottom, this.centerX, this.centerZ, this.blocksPerPixel);
		}

		int minX = (int) Math.floor(this.blockX(this.mapLeft));
		int minZ = (int) Math.floor(this.blockZ(this.mapTop));
		int maxX = (int) Math.ceil(this.blockX(this.mapRight));
		int maxZ = (int) Math.ceil(this.blockZ(this.mapBottom));
		this.drawSlimeChunks(graphics, shownContent, minX, minZ, maxX, maxZ);
		this.drawGrid(graphics, minX, minZ, maxX, maxZ);
		this.drawWaypoints(graphics);
		this.drawSpawn(graphics, shownContent);

		// Structures: gather this frame's markers, then draw dots under icons.
		java.util.Arrays.fill(this.counts, 0);
		shownContent.forEachStructure(minX, minZ, maxX, maxZ, this.blocksPerPixel, this.shown, found -> {
			this.counts[found.kind().ordinal()]++;
			boolean icon = this.blocksPerPixel <= found.kind().maxBlocksPerPixel();
			this.markers.add(new Marker(found, this.screenX(found.pos().getX() + 0.5), this.screenY(found.pos().getZ() + 0.5), icon));
		});
		if (!overUi && this.inMap(mouseX, mouseY) && !this.dragMoved) {
			this.hovered = this.markerAt(mouseX, mouseY);
		}

		int iconScale = this.iconScale();
		for (Marker marker : this.markers) {
			if (!marker.icon()) {
				this.drawDot(graphics, marker);
			}
		}

		for (Marker marker : this.markers) {
			if (marker.icon()) {
				this.drawIcon(graphics, marker, iconScale);
			}
		}

		this.drawPlayer(graphics);
		graphics.disableScissor();

		this.drawScale(graphics);
		int badgeY = this.mapTop + 6;
		if (!shownContent.isOwnWorld()) {
			badgeY = this.drawEstimateBadge(graphics, mouseX, mouseY, badgeY);
		}
		if (!shownContent.idle()) {
			this.drawGenerating(graphics, badgeY);
		}
	}

	/** Item icons are 16 pixels; this keeps each of their pixels a whole number of screen pixels at any GUI scale. */
	private int iconScale() {
		return Math.max(1, Math.round(this.minecraft.getWindow().getGuiScale() * 0.75F));
	}

	private int iconSize(final int iconScale) {
		return Math.max(8, 16 * iconScale / this.minecraft.getWindow().getGuiScale());
	}

	private @Nullable Marker markerAt(final int mouseX, final int mouseY) {
		int iconRadius = this.iconSize(this.iconScale()) / 2 + 2;
		Marker best = null;
		int bestDistance = Integer.MAX_VALUE;
		for (Marker marker : this.markers) {
			int radius = marker.icon() ? iconRadius : 4;
			int dx = marker.x() - mouseX;
			int dy = marker.y() - mouseY;
			int distance = dx * dx + dy * dy;
			if (Math.abs(dx) <= radius && Math.abs(dy) <= radius && distance < bestDistance) {
				best = marker;
				bestDistance = distance;
			}
		}

		return best;
	}

	private boolean isSelected(final Marker marker) {
		return this.selected != null && this.selected.pos().equals(marker.found().pos()) && this.selected.kind() == marker.found().kind();
	}

	private void drawDot(final GuiGraphicsExtractor graphics, final Marker marker) {
		boolean hot = marker == this.hovered || this.isSelected(marker);
		int size = hot ? 7 : 5;
		Draw.round(graphics, marker.x() - size / 2 - 1, marker.y() - size / 2 - 1, size + 2, size + 2, 0xE0000000, 2);
		Draw.round(graphics, marker.x() - size / 2, marker.y() - size / 2, size, size, 0xFF000000 | marker.found().kind().color(), 1);
	}

	private void drawIcon(final GuiGraphicsExtractor graphics, final Marker marker, final int iconScale) {
		boolean hot = marker == this.hovered || this.isSelected(marker);
		int size = this.iconSize(iconScale);
		int x = marker.x() - size / 2;
		int y = marker.y() - size / 2;
		Draw.round(graphics, x - 2, y - 2, size + 4, size + 4, hot ? Theme.accent() : 0xD0101114, 3);
		if (hot) {
			Draw.round(graphics, x - 1, y - 1, size + 2, size + 2, 0xF0101114, 2);
		}

		float scale = (float) iconScale / this.minecraft.getWindow().getGuiScale();
		graphics.pose().pushMatrix();
		graphics.pose().translate(x, y);
		graphics.pose().scale(scale, scale);
		marker.found().kind().icon().drawFlat(graphics, 0, 0);
		graphics.pose().popMatrix();
	}

	private void drawSlimeChunks(final GuiGraphicsExtractor graphics, final SeedMaps.Content shownContent, final int minX, final int minZ, final int maxX, final int maxZ) {
		double chunkPixels = 16.0 / this.blocksPerPixel;
		if (!Modules.SEED_MAP_SLIME_LAYER.get() || this.dimension != Level.OVERWORLD || chunkPixels < 3.0) {
			return;
		}

		long seed = shownContent.seed();
		for (int chunkX = Math.floorDiv(minX, 16); chunkX <= Math.floorDiv(maxX, 16); chunkX++) {
			int x0 = this.screenX(chunkX * 16.0);
			int x1 = this.screenX(chunkX * 16.0 + 16.0);
			for (int chunkZ = Math.floorDiv(minZ, 16); chunkZ <= Math.floorDiv(maxZ, 16); chunkZ++) {
				if (WorldOverlays.isSlimeChunk(seed, chunkX, chunkZ)) {
					int y0 = this.screenY(chunkZ * 16.0);
					int y1 = this.screenY(chunkZ * 16.0 + 16.0);
					graphics.fill(x0, y0, x1, y1, SLIME_FILL);
					if (chunkPixels >= 8.0) {
						graphics.outline(x0, y0, x1 - x0, y1 - y0, SLIME_EDGE);
					}
				}
			}
		}
	}

	private void drawGrid(final GuiGraphicsExtractor graphics, final int minX, final int minZ, final int maxX, final int maxZ) {
		if (!Modules.SEED_MAP_GRID.get()) {
			return;
		}

		// Chunks when they're big enough to tell apart, otherwise regions of 512 blocks.
		int cell = 16.0 / this.blocksPerPixel >= 6.0 ? 16 : 512.0 / this.blocksPerPixel >= 12.0 ? 512 : 0;
		if (cell > 0) {
			for (int line = Math.floorDiv(minX, cell); line <= Math.floorDiv(maxX, cell) + 1; line++) {
				int x = this.screenX(line * (double) cell);
				graphics.fill(x, this.mapTop, x + 1, this.mapBottom, line == 0 ? AXIS : GRID);
			}

			for (int line = Math.floorDiv(minZ, cell); line <= Math.floorDiv(maxZ, cell) + 1; line++) {
				int y = this.screenY(line * (double) cell);
				graphics.fill(this.mapLeft, y, this.mapRight, y + 1, line == 0 ? AXIS : GRID);
			}
		}
	}

	private void drawWaypoints(final GuiGraphicsExtractor graphics) {
		if (!Modules.SEED_MAP_WAYPOINTS.get() || this.minecraft.level == null || this.otherSeed()) {
			return;
		}

		String dimensionId = this.dimension.identifier().toString();
		for (Waypoint waypoint : Waypoints.list(this.minecraft)) {
			if (!waypoint.visible || !waypoint.dimension.equals(dimensionId)) {
				continue;
			}

			int x = this.screenX(waypoint.x + 0.5);
			int y = this.screenY(waypoint.z + 0.5);
			Draw.round(graphics, x - 4, y - 4, 9, 9, 0xE0000000, 2);
			Draw.round(graphics, x - 3, y - 3, 7, 7, 0xFF000000 | waypoint.color, 2);
		}
	}

	private void drawSpawn(final GuiGraphicsExtractor graphics, final SeedMaps.Content shownContent) {
		BlockPos spawn = shownContent.spawn();
		if (spawn == null) {
			return;
		}

		int x = this.screenX(spawn.getX() + 0.5);
		int y = this.screenY(spawn.getZ() + 0.5);
		Draw.round(graphics, x - 6, y - 6, 13, 13, 0xE0101114, 3);
		Glyph.HOUSE.drawCentered(graphics, x - 6, y - 6, 13, 13, shownContent.exactSpawn() ? Theme.TEXT : Theme.WARNING);
	}

	private void drawPlayer(final GuiGraphicsExtractor graphics) {
		LocalPlayer player = this.minecraft.player;
		if (player == null || !this.playerHere() || this.otherSeed()) {
			return;
		}

		int x = this.screenX(player.getX());
		int y = this.screenY(player.getZ());
		Draw.round(graphics, x - 7, y - 7, 15, 15, Theme.accent(), 4);
		Draw.round(graphics, x - 6, y - 6, 13, 13, 0xF0101114, 4);
		graphics.pose().pushMatrix();
		graphics.pose().translate(x + 0.5F, y + 0.5F);
		// Yaw 0 faces south (down on the map); the arrow is drawn pointing north.
		graphics.pose().rotate((float) Math.toRadians(player.getYRot() + 180.0F));
		Glyph.ARROW.draw(graphics, -4, -4, Theme.TEXT);
		graphics.pose().popMatrix();
	}

	/** A scale bar with a round number of blocks, bottom left. */
	private void drawScale(final GuiGraphicsExtractor graphics) {
		double target = 70.0 * this.blocksPerPixel;
		double magnitude = Math.pow(10.0, Math.floor(Math.log10(target)));
		double blocks = magnitude;
		for (double step : new double[] {1.0, 2.0, 5.0, 10.0}) {
			if (magnitude * step <= target) {
				blocks = magnitude * step;
			}
		}

		int length = (int) Math.round(blocks / this.blocksPerPixel);
		int x = this.mapLeft + 8;
		int y = this.mapBottom - 10;
		Component label = Component.translatable("imtweakin.seed_map.scale", formatBlocks(blocks));
		int chipW = Math.max(length, this.font.width(label)) + 10;
		Draw.round(graphics, x - 4, y - 13, chipW, 19, Theme.fade(Theme.PANEL, 0.85F), 3);
		Draw.text(graphics, this.font, label, x, y - 10, Theme.TEXT_MUTED);
		graphics.fill(x, y + 1, x + length, y + 2, Theme.TEXT);
		graphics.fill(x, y - 1, x + 1, y + 2, Theme.TEXT);
		graphics.fill(x + length - 1, y - 1, x + length, y + 2, Theme.TEXT);
	}

	private static String formatBlocks(final double blocks) {
		return blocks >= 1.0 ? String.format(Locale.ROOT, "%,d", Math.round(blocks)) : String.format(Locale.ROOT, "%.1f", blocks);
	}

	private int drawEstimateBadge(final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY, final int y) {
		Component label = Component.translatable("imtweakin.seed_map.estimate");
		int width = Math.min(this.mapRight - this.mapLeft - 12, this.font.width(label) + 14);
		int x = this.mapLeft + 6;
		Draw.round(graphics, x, y, width, 16, Theme.fade(Theme.PANEL, 0.9F), 3);
		Draw.outline(graphics, x, y, width, 16, Theme.fade(Theme.WARNING, 0.45F), 3);
		Draw.clipped(graphics, this.font, label, x + 7, y + 4, width - 14, Theme.WARNING);
		boolean hovered = Draw.inside(mouseX, mouseY, x, y, width, 16);
		Tooltips.offer(graphics, "seed_map_estimate", hovered, Component.translatable("imtweakin.seed_map.estimate.desc"));
		return y + 20;
	}

	private void drawGenerating(final GuiGraphicsExtractor graphics, final int y) {
		Component label = Component.translatable("imtweakin.seed_map.generating");
		int dots = (int) (Util.getMillis() / 300L % 4L);
		int width = this.font.width(label) + 22;
		int x = this.mapLeft + 6;
		Draw.round(graphics, x, y, width, 16, Theme.fade(Theme.PANEL, 0.9F), 3);
		Draw.text(graphics, this.font, label, x + 6, y + 4, Theme.TEXT_MUTED);
		for (int i = 0; i < 3; i++) {
			graphics.fill(x + width - 13 + i * 3, y + 10, x + width - 12 + i * 3, y + 11, i < dots ? Theme.accent() : Theme.TEXT_DISABLED);
		}
	}

	// ---- The card of a selected structure ----

	private ScreenRectangle popupRect(final Found found) {
		int width = Math.min(164, this.mapRight - this.mapLeft - 8);
		int height = Math.min(70, this.mapBottom - this.mapTop - 8);
		int x = Math.clamp(this.screenX(found.pos().getX() + 0.5) - width / 2, this.mapLeft + 4, Math.max(this.mapLeft + 4, this.mapRight - 4 - width));
		int markerY = this.screenY(found.pos().getZ() + 0.5);
		int y = markerY - 16 - height;
		if (y < this.mapTop + 4) {
			y = markerY + 16;
		}

		return new ScreenRectangle(x, Math.clamp(y, this.mapTop + 4, Math.max(this.mapTop + 4, this.mapBottom - 4 - height)), width, height);
	}

	private boolean overPopup(final double mouseX, final double mouseY) {
		return this.selected != null && this.popupRect(this.selected).containsPoint((int) mouseX, (int) mouseY);
	}

	private void drawPopup(final GuiGraphicsExtractor graphics, final Found found) {
		ScreenRectangle rect = this.popupRect(found);
		float shown = this.popup.get();
		int x = rect.left();
		int y = rect.top() + Math.round((1.0F - shown) * 4.0F);
		graphics.nextStratum();
		try (var fade = new MenuFade(shown)) {
			Draw.round(graphics, x - 1, y + 1, rect.width() + 2, rect.height() + 2, 0x60000000, 4);
			Draw.round(graphics, x, y, rect.width(), rect.height(), Theme.PANEL, 4);
			Draw.outline(graphics, x, y, rect.width(), rect.height(), Theme.HAIRLINE, 4);
			found.kind().icon().drawFlat(graphics, x + 8, y + 8);
			int textW = Math.max(12, rect.width() - 38);
			Draw.clipped(graphics, this.font, found.name(), x + 30, y + 7, textW, Theme.TEXT);
			BlockPos pos = found.pos();
			Draw.clipped(graphics, this.font, Component.translatable("imtweakin.seed_map.coordinates", pos.getX(), pos.getZ()), x + 30, y + 18, textW, Theme.TEXT_MUTED);
			LocalPlayer player = this.minecraft.player;
			if (rect.height() >= 62 && player != null && this.playerHere() && !this.otherSeed()) {
				int distance = (int) Math.round(Math.sqrt(Mth.square(player.getX() - pos.getX()) + Mth.square(player.getZ() - pos.getZ())));
				Draw.clipped(graphics, this.font, Component.translatable("imtweakin.seed_map.distance", formatBlocks(distance)), x + 30, y + 29, textW, Theme.TEXT_DISABLED);
			}
			if (this.waypointButton != null) {
				this.waypointButton.extractRenderState(graphics);
			}
			if (this.copyButton != null) {
				this.copyButton.extractRenderState(graphics);
			}
		}
	}

	private void select(final @Nullable Found found) {
		if (found == null || this.selected == null || !found.pos().equals(this.selected.pos()) || found.kind() != this.selected.kind()) {
			this.popup.set(0.0F);
			this.popup.target(1.0F);
			this.waypointAdded = false;
			this.copiedUntil = 0L;
		}

		this.selected = found;
	}

	/** Shows the card's two buttons while a structure is selected, and keeps them under it. */
	private void updatePopupButtons() {
		if (this.selected == null || this.content == null) {
			if (this.waypointButton != null) {
				this.removeWidget(this.waypointButton);
				this.removeWidget(this.copyButton);
				this.waypointButton = null;
				this.copyButton = null;
			}

			return;
		}

		if (this.waypointButton == null) {
			this.waypointButton = new ButtonWidget(Component.translatable("imtweakin.seed_map.add_waypoint"), ButtonWidget.Style.PRIMARY, this::addWaypoint)
				.glyph(Glyph.PLUS)
				.activeWhen(() -> this.minecraft.level != null && !this.waypointAdded && !this.otherSeed());
			this.waypointButton.setDescription(() -> this.minecraft.level == null ? Component.translatable("imtweakin.seed_map.add_waypoint.no_world")
				: this.otherSeed() ? Component.translatable("imtweakin.seed_map.add_waypoint.other_seed") : null);
			this.copyButton = new ButtonWidget(Component.translatable("imtweakin.seed_map.copy"), ButtonWidget.Style.SECONDARY, this::copyCoordinates)
				.glyph(Glyph.COPY);
			this.waypointButton.setHeight(16);
			this.copyButton.setHeight(16);
			// Added as non-renderable widgets so drawPopup renders them on the popup's stratum inside MenuFade.
			this.addWidget(this.waypointButton);
			this.addWidget(this.copyButton);
		}

		this.waypointButton.setMessage(Component.translatable(this.waypointAdded ? "imtweakin.seed_map.waypoint_added" : "imtweakin.seed_map.add_waypoint"));
		this.copyButton.setMessage(Component.translatable(Util.getMillis() < this.copiedUntil ? "imtweakin.seed_map.copied" : "imtweakin.seed_map.copy"));
		ScreenRectangle rect = this.popupRect(this.selected);
		int buttonWidth = (rect.width() - 20) / 2;
		this.waypointButton.setWidth(buttonWidth);
		this.copyButton.setWidth(buttonWidth);
		int y = rect.bottom() - 24 + Math.round((1.0F - this.popup.peek()) * 4.0F);
		this.waypointButton.setPosition(rect.left() + 8, y);
		this.copyButton.setPosition(rect.left() + 12 + buttonWidth, y);
	}

	private void addWaypoint() {
		Found found = this.selected;
		if (found == null || this.minecraft.level == null) {
			return;
		}

		if (!Modules.WAYPOINTS.enabled()) {
			Modules.WAYPOINTS.setEnabled(true);
			ConfigManager.save();
		}

		Waypoints.add(this.minecraft, found.name().getString(), found.pos(), this.dimension.identifier().toString(), found.kind().waypointColor());
		this.waypointAdded = true;
	}

	private void copyCoordinates() {
		if (this.selected != null) {
			BlockPos pos = this.selected.pos();
			this.minecraft.keyboardHandler.setClipboard(pos.getX() + " " + pos.getZ());
			this.copiedUntil = Util.getMillis() + 1500L;
		}
	}

	// ---- Sidebar: which structures and layers to show ----

	private void updateSidebar(final SeedMaps.@Nullable Content shownContent) {
		Set<StructureKind> kinds = shownContent != null ? shownContent.structureKinds() : null;
		if (kinds == null && this.sidebarKinds != null && this.dimension == this.sidebarDimension) {
			return;
		}

		if (kinds != null && kinds.equals(this.sidebarKinds) && this.dimension == this.sidebarDimension && !this.sidebarRows.isEmpty()) {
			return;
		}

		this.sidebarKinds = kinds == null ? Set.of() : Set.copyOf(kinds);
		this.sidebarDimension = this.dimension;
		for (UiWidget row : this.sidebarRows) {
			this.removeWidget(row);
		}

		this.sidebarRows.clear();
		this.sidebarOffsets.clear();
		this.sidebarTitles.clear();
		int offset = 0;
		if (kinds != null && !kinds.isEmpty()) {
			this.sidebarTitles.add(new SidebarTitle(Component.translatable("imtweakin.seed_map.structures"), offset));
			offset += 14;
			for (StructureKind kind : StructureKind.values()) {
				if (kinds.contains(kind)) {
					this.addRow(new KindRow(kind), offset);
					offset += ROW_HEIGHT;
				}
			}

			offset += 8;
		}

		this.sidebarTitles.add(new SidebarTitle(Component.translatable("imtweakin.seed_map.layers"), offset));
		offset += 14;
		this.addRow(new LayerRow(Component.translatable("imtweakin.seed_map.layer.biomes"), Modules.SEED_MAP_BIOMES::get, Modules.SEED_MAP_BIOMES::set), offset);
		offset += ROW_HEIGHT;
		if (this.dimension == Level.OVERWORLD) {
			this.addRow(new LayerRow(Component.translatable("imtweakin.seed_map.layer.slime"), Modules.SEED_MAP_SLIME_LAYER::get, Modules.SEED_MAP_SLIME_LAYER::set), offset);
			offset += ROW_HEIGHT;
		}

		this.addRow(new LayerRow(Component.translatable("imtweakin.seed_map.layer.grid"), Modules.SEED_MAP_GRID::get, Modules.SEED_MAP_GRID::set), offset);
		offset += ROW_HEIGHT;
		if (this.minecraft.level != null) {
			this.addRow(new LayerRow(Component.translatable("imtweakin.seed_map.layer.waypoints"), Modules.SEED_MAP_WAYPOINTS::get, Modules.SEED_MAP_WAYPOINTS::set), offset);
			offset += ROW_HEIGHT;
		}

		this.sidebarContent = offset;
	}

	private void addRow(final UiWidget row, final int offset) {
		row.setWidth(this.sidebarW - 12);
		row.setHeight(ROW_HEIGHT - 1);
		row.setPosition(this.panelX + 6, this.sidebarView.top() + offset);
		row.setClip(this.sidebarView);
		this.sidebarRows.add(row);
		this.sidebarOffsets.add(offset);
		this.addWidget(row);
	}

	private void drawSidebar(final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY) {
		int maxScroll = Math.max(0, this.sidebarContent - this.sidebarView.height() + 6);
		if (this.minecraft.getLastInputType().isKeyboard() && this.getFocused() instanceof UiWidget focused) {
			int focusedIdx = this.sidebarRows.indexOf(focused);
			if (focusedIdx >= 0) {
				int rowOffset = this.sidebarOffsets.get(focusedIdx);
				int viewH = this.sidebarView.height();
				if (rowOffset < this.sidebarScroll) {
					this.sidebarScroll = rowOffset;
				} else if (rowOffset + ROW_HEIGHT > this.sidebarScroll + viewH - 4) {
					this.sidebarScroll = rowOffset + ROW_HEIGHT - viewH + 4;
				}
			}
		}
		this.sidebarScroll = Math.clamp(this.sidebarScroll, 0.0, maxScroll);
		int top = this.sidebarView.top() + 2 - (int) Math.round(this.sidebarScroll);
		int rowW = this.sidebarW - (maxScroll > 0 ? 15 : 12);
		graphics.enableScissor(this.sidebarView.left(), this.sidebarView.top(), this.sidebarView.right(), this.sidebarView.bottom());
		for (SidebarTitle title : this.sidebarTitles) {
			Draw.clipped(graphics, this.font, title.text(), this.panelX + 8, top + title.offset() + 2, this.sidebarW - 34, Theme.TEXT_MUTED);
		}

		for (int i = 0; i < this.sidebarRows.size(); i++) {
			UiWidget row = this.sidebarRows.get(i);
			row.setWidth(rowW);
			row.setY(top + this.sidebarOffsets.get(i));
			row.extractRenderState(graphics);
		}

		graphics.disableScissor();

		if (maxScroll > 0 && this.sidebarView.height() > 10) {
			int track = this.sidebarView.height() - 4;
			int thumbH = Math.min(track, Math.max(14, track * this.sidebarView.height() / Math.max(1, this.sidebarContent + 6)));
			int thumbY = this.sidebarView.top() + 2 + (int) Math.round((track - thumbH) * (this.sidebarScroll / maxScroll));
			Draw.round(graphics, this.sidebarView.right() - 4, thumbY, 2, thumbH, Theme.fade(Theme.TEXT_MUTED, 0.4F), 1);
		}
	}

	private void drawFooter(final GuiGraphicsExtractor graphics, final SeedMaps.@Nullable Content shownContent, final int mouseX, final int mouseY, final boolean overUi) {
		int y = this.mapBottom + (FOOTER - 8) / 2;
		int x = this.mapLeft + 2;
		Component help = Component.translatable("imtweakin.seed_map.help");
		int helpX = this.mapRight - this.font.width(help) - 2;
		Component line = shownContent == null || !this.inMap(mouseX, mouseY) || overUi ? null : this.describePointer(shownContent, mouseX, mouseY);
		// What's under the pointer matters more than the help; the help steps aside when they'd overlap.
		if (line == null || x + this.font.width(line) + 12 <= helpX) {
			Draw.text(graphics, this.font, help, helpX, y, Theme.TEXT_DISABLED);
		}

		if (line != null) {
			Draw.clipped(graphics, this.font, line, x, y, this.mapRight - x - 2, Theme.TEXT);
		}
	}

	/** The structure, or else the biome, coordinates and chunk under the pointer. */
	private Component describePointer(final SeedMaps.Content shownContent, final int mouseX, final int mouseY) {
		if (this.hovered != null) {
			Found found = this.hovered.found();
			return found.name().copy().withColor(Theme.TEXT & 0xFFFFFF).append(Component.literal("  "))
				.append(Component.translatable("imtweakin.seed_map.coordinates", found.pos().getX(), found.pos().getZ()).withColor(Theme.TEXT_MUTED & 0xFFFFFF));
		}

		int blockX = Mth.floor(this.blockX(mouseX));
		int blockZ = Mth.floor(this.blockZ(mouseY));
		MutableComponent line = Component.empty();
		if (Modules.SEED_MAP_BIOMES.get()) {
			Holder<Biome> biome = shownContent.biomeAt(blockX, blockZ);
			biome.unwrapKey().ifPresent(key -> line.append(Component.translatable(Util.makeDescriptionId("biome", key.identifier())).withColor(Theme.TEXT & 0xFFFFFF)).append("  "));
		}

		line.append(Component.translatable("imtweakin.seed_map.coordinates", blockX, blockZ).withColor(Theme.TEXT_MUTED & 0xFFFFFF));
		line.append("  ").append(Component.translatable("imtweakin.seed_map.chunk", blockX >> 4, blockZ >> 4).withColor(Theme.TEXT_DISABLED & 0xFFFFFF));
		if (this.dimension == Level.OVERWORLD && WorldOverlays.isSlimeChunk(shownContent.seed(), blockX >> 4, blockZ >> 4)) {
			line.append("  ").append(Component.translatable("imtweakin.seed_map.slime").withColor(SLIME_EDGE & 0xFFFFFF | 0x404040));
		}

		return line;
	}

	/** One kind of structure: its icon, name and how many are on screen. Click to show or hide them. */
	private final class KindRow extends UiWidget {
		private final StructureKind kind;
		/** Whether the name didn't fit; the full name then shows on hover. */
		private boolean clipped;

		private KindRow(final StructureKind kind) {
			super(100, ROW_HEIGHT - 1, kind.shortName());
			this.kind = kind;
			this.setDescription(() -> this.clipped || !kind.shortName().equals(kind.displayName()) ? kind.displayName() : null);
		}

		@Override
		protected void onPress() {
			if (!SeedMapScreen.this.shown.remove(this.kind)) {
				SeedMapScreen.this.shown.add(this.kind);
			}

			SeedMapScreen.this.saveShownKinds();
		}

		@Override
		protected void draw(final GuiGraphicsExtractor graphics, final float hover) {
			boolean on = SeedMapScreen.this.shown.contains(this.kind);
			int x = this.getX();
			int y = this.getY();
			Draw.round(graphics, x, y, this.width, this.height, Theme.fade(Theme.SURFACE_HOVER, hover), 2);
			if (on) {
				this.kind.icon().drawFlat(graphics, x + 2, y + (this.height - 16) / 2);
			} else {
				Draw.round(graphics, x + 6, y + (this.height - 8) / 2, 8, 8, Theme.fade(Theme.TEXT_DISABLED, 0.6F), 2);
			}

			// How many are on screen, if there's room next to the name.
			int count = SeedMapScreen.this.counts[this.kind.ordinal()];
			Component number = Component.literal(count > 999 ? "999+" : Integer.toString(count));
			int space = this.width - 26;
			int nameWidth = this.font.width(this.getMessage());
			int numberWidth = on && count > 0 && nameWidth + 6 + this.font.width(number) <= space ? this.font.width(number) : 0;
			this.clipped = nameWidth > space;
			Draw.clipped(graphics, this.font, this.getMessage(), x + 22, y + (this.height - 8) / 2, space,
				on ? Theme.mix(Theme.TEXT_MUTED, Theme.TEXT, 0.6F + hover * 0.4F) : Theme.TEXT_DISABLED);
			if (numberWidth > 0) {
				Draw.text(graphics, this.font, number, x + this.width - 4 - numberWidth, y + (this.height - 8) / 2, Theme.TEXT_DISABLED);
			}
		}
	}

	/** A map layer (biome colours, slime chunks, grid, waypoints) with a switch. */
	private final class LayerRow extends UiWidget {
		private final BooleanSupplier getter;
		private final Consumer<Boolean> setter;
		private final Anim knob;

		private LayerRow(final Component name, final BooleanSupplier getter, final Consumer<Boolean> setter) {
			super(100, ROW_HEIGHT - 1, name);
			this.getter = getter;
			this.setter = setter;
			this.knob = new Anim(22.0F, getter.getAsBoolean() ? 1.0F : 0.0F);
		}

		@Override
		protected void onPress() {
			this.setter.accept(!this.getter.getAsBoolean());
		}

		@Override
		protected void draw(final GuiGraphicsExtractor graphics, final float hover) {
			int x = this.getX();
			int y = this.getY();
			Draw.round(graphics, x, y, this.width, this.height, Theme.fade(Theme.SURFACE_HOVER, hover), 2);
			Draw.clipped(graphics, this.font, this.getMessage(), x + 4, y + (this.height - 8) / 2, this.width - 30, Theme.mix(Theme.TEXT_MUTED, Theme.TEXT, 0.6F + hover * 0.4F));
			this.knob.target(this.getter.getAsBoolean());
			SwitchWidget.drawSwitch(graphics, x + this.width - 21, y + (this.height - 10) / 2, this.knob.get(), hover, true);
		}
	}

	// ---- Input ----

	@Override
	public boolean mouseClicked(final MouseButtonEvent event, final boolean doubleClick) {
		if (this.selected != null && this.overPopup(event.x(), event.y())) {
			if (this.waypointButton != null && this.waypointButton.mouseClicked(event, doubleClick)) {
				return true;
			}
			if (this.copyButton != null && this.copyButton.mouseClicked(event, doubleClick)) {
				return true;
			}
			return true;
		}
		if (super.mouseClicked(event, doubleClick)) {
			return true;
		}

		this.setFocused(null);
		if (this.overPopup(event.x(), event.y())) {
			return true;
		}

		int button = event.button();
		boolean dragButton = button == InputConstants.MOUSE_BUTTON_LEFT || button == InputConstants.MOUSE_BUTTON_RIGHT || button == InputConstants.MOUSE_BUTTON_MIDDLE;
		if (dragButton && this.inMap(event.x(), event.y()) && this.content != null) {
			this.settleZoom();
			this.dragging = true;
			this.dragButton = button;
			this.dragMoved = false;
			this.dragMouseX = event.x();
			this.dragMouseY = event.y();
			this.dragCenterX = this.centerX;
			this.dragCenterZ = this.centerZ;
			if (button == InputConstants.MOUSE_BUTTON_LEFT && doubleClick && this.markerAt((int) event.x(), (int) event.y()) == null) {
				this.zoomBy(ZOOM_STEP * ZOOM_STEP, new double[] {event.x(), event.y()});
			}

			return true;
		}

		return false;
	}

	/** Moves the map with the pointer. Uses where the pointer is now, not how far it moved since the last event. */
	private void dragTo(final double mouseX, final double mouseY) {
		if (!this.dragMoved && Math.abs(mouseX - this.dragMouseX) + Math.abs(mouseY - this.dragMouseY) >= DRAG_THRESHOLD) {
			this.dragMoved = true;
			if (this.blocksPerPixel != this.targetBlocksPerPixel) {
				// A double-click zoom is still easing in: stop it where it is and drag from there.
				this.settleZoom();
				this.dragCenterX = this.centerX + (mouseX - this.dragMouseX) * this.blocksPerPixel;
				this.dragCenterZ = this.centerZ + (mouseY - this.dragMouseY) * this.blocksPerPixel;
			}
		}

		if (this.dragMoved) {
			this.centerX = this.dragCenterX - (mouseX - this.dragMouseX) * this.blocksPerPixel;
			this.centerZ = this.dragCenterZ - (mouseY - this.dragMouseY) * this.blocksPerPixel;
		}
	}

	@Override
	public boolean mouseDragged(final MouseButtonEvent event, final double dx, final double dy) {
		if (this.dragging) {
			this.dragTo(event.x(), event.y());
			return true;
		}

		return super.mouseDragged(event, dx, dy);
	}

	@Override
	public void mouseMoved(final double mouseX, final double mouseY) {
		if (this.dragging) {
			this.dragTo(mouseX, mouseY);
		}

		super.mouseMoved(mouseX, mouseY);
	}

	@Override
	public boolean mouseReleased(final MouseButtonEvent event) {
		if (this.dragging && event.button() == this.dragButton) {
			this.dragTo(event.x(), event.y());
			this.dragging = false;
			if (!this.dragMoved && this.dragButton == InputConstants.MOUSE_BUTTON_LEFT) {
				Marker marker = this.markerAt((int) event.x(), (int) event.y());
				this.select(marker == null ? null : marker.found());
			}

			this.dragMoved = false;
			return true;
		}

		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseScrolled(final double x, final double y, final double scrollX, final double scrollY) {
		if (this.sidebarView.containsPoint((int) x, (int) y)) {
			this.sidebarScroll -= scrollY * 20.0;
			return true;
		}

		if (this.inMap(x, y) && scrollY != 0.0) {
			double delta = Math.clamp(scrollY, -3.0, 3.0);
			this.zoomBy(Math.pow(ZOOM_STEP, delta), new double[] {x, y});
			return true;
		}

		return super.mouseScrolled(x, y, scrollX, scrollY);
	}

	@Override
	public boolean keyPressed(final KeyEvent event) {
		boolean typing = this.getFocused() instanceof EditBox;
		if (typing) {
			if (event.isEscape()) {
				this.setFocused(null);
				return true;
			}

			if (event.isConfirmation() && this.getFocused() == this.goToField) {
				this.goTo();
				return true;
			}

			if (event.isConfirmation()) {
				this.setFocused(null);
				return true;
			}

			return super.keyPressed(event);
		}

		if (event.isEscape() && this.selected != null) {
			this.select(null);
			return true;
		}

		// Let focused controls (dimension selector, sidebar rows, buttons) handle keyboard input before map shortcuts.
		if (this.getFocused() != null) {
			if (event.isEscape()) {
				this.setFocused(null);
				return true;
			}
			return super.keyPressed(event);
		}

		double step = 48.0 * this.blocksPerPixel;
		switch (event.key()) {
			case InputConstants.KEY_LEFT, InputConstants.KEY_A -> this.pan(-step, 0.0);
			case InputConstants.KEY_RIGHT, InputConstants.KEY_D -> this.pan(step, 0.0);
			case InputConstants.KEY_UP, InputConstants.KEY_W -> this.pan(0.0, -step);
			case InputConstants.KEY_DOWN, InputConstants.KEY_S -> this.pan(0.0, step);
			case InputConstants.KEY_EQUALS, InputConstants.KEY_ADD -> this.zoomBy(ZOOM_STEP, null);
			case InputConstants.KEY_MINUS, KEYPAD_SUBTRACT -> this.zoomBy(1.0 / ZOOM_STEP, null);
			case InputConstants.KEY_SPACE -> this.centerOnPlayer();
			default -> {
				return super.keyPressed(event);
			}
		}

		return true;
	}

	private void pan(final double x, final double z) {
		this.settleZoom();
		this.centerX += x;
		this.centerZ += z;
	}

	// ---- Closing ----

	@Override
	public void onClose() {
		this.minecraft.gui.setScreen(this.lastScreen);
	}

	@Override
	public void removed() {
		super.removed();
		Source source = this.source();
		if (source != null) {
			this.settleZoom();
			this.clampCenter();
			lastView = new View(source.seed(), this.dimension, this.centerX, this.centerZ, this.blocksPerPixel);
		}

		SeedMaps.pause();
		ConfigManager.save();
	}
}
