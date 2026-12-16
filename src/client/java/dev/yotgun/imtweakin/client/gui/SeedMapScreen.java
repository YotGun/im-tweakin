package dev.yotgun.imtweakin.client.gui;

import dev.yotgun.imtweakin.client.config.ConfigManager;
import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.feature.WorldOverlays;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalLong;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

/**
 * #39: a built-in slime chunk map for a seed, like the slime chunk finder on Chunkbase but offline.
 * Drag to move around, scroll to zoom, hover a chunk to see where it is.
 *
 * <p>In singleplayer it uses the world's own seed. Elsewhere it uses the seed typed in at the top, which is
 * the same setting the in-world slime chunk overlay uses.
 */
public final class SeedMapScreen extends Screen {
	private static final int SLIME = 0xFF6FBF5A;
	private static final int SLIME_HOVER = 0xFF9BE58A;
	private static final int GRID = 0x22FFFFFF;
	private static final int AXIS = 0x66FFFFFF;
	private static final int MIN_CELL = 3;
	private static final int MAX_CELL = 24;

	private final @Nullable Screen lastScreen;
	private int cell = 8;
	/** The chunk at the middle of the map, in chunk units (fractional while dragging). */
	private double centerX;
	private double centerZ;
	private boolean dragging;
	private int mapLeft;
	private int mapTop;
	private int mapRight;
	private int mapBottom;

	public SeedMapScreen(final @Nullable Screen lastScreen) {
		super(Component.translatable("imtweakin.gui.seed_map"));
		this.lastScreen = lastScreen;
		this.centerOnPlayer();
	}

	private void centerOnPlayer() {
		if (this.minecraft != null && this.minecraft.player != null) {
			this.centerX = this.minecraft.player.getX() / 16.0;
			this.centerZ = this.minecraft.player.getZ() / 16.0;
		} else {
			this.centerX = 0.0;
			this.centerZ = 0.0;
		}
	}

