package dev.yotgun.imtweakin.client.gui;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import dev.yotgun.imtweakin.ImTweakin;
import dev.yotgun.imtweakin.client.feature.survival.ScreenshotCanvas;
import dev.yotgun.imtweakin.client.feature.survival.ScreenshotCanvas.Tool;
import dev.yotgun.imtweakin.client.feature.survival.ScreenshotManager;
import dev.yotgun.imtweakin.client.gui.ui.ButtonWidget;
import dev.yotgun.imtweakin.client.gui.ui.Draw;
import dev.yotgun.imtweakin.client.gui.ui.MenuFade;
import dev.yotgun.imtweakin.client.gui.ui.Theme;
import dev.yotgun.imtweakin.client.gui.ui.TweakinToast;
import dev.yotgun.imtweakin.client.gui.ui.Tween;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.ARGB;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;

/**
 * Screenshot Manager &amp; Editor: browse screenshots, crop with corner/edge handles, draw with Brush, Line,
 * Arrow, Rectangle, Highlighter, and Pixelate/Blur, undo/redo, copy to OS clipboard, and save atomically.
 */
public final class ScreenshotManagerScreen extends Screen {
	private static final int TOP_BAR = 32;
	private static final int TOOL_BAR = 28;
	private static final int TOOL_ROW = 22;
	private static final int STATUS_BAR = 20;
	private static final int GALLERY_ROW = 22;
	private static final long RELEASE_DELAY_MS = 1000L;
	private static final int[] PALETTE = {
		0xFFFF4D4F, 0xFFFF9F43, 0xFFFECA57, 0xFF45D483, 0xFF38D9E8, 0xFF54A0FF, 0xFFC56CF0, 0xFFFFFFFF, 0xFF14161A
	};

	private record Release(TextureResources texture, long at) {
	}

	private static final Deque<Release> RELEASES = new ArrayDeque<>();

	private final @Nullable Screen parent;
	private final Tween openAnim = new Tween(0.18F);
	private boolean opened;
	private boolean closing;

	private List<Path> files = new ArrayList<>();
	private @Nullable Path selectedFile;
	private @Nullable ScreenshotCanvas canvas;
	private @Nullable TextureResources canvasTexture;

	private boolean showGallery = true;
	private @Nullable Boolean wide;
	private int galleryScroll;
	private Tool tool = Tool.CROP;
	private int brushColor = PALETTE[0];
	private int brushSize = 8;

	// Layout rects (computed in init / layout)
	private int sidebarW;
	private int toolBarH = TOOL_BAR;
	private int toolPad;
	private int toolGap;
	/** Whether the options of a tool (colors, size, Apply Crop) have their own row under the tools. */
	private boolean optionsBelow;
	private int optionsY;
	private int canvasAreaX;
	private int canvasAreaY;
	private int canvasAreaW;
	private int canvasAreaH;
	private int imgX;
	private int imgY;
	private int imgW;
	private int imgH;

	// Interactive drag state (in image pixel coordinates)
	private boolean dragging;
	private int dragStartX;
	private int dragStartY;
	private int dragLastX;
	private int dragLastY;
	private int dragCurX;
	private int dragCurY;

	// Crop selection rectangle in image pixel coordinates
	private boolean hasCrop;
	private int cropX0;
	private int cropY0;
	private int cropX1;
	private int cropY1;
	private int cropHandle = -1; // -1 = none/new, 0..7 = handles, 8 = move inside

	// Two-click confirmation timers
	private long confirmOverwriteUntil;
	private long confirmDeleteUntil;
	/** What the player tried to do that would drop unsaved edits (a file to open, a refresh, closing), and until when doing it again goes ahead. */
	private @Nullable Object discardFor;
	private long confirmDiscardUntil;
	private @Nullable String statusText;
	private long statusUntil;
	private boolean statusWarning;

	// Top action & tool widgets
	private final List<ButtonWidget> toolButtons = new ArrayList<>();
	private @Nullable ButtonWidget undoBtn;
	private @Nullable ButtonWidget redoBtn;
	private @Nullable ButtonWidget overwriteBtn;
	private @Nullable ButtonWidget deleteBtn;
	private @Nullable ButtonWidget applyCropBtn;
	private @Nullable ButtonWidget clearCropBtn;

	public ScreenshotManagerScreen(final @Nullable Screen parent, final @Nullable Path initialFile) {
		super(Component.translatable("imtweakin.screenshots.title"));
		this.parent = parent;
		this.selectedFile = initialFile;
	}

	@Override
	protected void init() {
		if (!this.opened) {
			this.opened = true;
			this.openAnim.restart();
			this.refreshFiles(this.selectedFile);
		}
		this.openAnim.play(!this.closing);
		boolean wide = this.width >= 460;
		if (this.wide == null || this.wide != wide) {
			// The list opens and closes with the room there is; otherwise it stays as the player left it.
			this.wide = wide;
			this.showGallery = wide;
		}
		this.computeLayout();
		this.rebuildButtons();
	}

	private void computeLayout() {
		this.sidebarW = this.showGallery ? Math.clamp(this.width / 5, 118, 176) : 0;
		this.canvasAreaX = this.sidebarW + 8;
		this.layoutToolBar();
		this.canvasAreaY = TOP_BAR + this.toolBarH + 6;
		this.canvasAreaW = Math.max(80, this.width - this.canvasAreaX - 8);
		this.canvasAreaH = Math.max(60, this.height - this.canvasAreaY - STATUS_BAR - 6);
		this.fitImageRect();
	}

	/**
	 * Fits the tools and their options in one row. Without the room, the options go under the tools, for every tool
	 * alike so the picture doesn't jump when another one is picked; in very little room the tools wrap as well.
	 */
	private void layoutToolBar() {
		int available = this.width - 8 - this.canvasAreaX;
		this.toolPad = 8;
		this.toolGap = 3;
		this.optionsBelow = this.toolsWidth() + 10 + PALETTE.length * 16 + 76 > available;
		if (this.optionsBelow && this.toolsWidth() > available) {
			this.toolPad = 4;
			this.toolGap = 2;
		}

		int rows = 1;
		int x = 0;
		for (Tool t : Tool.values()) {
			int w = this.toolWidth(t);
			if (x > 0 && x + w > available) {
				rows++;
				x = 0;
			}
			x += w + this.toolGap;
		}
		this.optionsY = TOP_BAR + 4 + (this.optionsBelow ? rows * TOOL_ROW : 0);
		this.toolBarH = TOOL_BAR + (this.optionsBelow ? rows : 0) * TOOL_ROW;
	}

	private static Component toolName(final Tool tool) {
		return Component.translatable("imtweakin.screenshots.tool." + tool.name().toLowerCase(java.util.Locale.ROOT));
	}

	private int toolWidth(final Tool tool) {
		return Math.max(this.toolPad < 8 ? 0 : 30, this.font.width(toolName(tool)) + this.toolPad);
	}

	private int toolsWidth() {
		int total = -this.toolGap;
		for (Tool t : Tool.values()) {
			total += this.toolWidth(t) + this.toolGap;
		}
		return total;
	}

	private void fitImageRect() {
		if (this.canvas == null || this.canvas.width() <= 0 || this.canvas.height() <= 0) {
			this.imgX = this.canvasAreaX;
			this.imgY = this.canvasAreaY;
			this.imgW = 0;
			this.imgH = 0;
			return;
		}
		double scale = Math.min(
			(double) (this.canvasAreaW - 8) / this.canvas.width(),
			(double) (this.canvasAreaH - 8) / this.canvas.height()
		);
		this.imgW = Math.max(1, (int) Math.round(this.canvas.width() * scale));
		this.imgH = Math.max(1, (int) Math.round(this.canvas.height() * scale));
		this.imgX = this.canvasAreaX + (this.canvasAreaW - this.imgW) / 2;
		this.imgY = this.canvasAreaY + (this.canvasAreaH - this.imgH) / 2;
	}

	private void rebuildButtons() {
		this.clearWidgets();
		this.toolButtons.clear();

		// Top bar: Back, Gallery toggle, Undo, Redo, Copy, Save Copy, Overwrite, Folder (compacts cleanly on narrow screens)
		int x = 6;
		int topY = 6;
		boolean compact = this.width < 460;
		ButtonWidget back = this.addRenderableWidget(new ButtonWidget(
			compact ? Component.literal("\u2715") : Component.translatable("imtweakin.gui.close"),
			ButtonWidget.Style.SECONDARY, this::onClose));
		int backW = compact ? 22 : 44;
		back.setRectangle(backW, 20, x, topY);
		x += backW + 3;

		ButtonWidget toggleList = this.addRenderableWidget(new ButtonWidget(
			compact ? Component.literal("\u2630") : Component.translatable("imtweakin.screenshots.list"),
			ButtonWidget.Style.SECONDARY, () -> {
				this.showGallery = !this.showGallery;
				this.computeLayout();
				this.rebuildButtons();
			}));
		int listW = compact ? 22 : 40;
		toggleList.setRectangle(listW, 20, x, topY);
		int leftLimit = x + listW + 4;

		// Right-aligned actions in top bar (never extend past leftLimit)
		int rx = this.width - 6;
		if (!compact) {
			ButtonWidget folderBtn = this.addRenderableWidget(new ButtonWidget(
				Component.translatable("imtweakin.screenshots.folder"), ButtonWidget.Style.SECONDARY,
				() -> ScreenshotManager.openFolder(this.minecraft)));
			int fw = Math.max(44, this.font.width(folderBtn.getMessage()) + 10);
			if (rx - fw >= leftLimit) {
				rx -= fw;
				folderBtn.setRectangle(fw, 20, rx, topY);
				rx -= 3;
			} else {
				this.removeWidget(folderBtn);
			}
		}

		this.overwriteBtn = this.addRenderableWidget(new ButtonWidget(
			Component.translatable(compact ? "imtweakin.screenshots.overwrite_short" : "imtweakin.screenshots.overwrite"),
			ButtonWidget.Style.DANGER, this::saveOverwrite));
		this.overwriteBtn.activeWhen(() -> this.canvas != null && this.selectedFile != null);
		int ow = Math.max(compact ? 38 : 52, this.font.width(this.overwriteBtn.getMessage()) + 10);
		if (rx - ow >= leftLimit) {
			rx -= ow;
			this.overwriteBtn.setRectangle(ow, 20, rx, topY);
			rx -= 3;
		} else {
			this.removeWidget(this.overwriteBtn);
			this.overwriteBtn = null;
		}

		ButtonWidget saveCopyBtn = this.addRenderableWidget(new ButtonWidget(
			Component.translatable(compact ? "imtweakin.screenshots.save_short" : "imtweakin.screenshots.save_copy"),
			ButtonWidget.Style.PRIMARY, this::saveCopy));
		saveCopyBtn.activeWhen(() -> this.canvas != null && this.selectedFile != null);
		int sw = Math.max(compact ? 38 : 56, this.font.width(saveCopyBtn.getMessage()) + 10);
		if (rx - sw >= leftLimit) {
			rx -= sw;
			saveCopyBtn.setRectangle(sw, 20, rx, topY);
			rx -= 3;
		} else {
			this.removeWidget(saveCopyBtn);
		}

		ButtonWidget copyBtn = this.addRenderableWidget(new ButtonWidget(
			Component.translatable("imtweakin.screenshots.copy"), ButtonWidget.Style.SECONDARY, this::copyCurrent));
		copyBtn.activeWhen(() -> this.canvas != null);
		int cw = Math.max(36, this.font.width(copyBtn.getMessage()) + 10);
		if (rx - cw >= leftLimit) {
			rx -= cw;
			copyBtn.setRectangle(cw, 20, rx, topY);
			rx -= 3;
		} else {
			this.removeWidget(copyBtn);
		}

		this.redoBtn = this.addRenderableWidget(new ButtonWidget(
			Component.empty(), ButtonWidget.Style.SECONDARY, this::doRedo));
		this.redoBtn.setDescription(() -> Component.translatable("imtweakin.screenshots.redo"));
		this.redoBtn.activeWhen(() -> this.canvas != null && this.canvas.canRedo());
		if (rx - 24 >= leftLimit) {
			rx -= 24;
			this.redoBtn.setRectangle(24, 20, rx, topY);
			rx -= 3;
		} else {
			this.removeWidget(this.redoBtn);
			this.redoBtn = null;
		}

		this.undoBtn = this.addRenderableWidget(new ButtonWidget(
			Component.empty(), ButtonWidget.Style.SECONDARY, this::doUndo));
		this.undoBtn.setDescription(() -> Component.translatable("imtweakin.screenshots.undo"));
		this.undoBtn.activeWhen(() -> this.canvas != null && this.canvas.canUndo());
		if (rx - 24 >= leftLimit) {
			rx -= 24;
			this.undoBtn.setRectangle(24, 20, rx, topY);
		} else {
			this.removeWidget(this.undoBtn);
			this.undoBtn = null;
		}

		// Tool bar (above canvas)
		int tx = this.canvasAreaX;
		int ty = TOP_BAR + 4;
		Tool[] tools = Tool.values();
		for (Tool t : tools) {
			ButtonWidget btn = this.addRenderableWidget(new ButtonWidget(
				toolName(t),
				this.tool == t ? ButtonWidget.Style.PRIMARY : ButtonWidget.Style.SECONDARY,
				() -> {
					this.tool = t;
					if (t != Tool.CROP) {
						this.hasCrop = false;
					}
					this.rebuildButtons();
				}));
			int bw = this.toolWidth(t);
			if (tx > this.canvasAreaX && tx + bw > this.width - 8) {
				tx = this.canvasAreaX;
				ty += TOOL_ROW;
			}
			btn.setRectangle(bw, 20, tx, ty);
			this.toolButtons.add(btn);
			tx += bw + this.toolGap;
		}
		ty = this.optionsY;

		// Crop apply / clear buttons OR Brush size controls on right side of toolbar
		if (this.tool == Tool.CROP) {
			this.clearCropBtn = this.addRenderableWidget(new ButtonWidget(
				Component.translatable("imtweakin.screenshots.clear_crop"), ButtonWidget.Style.SECONDARY, () -> {
					this.hasCrop = false;
					this.rebuildButtons();
				}));
			this.clearCropBtn.activeWhen(() -> this.hasCrop);
			int clw = Math.max(40, this.font.width(this.clearCropBtn.getMessage()) + 10);
			this.clearCropBtn.setRectangle(clw, 20, this.width - 8 - clw, ty);

			this.applyCropBtn = this.addRenderableWidget(new ButtonWidget(
				Component.translatable("imtweakin.screenshots.apply_crop"), ButtonWidget.Style.PRIMARY, this::applyCrop));
			this.applyCropBtn.activeWhen(() -> this.hasCrop);
			int apw = Math.max(58, this.font.width(this.applyCropBtn.getMessage()) + 10);
			this.applyCropBtn.setRectangle(apw, 20, this.width - 8 - clw - 4 - apw, ty);
		} else {
			ButtonWidget plus = this.addRenderableWidget(new ButtonWidget(
				Component.literal("+"), ButtonWidget.Style.SECONDARY, () -> this.brushSize = Math.min(32, this.brushSize + 2)));
			plus.setRectangle(20, 20, this.width - 28, ty);

			ButtonWidget minus = this.addRenderableWidget(new ButtonWidget(
				Component.literal("-"), ButtonWidget.Style.SECONDARY, () -> this.brushSize = Math.max(2, this.brushSize - 2)));
			minus.setRectangle(20, 20, this.width - 76, ty);
		}

		// Sidebar bottom Refresh + Delete buttons
		if (this.showGallery && this.sidebarW > 0) {
			int by = this.height - STATUS_BAR - 26;
			int half = (this.sidebarW - 18) / 2;
			ButtonWidget refresh = this.addRenderableWidget(new ButtonWidget(
				Component.translatable("imtweakin.screenshots.refresh"), ButtonWidget.Style.SECONDARY,
				() -> {
					if (this.mayDiscard("refresh")) {
						this.refreshFiles(this.selectedFile);
					}
				}));
			refresh.setRectangle(half, 20, 6, by);

			this.deleteBtn = this.addRenderableWidget(new ButtonWidget(
				Component.translatable("imtweakin.waypoints.delete"), ButtonWidget.Style.DANGER, this::deleteSelected));
			this.deleteBtn.activeWhen(() -> this.selectedFile != null && Files.exists(this.selectedFile));
			this.deleteBtn.setRectangle(half, 20, 10 + half, by);
		}
	}