	@Override
	protected void init() {
		if (this.minecraft.player != null && this.centerX == 0.0 && this.centerZ == 0.0) {
			this.centerOnPlayer();
		}

		this.mapLeft = 12;
		this.mapTop = 48;
		this.mapRight = this.width - 12;
		this.mapBottom = this.height - 34;

		if (this.minecraft.getSingleplayerServer() == null) {
			EditBox seed = new EditBox(this.font, this.width / 2 - 100, 22, 200, 20, Component.translatable("imtweakin.setting.chunk_borders.seed"));
			seed.setMaxLength(32);
			seed.setValue(Modules.CHUNK_BORDERS_SEED.get());
			seed.setHint(Component.translatable("imtweakin.setting.chunk_borders.seed.hint"));
			seed.setResponder(Modules.CHUNK_BORDERS_SEED::set);
			this.addRenderableWidget(seed);
		}

		int buttonY = this.height - 27;
		this.addRenderableWidget(Button.builder(Component.translatable("imtweakin.gui.seed_map.center"), button -> this.centerOnPlayer())
			.bounds(this.width / 2 - 154, buttonY, 150, 20)
			.build()).active = this.minecraft.player != null;
		this.addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> this.onClose())
			.bounds(this.width / 2 + 4, buttonY, 150, 20)
			.build());
	}

	@Override
	public void extractRenderState(final GuiGraphicsExtractor graphics) {
		super.extractRenderState(graphics);
		graphics.centeredText(this.font, this.title, this.width / 2, 8, 0xFFFFFFFF);
		OptionalLong seed = WorldOverlays.seed();
		if (this.minecraft.getSingleplayerServer() != null) {
			graphics.centeredText(this.font, Component.translatable("imtweakin.gui.seed_map.world_seed"), this.width / 2, 28, 0xFFAAAAAA);
		}

		graphics.fill(this.mapLeft, this.mapTop, this.mapRight, this.mapBottom, 0xC0000000);
		graphics.outline(this.mapLeft - 1, this.mapTop - 1, this.mapRight - this.mapLeft + 2, this.mapBottom - this.mapTop + 2, 0xFF7F7F7F);
		if (seed.isEmpty()) {
			graphics.centeredText(this.font, Component.translatable("imtweakin.gui.seed_map.no_seed"), this.width / 2, (this.mapTop + this.mapBottom) / 2 - 4, 0xFFAAAAAA);
			return;
		}

		int mouseX = graphics.mouseX();
		int mouseY = graphics.mouseY();
		boolean mouseInMap = this.inMap(mouseX, mouseY);
		int hoverX = this.chunkAtX(mouseX);
		int hoverZ = this.chunkAtZ(mouseY);
		long seedValue = seed.getAsLong();

		graphics.enableScissor(this.mapLeft, this.mapTop, this.mapRight, this.mapBottom);
		int firstX = this.chunkAtX(this.mapLeft);
		int lastX = this.chunkAtX(this.mapRight);
		int firstZ = this.chunkAtZ(this.mapTop);
		int lastZ = this.chunkAtZ(this.mapBottom);
		for (int cx = firstX; cx <= lastX; cx++) {
			int x = this.screenX(cx);
			for (int cz = firstZ; cz <= lastZ; cz++) {
				if (WorldOverlays.isSlimeChunk(seedValue, cx, cz)) {
					int z = this.screenY(cz);
					boolean hovered = mouseInMap && cx == hoverX && cz == hoverZ;
					graphics.fill(x, z, x + this.cell, z + this.cell, hovered ? SLIME_HOVER : SLIME);
				}
			}
		}

		if (this.cell >= 6) {
			for (int cx = firstX; cx <= lastX + 1; cx++) {
				int x = this.screenX(cx);
				graphics.fill(x, this.mapTop, x + 1, this.mapBottom, cx == 0 ? AXIS : GRID);
			}

			for (int cz = firstZ; cz <= lastZ + 1; cz++) {
				int z = this.screenY(cz);
				graphics.fill(this.mapLeft, z, this.mapRight, z + 1, cz == 0 ? AXIS : GRID);
			}
		}

		if (mouseInMap) {
			int x = this.screenX(hoverX);
			int z = this.screenY(hoverZ);
			graphics.outline(x, z, this.cell + 1, this.cell + 1, 0xFFFFFFFF);
		}

		if (this.minecraft.player != null) {
			int px = this.mapCenterX() + (int) Math.round((this.minecraft.player.getX() / 16.0 - this.centerX) * this.cell);
			int pz = this.mapCenterY() + (int) Math.round((this.minecraft.player.getZ() / 16.0 - this.centerZ) * this.cell);
			graphics.fill(px - 3, pz - 3, px + 3, pz + 3, 0xFF000000);
			graphics.fill(px - 2, pz - 2, px + 2, pz + 2, 0xFFFFFFFF);
		}

		graphics.disableScissor();

		if (mouseInMap && !this.dragging) {
			List<Component> lines = new ArrayList<>();
			lines.add(Component.translatable("imtweakin.gui.seed_map.chunk", hoverX, hoverZ));
			lines.add(Component.translatable("imtweakin.gui.seed_map.blocks", hoverX * 16, hoverZ * 16, hoverX * 16 + 15, hoverZ * 16 + 15).withColor(0xFFAAAAAA));
			if (WorldOverlays.isSlimeChunk(seedValue, hoverX, hoverZ)) {
				lines.add(Component.translatable("imtweakin.gui.seed_map.slime").withColor(SLIME_HOVER));
			}

			graphics.setComponentTooltipForNextFrame(this.font, lines, mouseX, mouseY);
		}
	}

	private int mapCenterX() {
		return (this.mapLeft + this.mapRight) / 2;
	}

	private int mapCenterY() {
		return (this.mapTop + this.mapBottom) / 2;
	}

	private int screenX(final int chunkX) {
		return this.mapCenterX() + (int) Math.floor((chunkX - this.centerX) * this.cell);
	}

	private int screenY(final int chunkZ) {
		return this.mapCenterY() + (int) Math.floor((chunkZ - this.centerZ) * this.cell);
	}

	private int chunkAtX(final double screenX) {
		return Mth.floor(this.centerX + (screenX - this.mapCenterX()) / this.cell);
	}

	private int chunkAtZ(final double screenY) {
		return Mth.floor(this.centerZ + (screenY - this.mapCenterY()) / this.cell);
	}

	private boolean inMap(final double x, final double y) {
		return x >= this.mapLeft && x < this.mapRight && y >= this.mapTop && y < this.mapBottom;
	}

	@Override
	public boolean mouseClicked(final MouseButtonEvent event, final boolean doubleClick) {
		if (super.mouseClicked(event, doubleClick)) {
			return true;
		}

		if (event.button() == 0 && this.inMap(event.x(), event.y())) {
			this.dragging = true;
			this.setFocused(null);
			return true;
		}

		return false;
	}

	@Override
	public boolean mouseDragged(final MouseButtonEvent event, final double dx, final double dy) {
		if (this.dragging) {
			this.centerX -= dx / this.cell;
			this.centerZ -= dy / this.cell;
			return true;
		}

		return super.mouseDragged(event, dx, dy);
	}

	@Override
	public boolean mouseReleased(final MouseButtonEvent event) {
		this.dragging = false;
		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseScrolled(final double x, final double y, final double scrollX, final double scrollY) {
		if (!this.inMap(x, y) || scrollY == 0.0) {
			return super.mouseScrolled(x, y, scrollX, scrollY);
		}

		// Zoom around the cursor: keep the chunk under it where it is.
		double chunkX = this.centerX + (x - this.mapCenterX()) / this.cell;
		double chunkZ = this.centerZ + (y - this.mapCenterY()) / this.cell;
		this.cell = Math.clamp(this.cell + (scrollY > 0 ? 1 : -1) * Math.max(1, this.cell / 6), MIN_CELL, MAX_CELL);
		this.centerX = chunkX - (x - this.mapCenterX()) / this.cell;
		this.centerZ = chunkZ - (y - this.mapCenterY()) / this.cell;
		return true;
	}

	@Override
	public void onClose() {
		this.minecraft.gui.setScreen(this.lastScreen);
	}

	@Override
	public void removed() {
		super.removed();
		ConfigManager.save();
	}
}