	private void refreshFiles(final @Nullable Path preferred) {
		this.files = new ArrayList<>(ScreenshotManager.list(this.minecraft));
		if (this.files.isEmpty()) {
			this.loadFile(null);
			return;
		}
		Path pick = preferred != null && this.files.contains(preferred) ? preferred : this.files.getFirst();
		this.loadFile(pick);
	}

	private void loadFile(final @Nullable Path path) {
		this.hasCrop = false;
		this.dragging = false;
		this.confirmOverwriteUntil = 0L;
		this.confirmDeleteUntil = 0L;
		this.discardFor = null;
		this.selectedFile = path;

		if (this.canvas != null) {
			this.canvas.close();
			this.canvas = null;
		}
		this.releaseCanvasTexture();

		if (path == null || !Files.isRegularFile(path)) {
			this.fitImageRect();
			return;
		}

		try (InputStream in = Files.newInputStream(path)) {
			NativeImage loaded = NativeImage.read(in);
			this.canvas = new ScreenshotCanvas(loaded);
			this.fitImageRect();
			this.uploadCanvasTexture();
		} catch (Exception e) {
			ImTweakin.LOGGER.warn("Failed to open screenshot {}", path, e);
			this.setStatus(Component.translatable("imtweakin.screenshots.load_failed").getString());
		}
	}

	private void uploadCanvasTexture() {
		if (this.canvas == null) {
			return;
		}
		this.releaseCanvasTexture();
		this.canvasTexture = TextureResources.from2dImage(
			() -> "I'm Tweakin screenshot editor",
			this.canvas.image(),
			RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR)
		);
		this.canvas.clearDirty();
	}

	private void releaseCanvasTexture() {
		if (this.canvasTexture != null) {
			RELEASES.add(new Release(this.canvasTexture, Util.getMillis() + RELEASE_DELAY_MS));
			this.canvasTexture = null;
		}
	}

	public static void processReleases() {
		long now = Util.getMillis();
		while (!RELEASES.isEmpty() && RELEASES.peekFirst().at() <= now) {
			RELEASES.pollFirst().texture().close();
		}
	}

	private void doUndo() {
		if (this.canvas != null && this.canvas.undo()) {
			this.hasCrop = false;
			this.fitImageRect();
			this.uploadCanvasTexture();
		}
	}

	private void doRedo() {
		if (this.canvas != null && this.canvas.redo()) {
			this.hasCrop = false;
			this.fitImageRect();
			this.uploadCanvasTexture();
		}
	}

	private void applyCrop() {
		if (this.canvas == null || !this.hasCrop) {
			return;
		}
		int x0 = Math.min(this.cropX0, this.cropX1);
		int y0 = Math.min(this.cropY0, this.cropY1);
		int w = Math.abs(this.cropX1 - this.cropX0);
		int h = Math.abs(this.cropY1 - this.cropY0);
		if (w >= 4 && h >= 4 && this.canvas.crop(x0, y0, w, h)) {
			this.hasCrop = false;
			this.fitImageRect();
			this.uploadCanvasTexture();
			this.setStatus(Component.translatable("imtweakin.screenshots.cropped", this.canvas.width(), this.canvas.height()).getString());
			this.rebuildButtons();
		}
	}

	private void copyCurrent() {
		if (this.canvas == null) {
			return;
		}
		ScreenshotManager.copyImageToClipboard(this.canvas.image(), ok -> this.minecraft.execute(() -> {
			String key = ok ? "imtweakin.screenshots.copied" : "imtweakin.screenshots.copy_failed";
			this.setStatus(Component.translatable(key).getString());
			if (ok) {
				TweakinToast.show("imtweakin.screenshot", Component.translatable("imtweakin.screenshots.title"), Component.translatable(key), 3000L);
			}
		}));
	}

	private void saveCopy() {
		if (this.canvas == null || this.selectedFile == null) {
			return;
		}
		Path out = ScreenshotManager.editedCopyPath(this.selectedFile);
		try {
			ScreenshotManager.saveAtomic(this.canvas.image(), out);
			this.canvas.clearModified();
			this.setStatus(Component.translatable("imtweakin.screenshots.saved_as", out.getFileName().toString()).getString());
			this.refreshFiles(out);
		} catch (IOException e) {
			ImTweakin.LOGGER.error("Failed to save edited screenshot {}", out, e);
			this.setStatus(Component.translatable("imtweakin.screenshots.save_failed").getString());
		}
	}

	private void saveOverwrite() {
		if (this.canvas == null || this.selectedFile == null) {
			return;
		}
		long now = Util.getMillis();
		if (now > this.confirmOverwriteUntil) {
			this.confirmOverwriteUntil = now + 3500L;
			this.setWarning(Component.translatable("imtweakin.screenshots.confirm_overwrite").getString());
			return;
		}
		this.confirmOverwriteUntil = 0L;
		try {
			ScreenshotManager.saveAtomic(this.canvas.image(), this.selectedFile);
			this.canvas.clearModified();
			this.setStatus(Component.translatable("imtweakin.screenshots.overwritten", this.selectedFile.getFileName().toString()).getString());
		} catch (IOException e) {
			ImTweakin.LOGGER.error("Failed to overwrite screenshot {}", this.selectedFile, e);
			this.setStatus(Component.translatable("imtweakin.screenshots.save_failed").getString());
		}
	}

	private void deleteSelected() {
		if (this.selectedFile == null || !Files.exists(this.selectedFile)) {
			return;
		}
		long now = Util.getMillis();
		if (now > this.confirmDeleteUntil) {
			this.confirmDeleteUntil = now + 3500L;
			this.setWarning(Component.translatable("imtweakin.screenshots.confirm_delete").getString());
			return;
		}
		this.confirmDeleteUntil = 0L;
		try {
			int idx = this.files.indexOf(this.selectedFile);
			Files.deleteIfExists(this.selectedFile);
			this.files.remove(this.selectedFile);
			Path next = this.files.isEmpty() ? null : this.files.get(Math.min(idx, this.files.size() - 1));
			this.setStatus(Component.translatable("imtweakin.screenshots.deleted").getString());
			this.loadFile(next);
		} catch (IOException e) {
			ImTweakin.LOGGER.warn("Failed to delete screenshot {}", this.selectedFile, e);
		}
	}

	/** Whether {@code action} may drop the edits: yes without any, otherwise only when it's repeated after a warning. */
	private boolean mayDiscard(final Object action) {
		if (this.canvas == null || !this.canvas.modified()) {
			return true;
		}
		long now = Util.getMillis();
		if (action.equals(this.discardFor) && now <= this.confirmDiscardUntil) {
			return true;
		}
		this.discardFor = action;
		this.confirmDiscardUntil = now + 3500L;
		this.setWarning(Component.translatable("imtweakin.screenshots.confirm_discard").getString());
		return false;
	}

	private void setWarning(final String text) {
		this.setStatus(text);
		this.statusWarning = true;
	}

	private void setStatus(final String text) {
		this.statusText = text;
		this.statusUntil = Util.getMillis() + 3500L;
		this.statusWarning = false;
	}

	@Override
	public void extractRenderState(final GuiGraphicsExtractor graphics) {
		processReleases();
		if (this.canvas != null && this.canvas.dirty()) {
			this.uploadCanvasTexture();
		}

		this.openAnim.get();
		if (this.closing && this.openAnim.closed()) {
			this.minecraft.gui.setScreen(this.parent);
			return;
		}

		float opacity = Math.clamp(this.openAnim.value(), 0.0F, 1.0F);
		int bgAlpha = Math.round(0xCC * opacity);
		graphics.fill(0, 0, this.width, this.height, ARGB.color(bgAlpha, 0x0D0F13));

		try (var fade = new MenuFade(opacity)) {
			// Top bar + Tool bar + Status bar panels
			graphics.fill(0, 0, this.width, TOP_BAR, Theme.SURFACE);
			graphics.fill(0, TOP_BAR - 1, this.width, TOP_BAR, Theme.HAIRLINE);

			// Filename badge in top bar center-left
			if (this.selectedFile != null && this.width >= 540) {
				String title = this.selectedFile.getFileName().toString()
					+ (this.canvas != null && this.canvas.modified() ? " *" : "");
				int maxW = Math.max(40, this.width - 420);
				Draw.clipped(graphics, this.font, Component.literal(title), 112, 12, maxW, Theme.TEXT_MUTED);
			}

			// Gallery sidebar
			if (this.showGallery && this.sidebarW > 0) {
				this.drawGallery(graphics);
			}

			// Toolbar background & color swatches / size indicator
			graphics.fill(this.sidebarW, TOP_BAR, this.width, TOP_BAR + this.toolBarH, Theme.PANEL);
			graphics.fill(this.sidebarW, TOP_BAR + this.toolBarH - 1, this.width, TOP_BAR + this.toolBarH, Theme.HAIRLINE);
			this.drawToolExtras(graphics);

			// Canvas frame & image
			this.drawCanvas(graphics);

			// Status bar
			int sy = this.height - STATUS_BAR;
			graphics.fill(0, sy, this.width, this.height, Theme.SURFACE);
			graphics.fill(0, sy, this.width, sy + 1, Theme.HAIRLINE);
			this.drawStatusBar(graphics, sy);

			// Widgets
			super.extractRenderState(graphics);
			this.drawUndoRedoArrows(graphics);
		}
	}

	/** Draws crisp, bold curved Undo/Redo arrows sized to fill their 24x20 buttons cleanly. */
	private void drawUndoRedoArrows(final GuiGraphicsExtractor graphics) {
		if (this.undoBtn != null && this.undoBtn.isVisible()) {
			int col = this.undoBtn.active ? Theme.TEXT : Theme.TEXT_DISABLED;
			drawCurvedArrow(graphics, this.undoBtn.getX() + 12, this.undoBtn.getY() + 10, false, col);
		}
		if (this.redoBtn != null && this.redoBtn.isVisible()) {
			int col = this.redoBtn.active ? Theme.TEXT : Theme.TEXT_DISABLED;
			drawCurvedArrow(graphics, this.redoBtn.getX() + 12, this.redoBtn.getY() + 10, true, col);
		}
	}

	private static void drawCurvedArrow(final GuiGraphicsExtractor graphics, final int cx, final int cy, final boolean right, final int color) {
		int dir = right ? 1 : -1;
		// Top horizontal bar (curved back)
		int barLeft = right ? cx - 4 : cx - 3;
		int barRight = right ? cx + 4 : cx + 5;
		graphics.fill(barLeft, cy - 3, barRight, cy - 1, color);
		// Curved stem dropping on the trailing side and curving back inward
		int stemX = right ? cx - 6 : cx + 4;
		graphics.fill(stemX, cy - 2, stemX + 2, cy + 3, color);
		int footLeft = right ? cx - 4 : cx - 1;
		int footRight = right ? cx + 1 : cx + 4;
		graphics.fill(footLeft, cy + 2, footRight, cy + 4, color);
		// Bold triangular arrowhead pointing left (undo) or right (redo)
		int tipX = cx + dir * 6;
		graphics.fill(tipX - (right ? 1 : 0), cy - 3, tipX + (right ? 0 : 1), cy - 1, color);
		graphics.fill(tipX - dir * 2 - (right ? 1 : 0), cy - 5, tipX - dir * 2 + (right ? 0 : 1), cy + 1, color);
		graphics.fill(tipX - dir - (right ? 1 : 0), cy - 4, tipX - dir + (right ? 0 : 1), cy, color);
		graphics.fill(tipX - dir * 3 - (right ? 1 : 0), cy - 6, tipX - dir * 3 + (right ? 0 : 1), cy + 2, color);
	}

	private void drawGallery(final GuiGraphicsExtractor graphics) {
		int listTop = TOP_BAR;
		int listBottom = this.height - STATUS_BAR - 32;
		graphics.fill(0, listTop, this.sidebarW, this.height - STATUS_BAR, Theme.SIDEBAR);
		graphics.fill(this.sidebarW - 1, listTop, this.sidebarW, this.height - STATUS_BAR, Theme.HAIRLINE);

		int visibleRows = Math.max(1, (listBottom - listTop - 6) / GALLERY_ROW);
		int maxScroll = Math.max(0, this.files.size() - visibleRows);
		this.galleryScroll = Math.clamp(this.galleryScroll, 0, maxScroll);

		if (this.files.isEmpty()) {
			Draw.clipped(graphics, this.font, Component.translatable("imtweakin.screenshots.empty"), 10, listTop + 12, this.sidebarW - 20, Theme.TEXT_MUTED);
			return;
		}

		int mouseX = graphics.mouseX();
		int mouseY = graphics.mouseY();
		graphics.enableScissor(0, listTop, this.sidebarW - 1, listBottom);
		for (int i = 0; i < visibleRows && this.galleryScroll + i < this.files.size(); i++) {
			Path file = this.files.get(this.galleryScroll + i);
			int rowY = listTop + 4 + i * GALLERY_ROW;
			boolean selected = file.equals(this.selectedFile);
			boolean hovered = mouseX >= 4 && mouseX < this.sidebarW - 6 && mouseY >= rowY && mouseY < rowY + GALLERY_ROW - 2;
			if (selected) {
				Draw.round(graphics, 5, rowY, this.sidebarW - 12, GALLERY_ROW - 2, Theme.SURFACE_SELECTED, 4);
			} else if (hovered) {
				Draw.round(graphics, 5, rowY, this.sidebarW - 12, GALLERY_ROW - 2, Theme.SURFACE, 4);
			}
			String name = file.getFileName().toString();
			if (name.endsWith(".png")) {
				name = name.substring(0, name.length() - 4);
			}
			Draw.clipped(graphics, this.font, Component.literal(name), 11, rowY + 6, this.sidebarW - 22, selected ? Theme.TEXT : Theme.TEXT_MUTED);
		}
		graphics.disableScissor();

		// Scrollbar
		if (maxScroll > 0) {
			int track = listBottom - listTop - 8;
			int thumb = Math.max(14, track * visibleRows / this.files.size());
			int thumbY = listTop + 4 + (track - thumb) * this.galleryScroll / maxScroll;
			Draw.round(graphics, this.sidebarW - 5, thumbY, 3, thumb, Theme.TEXT_DISABLED, 1);
		}
	}

	private void drawToolExtras(final GuiGraphicsExtractor graphics) {
		if (this.tool == Tool.CROP) {
			return;
		}
		int ty = this.optionsY;
		// Brush size number between '-' and '+'
		String sizeLabel = this.brushSize + "px";
		int sx = this.width - 54 + (24 - this.font.width(sizeLabel)) / 2;
		graphics.text(this.font, sizeLabel, sx, ty + 6, Theme.TEXT, false);

		// Color swatches (hidden for pixelate tool)
		if (this.tool != Tool.PIXELATE) {
			int pitch = this.swatchPitch();
			int y = ty + (20 - pitch) / 2;
			for (int i = 0; i < PALETTE.length; i++) {
				int x = this.swatchStartX() + i * pitch;
				if (this.brushColor == PALETTE[i]) {
					Draw.round(graphics, x, y, pitch, pitch, Theme.TEXT, 3);
				}
				Draw.round(graphics, x + 2, y + 2, pitch - 4, pitch - 4, PALETTE[i], 2);
				if (i == PALETTE.length - 1) {
					// The near-black swatch would vanish into the toolbar.
					Draw.outline(graphics, x + 2, y + 2, pitch - 4, pitch - 4, Theme.TEXT_DISABLED, 2);
				}
			}
		}
	}

	private int swatchPitch() {
		return this.optionsBelow ? Math.clamp((this.width - 84 - this.canvasAreaX) / PALETTE.length, 10, 16) : 16;
	}

	private int swatchStartX() {
		return this.optionsBelow ? this.canvasAreaX : this.width - 84 - PALETTE.length * 16;
	}

	private void drawCanvas(final GuiGraphicsExtractor graphics) {
		Draw.round(graphics, this.canvasAreaX, this.canvasAreaY, this.canvasAreaW, this.canvasAreaH, 0xFF101217, 5);
		Draw.outline(graphics, this.canvasAreaX, this.canvasAreaY, this.canvasAreaW, this.canvasAreaH, Theme.HAIRLINE, 5);

		if (this.canvas == null || this.canvasTexture == null || this.imgW <= 0 || this.imgH <= 0) {
			Component empty = Component.translatable("imtweakin.screenshots.none_selected");
			int ew = this.font.width(empty);
			graphics.text(this.font, empty, this.canvasAreaX + (this.canvasAreaW - ew) / 2, this.canvasAreaY + this.canvasAreaH / 2 - 4, Theme.TEXT_MUTED, false);
			return;
		}

		// Image blit
		graphics.blit(
			this.canvasTexture.textureView(), this.canvasTexture.sampler(),
			this.imgX, this.imgY, this.imgX + this.imgW, this.imgY + this.imgH,
			0.0F, 1.0F, 0.0F, 1.0F
		);
		Draw.outline(graphics, this.imgX - 1, this.imgY - 1, this.imgW + 2, this.imgH + 2, Theme.HAIRLINE, 0);

		// Live shape preview while dragging LINE / ARROW / RECT
		if (this.dragging && (this.tool == Tool.LINE || this.tool == Tool.ARROW || this.tool == Tool.RECT)) {
			int sx0 = this.toScreenX(this.dragStartX);
			int sy0 = this.toScreenY(this.dragStartY);
			int sx1 = this.toScreenX(this.dragCurX);
			int sy1 = this.toScreenY(this.dragCurY);
			if (this.tool == Tool.RECT) {
				int rx = Math.min(sx0, sx1);
				int ry = Math.min(sy0, sy1);
				int rw = Math.max(1, Math.abs(sx1 - sx0));
				int rh = Math.max(1, Math.abs(sy1 - sy0));
				Draw.outline(graphics, rx, ry, rw, rh, this.brushColor, 0);
			} else {
				drawPreviewSegment(graphics, sx0, sy0, sx1, sy1, this.brushColor);
			}
		}

		// Crop overlay
		if (this.tool == Tool.CROP && this.hasCrop) {
			int cx0 = this.toScreenX(Math.min(this.cropX0, this.cropX1));
			int cy0 = this.toScreenY(Math.min(this.cropY0, this.cropY1));
			int cx1 = this.toScreenX(Math.max(this.cropX0, this.cropX1));
			int cy1 = this.toScreenY(Math.max(this.cropY0, this.cropY1));
			int mask = 0x99000000;
			// Darken outside the crop rect
			graphics.fill(this.imgX, this.imgY, this.imgX + this.imgW, cy0, mask);
			graphics.fill(this.imgX, cy1, this.imgX + this.imgW, this.imgY + this.imgH, mask);
			graphics.fill(this.imgX, cy0, cx0, cy1, mask);
			graphics.fill(cx1, cy0, this.imgX + this.imgW, cy1, mask);

			// Rule-of-thirds guides
			int cw = cx1 - cx0;
			int ch = cy1 - cy0;
			if (cw > 24 && ch > 24) {
				int guide = 0x55FFFFFF;
				graphics.fill(cx0 + cw / 3, cy0, cx0 + cw / 3 + 1, cy1, guide);
				graphics.fill(cx0 + (cw * 2) / 3, cy0, cx0 + (cw * 2) / 3 + 1, cy1, guide);
				graphics.fill(cx0, cy0 + ch / 3, cx1, cy0 + ch / 3 + 1, guide);
				graphics.fill(cx0, cy0 + (ch * 2) / 3, cx1, cy0 + (ch * 2) / 3 + 1, guide);
			}

			// Border & corner handles
			Draw.outline(graphics, cx0, cy0, Math.max(1, cw), Math.max(1, ch), Theme.accent(), 0);
			int hs = 3;
			int[] hx = { cx0, (cx0 + cx1) / 2, cx1, cx1, cx1, (cx0 + cx1) / 2, cx0, cx0 };
			int[] hy = { cy0, cy0, cy0, (cy0 + cy1) / 2, cy1, cy1, cy1, (cy0 + cy1) / 2 };
			for (int i = 0; i < 8; i++) {
				graphics.fill(hx[i] - hs, hy[i] - hs, hx[i] + hs + 1, hy[i] + hs + 1, Theme.TEXT);
			}

			// Live pixel dimensions pill
			int pw = Math.abs(this.cropX1 - this.cropX0);
			int ph = Math.abs(this.cropY1 - this.cropY0);
			String dim = pw + " \u00D7 " + ph + " px";
			int dw = this.font.width(dim) + 8;
			int dx = Math.clamp(cx0 + (cw - dw) / 2, this.imgX + 2, Math.max(this.imgX + 2, this.imgX + this.imgW - dw - 2));
			int dy = cy0 >= this.imgY + 18 ? cy0 - 16 : cy0 + 4;
			Draw.round(graphics, dx, dy, dw, 14, 0xCC12141A, 3);
			graphics.text(this.font, dim, dx + 4, dy + 3, Theme.TEXT, false);
		}
	}

	private static void drawPreviewSegment(final GuiGraphicsExtractor graphics, final int x0, final int y0, final int x1, final int y1, final int color) {
		int steps = Math.max(1, (int) Math.ceil(Math.hypot(x1 - x0, y1 - y0)));
		for (int i = 0; i <= steps; i++) {
			int px = Math.round(x0 + (x1 - x0) * (i / (float) steps));
			int py = Math.round(y0 + (y1 - y0) * (i / (float) steps));
			graphics.fill(px - 1, py - 1, px + 1, py + 1, color);
		}
	}

	private void drawStatusBar(final GuiGraphicsExtractor graphics, final int sy) {
		String left;
		int color = Theme.TEXT_MUTED;
		if (this.statusText != null && Util.getMillis() < this.statusUntil) {
			left = this.statusText;
			color = this.statusWarning ? Theme.WARNING : Theme.TEXT;
		} else if (this.canvas != null) {
			left = this.canvas.width() + " \u00D7 " + this.canvas.height() + " px  |  "
				+ Component.translatable("imtweakin.screenshots.shortcuts").getString();
		} else {
			left = Component.translatable("imtweakin.screenshots.hint").getString();
		}
		Draw.clipped(graphics, this.font, Component.literal(left), 8, sy + 6, this.width - 16, color);
	}

	/** What to take off the size for the last position a tool can reach: a crop's edge may lie past the last pixel, a brush not. */
	private int lastPixel() {
		return this.tool == Tool.CROP ? 0 : 1;
	}

	private int toImgX(final double screenX) {
		if (this.canvas == null || this.imgW <= 0) {
			return 0;
		}
		return Math.clamp((int) Math.round((screenX - this.imgX) * this.canvas.width() / this.imgW), 0, this.canvas.width() - this.lastPixel());
	}

	private int toImgY(final double screenY) {
		if (this.canvas == null || this.imgH <= 0) {
			return 0;
		}
		return Math.clamp((int) Math.round((screenY - this.imgY) * this.canvas.height() / this.imgH), 0, this.canvas.height() - this.lastPixel());
	}

	private int toScreenX(final int imgCoordX) {
		if (this.canvas == null || this.canvas.width() <= 0) {
			return this.imgX;
		}
		return this.imgX + Math.round(imgCoordX * (float) this.imgW / this.canvas.width());
	}

	private int toScreenY(final int imgCoordY) {
		if (this.canvas == null || this.canvas.height() <= 0) {
			return this.imgY;
		}
		return this.imgY + Math.round(imgCoordY * (float) this.imgH / this.canvas.height());
	}

	private boolean overImage(final double mx, final double my) {
		return this.canvas != null && this.imgW > 0
			&& mx >= this.imgX - 6 && mx <= this.imgX + this.imgW + 6
			&& my >= this.imgY - 6 && my <= this.imgY + this.imgH + 6;
	}

	@Override
	public boolean mouseClicked(final MouseButtonEvent event, final boolean doubleClick) {
		if (this.closing) {
			return true;
		}
		if (super.mouseClicked(event, doubleClick)) {
			return true;
		}
		if (!event.isLeftMouse()) {
			return false;
		}

		double mx = event.x();
		double my = event.y();

		// Color swatch click
		if (this.tool != Tool.CROP && this.tool != Tool.PIXELATE) {
			double offset = mx - this.swatchStartX();
			int index = (int) (offset / this.swatchPitch());
			if (offset >= 0 && index < PALETTE.length && my >= this.optionsY && my < this.optionsY + 20) {
				this.brushColor = PALETTE[index];
				this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK));
				return true;
			}
		}

		// Gallery row click
		if (this.showGallery && this.sidebarW > 0 && mx < this.sidebarW && my >= TOP_BAR && my < this.height - STATUS_BAR - 32) {
			int row = (int) ((my - TOP_BAR - 4) / GALLERY_ROW);
			int idx = this.galleryScroll + row;
			if (row >= 0 && idx >= 0 && idx < this.files.size()) {
				this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK));
				Path file = this.files.get(idx);
				if ((this.canvas == null || !file.equals(this.selectedFile)) && this.mayDiscard(file)) {
					this.loadFile(file);
				}
				return true;
			}
		}

		// Canvas interaction
		if (this.overImage(mx, my) && this.canvas != null) {
			int ix = this.toImgX(mx);
			int iy = this.toImgY(my);
			this.dragging = true;
			this.dragStartX = ix;
			this.dragStartY = iy;
			this.dragLastX = ix;
			this.dragLastY = iy;
			this.dragCurX = ix;
			this.dragCurY = iy;

			switch (this.tool) {
				case CROP -> {
					this.cropHandle = this.hitCropHandle(mx, my);
					if (this.cropHandle < 0) {
						this.hasCrop = true;
						this.cropX0 = ix;
						this.cropY0 = iy;
						this.cropX1 = ix;
						this.cropY1 = iy;
					}
				}
				case BRUSH -> {
					this.canvas.beginStroke(false);
					this.canvas.brushLine(ix, iy, ix, iy, this.brushColor, this.brushSize, false);
				}
				case HIGHLIGHT -> {
					this.canvas.beginStroke(true);
					this.canvas.brushLine(ix, iy, ix, iy, this.brushColor, Math.max(12, this.brushSize * 2), true);
				}
				case PIXELATE -> {
					this.canvas.beginStroke(false);
					this.canvas.pixelateLine(ix, iy, ix, iy, Math.max(8, this.brushSize));
				}
				default -> {
					// LINE / ARROW / RECT commit on mouse release
				}
			}
			return true;
		}

		return false;
	}

	private int hitCropHandle(final double mx, final double my) {
		if (!this.hasCrop) {
			return -1;
		}
		int x0 = Math.min(this.cropX0, this.cropX1);
		int y0 = Math.min(this.cropY0, this.cropY1);
		int x1 = Math.max(this.cropX0, this.cropX1);
		int y1 = Math.max(this.cropY0, this.cropY1);
		this.cropX0 = x0;
		this.cropY0 = y0;
		this.cropX1 = x1;
		this.cropY1 = y1;

		int sx0 = this.toScreenX(x0);
		int sy0 = this.toScreenY(y0);
		int sx1 = this.toScreenX(x1);
		int sy1 = this.toScreenY(y1);
		int[] hx = { sx0, (sx0 + sx1) / 2, sx1, sx1, sx1, (sx0 + sx1) / 2, sx0, sx0 };
		int[] hy = { sy0, sy0, sy0, (sy0 + sy1) / 2, sy1, sy1, sy1, (sy0 + sy1) / 2 };
		for (int i = 0; i < 8; i++) {
			if (Math.abs(mx - hx[i]) <= 6 && Math.abs(my - hy[i]) <= 6) {
				return i;
			}
		}
		if (mx > sx0 && mx < sx1 && my > sy0 && my < sy1) {
			return 8;
		}
		return -1;
	}

	@Override
	public boolean mouseDragged(final MouseButtonEvent event, final double dx, final double dy) {
		if (this.dragging && this.canvas != null) {
			int ix = this.toImgX(event.x());
			int iy = this.toImgY(event.y());
			this.dragCurX = ix;
			this.dragCurY = iy;

			switch (this.tool) {
				case CROP -> {
					if (this.cropHandle < 0) {
						this.cropX1 = ix;
						this.cropY1 = iy;
					} else if (this.cropHandle == 8) {
						int shiftX = ix - this.dragLastX;
						int shiftY = iy - this.dragLastY;
						int w = this.cropX1 - this.cropX0;
						int h = this.cropY1 - this.cropY0;
						int nx0 = Math.clamp(this.cropX0 + shiftX, 0, Math.max(0, this.canvas.width() - w));
						int ny0 = Math.clamp(this.cropY0 + shiftY, 0, Math.max(0, this.canvas.height() - h));
						this.cropX0 = nx0;
						this.cropY0 = ny0;
						this.cropX1 = nx0 + w;
						this.cropY1 = ny0 + h;
					} else {
						if (this.cropHandle == 0 || this.cropHandle == 6 || this.cropHandle == 7) {
							this.cropX0 = ix;
						}
						if (this.cropHandle == 2 || this.cropHandle == 3 || this.cropHandle == 4) {
							this.cropX1 = ix;
						}
						if (this.cropHandle == 0 || this.cropHandle == 1 || this.cropHandle == 2) {
							this.cropY0 = iy;
						}
						if (this.cropHandle == 4 || this.cropHandle == 5 || this.cropHandle == 6) {
							this.cropY1 = iy;
						}
					}
				}
				case BRUSH -> this.canvas.brushLine(this.dragLastX, this.dragLastY, ix, iy, this.brushColor, this.brushSize, false);
				case HIGHLIGHT -> this.canvas.brushLine(this.dragLastX, this.dragLastY, ix, iy, this.brushColor, Math.max(12, this.brushSize * 2), true);
				case PIXELATE -> this.canvas.pixelateLine(this.dragLastX, this.dragLastY, ix, iy, Math.max(8, this.brushSize));
				default -> {
					// previewed live in drawCanvas
				}
			}

			this.dragLastX = ix;
			this.dragLastY = iy;
			return true;
		}
		return super.mouseDragged(event, dx, dy);
	}

	@Override
	public boolean mouseReleased(final MouseButtonEvent event) {
		if (this.dragging && this.canvas != null) {
			this.dragging = false;
			int ix = this.toImgX(event.x());
			int iy = this.toImgY(event.y());
			switch (this.tool) {
				case CROP -> {
					int w = Math.abs(this.cropX1 - this.cropX0);
					int h = Math.abs(this.cropY1 - this.cropY0);
					if (w < 4 || h < 4) {
						this.hasCrop = false;
					} else {
						int x0 = Math.min(this.cropX0, this.cropX1);
						int y0 = Math.min(this.cropY0, this.cropY1);
						this.cropX1 = Math.max(this.cropX0, this.cropX1);
						this.cropY1 = Math.max(this.cropY0, this.cropY1);
						this.cropX0 = x0;
						this.cropY0 = y0;
					}
					this.cropHandle = -1;
				}
				case BRUSH, HIGHLIGHT, PIXELATE -> this.canvas.endStroke();
				case LINE -> this.canvas.drawLine(this.dragStartX, this.dragStartY, ix, iy, this.brushColor, this.brushSize);
				case ARROW -> this.canvas.drawArrow(this.dragStartX, this.dragStartY, ix, iy, this.brushColor, this.brushSize);
				case RECT -> this.canvas.drawRect(this.dragStartX, this.dragStartY, ix, iy, this.brushColor, this.brushSize);
			}
			return true;
		}
		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseScrolled(final double x, final double y, final double scrollX, final double scrollY) {
		if (this.showGallery && this.sidebarW > 0 && x < this.sidebarW && y >= TOP_BAR) {
			this.galleryScroll -= (int) Math.signum(scrollY);
			return true;
		}
		return super.mouseScrolled(x, y, scrollX, scrollY);
	}

	@Override
	public boolean keyPressed(final KeyEvent event) {
		if (this.closing) {
			return true;
		}
		if (event.hasControlDown()) {
			if (event.key() == InputConstants.KEY_Z) {
				if (event.hasShiftDown()) {
					this.doRedo();
				} else {
					this.doUndo();
				}
				return true;
			}
			if (event.key() == InputConstants.KEY_Y) {
				this.doRedo();
				return true;
			}
			if (event.key() == InputConstants.KEY_C) {
				this.copyCurrent();
				return true;
			}
			if (event.key() == InputConstants.KEY_S) {
				this.saveCopy();
				return true;
			}
		}

		if (this.tool == Tool.CROP && this.hasCrop && (event.key() == InputConstants.KEY_RETURN || event.key() == InputConstants.KEY_NUMPADENTER)) {
			this.applyCrop();
			return true;
		}
		if (event.isEscape() && this.hasCrop) {
			this.hasCrop = false;
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public void onClose() {
		if (this.closing || !this.mayDiscard("close")) {
			return;
		}
		if (!Theme.animations() || this.openAnim.value() <= 0.0F) {
			this.minecraft.gui.setScreen(this.parent);
			return;
		}
		this.closing = true;
		this.openAnim.play(false);
	}

	@Override
	public void removed() {
		if (this.canvas != null) {
			this.canvas.close();
			this.canvas = null;
		}
		this.releaseCanvasTexture();
		super.removed();
	}
}
