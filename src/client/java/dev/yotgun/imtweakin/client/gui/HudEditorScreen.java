package dev.yotgun.imtweakin.client.gui;

import dev.yotgun.imtweakin.client.config.ConfigManager;
import dev.yotgun.imtweakin.client.config.HudPosition;
import dev.yotgun.imtweakin.client.hud.HudManager;
import dev.yotgun.imtweakin.client.hud.HudManager.Bounds;
import dev.yotgun.imtweakin.client.hud.HudModule;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/**
 * #41: drag HUD elements to move them, scroll over one to resize it, right-click to put it back.
 * In a world the game stays visible behind the editor, so elements can be placed against the real view.
 */
public final class HudEditorScreen extends Screen {
	private static final int SNAP = 4;
	private static final double SCALE_STEP = 0.1;

	private final @Nullable Screen lastScreen;
	private final List<Placed> placed = new ArrayList<>();
	private @Nullable Placed dragging;
	private double grabX;
	private double grabY;
	private boolean snappedX;
	private boolean snappedY;

	public HudEditorScreen(final @Nullable Screen lastScreen) {
		super(Component.translatable("imtweakin.gui.hud_layout"));
		this.lastScreen = lastScreen;
	}

	@Override
	protected void init() {
		this.addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> this.onClose())
			.bounds(this.width / 2 - 50, this.height / 2 - 32, 100, 20)
			.build());
	}

	@Override
	public void extractBackground(final GuiGraphicsExtractor graphics) {
		// In a world, show the game as it is (no blur) so elements can be lined up with the real HUD.
		if (this.minecraft.level == null) {
			super.extractBackground(graphics);
		}
	}

	@Override
	public void extractRenderState(final GuiGraphicsExtractor graphics) {
		this.layoutElements();
		int mouseX = graphics.mouseX();
		int mouseY = graphics.mouseY();
		Placed hovered = this.dragging != null ? this.dragging : this.elementAt(mouseX, mouseY);
		if (this.dragging != null) {
			if (this.snappedX) {
				graphics.fill(this.width / 2, 0, this.width / 2 + 1, this.height, 0x80FFFFFF);
			}

			if (this.snappedY) {
				graphics.fill(0, this.height / 2, this.width, this.height / 2 + 1, 0x80FFFFFF);
			}
		}

		for (Placed element : this.placed) {
			Bounds bounds = element.bounds;
			graphics.fill(Math.round(bounds.x()), Math.round(bounds.y()), Math.round(bounds.x() + bounds.w()), Math.round(bounds.y() + bounds.h()), 0x30FFFFFF);
			HudManager.draw(graphics, element.element, bounds);
			graphics.outline(
				Math.round(bounds.x()) - 1, Math.round(bounds.y()) - 1, Math.round(bounds.w()) + 2, Math.round(bounds.h()) + 2,
				element == hovered ? 0xFFFFFFFF : 0x80FFFFFF
			);
		}

		if (hovered != null && this.dragging == null) {
			graphics.setTooltipForNextFrame(this.font, hovered.element.module().displayName(), mouseX, mouseY);
		}

		graphics.centeredText(this.font, this.title, this.width / 2, 8, 0xFFFFFFFF);
		Component hint = this.placed.isEmpty() ? Component.translatable("imtweakin.gui.hud_layout.empty") : Component.translatable("imtweakin.gui.hud_layout.hint");
		graphics.centeredText(this.font, hint, this.width / 2, 20, 0xFFAAAAAA);
		super.extractRenderState(graphics);
	}

	@Override
	public boolean mouseClicked(final MouseButtonEvent event, final boolean doubleClick) {
		if (super.mouseClicked(event, doubleClick)) {
			return true;
		}

		this.layoutElements();
		Placed element = this.elementAt(event.x(), event.y());
		if (element == null) {
			return false;
		}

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
		double freeX = this.width - bounds.w();
		double freeY = this.height - bounds.h();
		double left = this.snap(event.x() - this.grabX, bounds.w(), this.width, true);
		double top = this.snap(event.y() - this.grabY, bounds.h(), this.height, false);
		this.dragging.element.position().set(freeX <= 0.0 ? 0.0 : left / freeX, freeY <= 0.0 ? 0.0 : top / freeY);
		return true;
	}

	@Override
	public boolean mouseReleased(final MouseButtonEvent event) {
		if (this.dragging != null) {
			this.dragging = null;
			this.snappedX = false;
			this.snappedY = false;
			return true;
		}

		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseScrolled(final double x, final double y, final double scrollX, final double scrollY) {
		this.layoutElements();
		Placed element = this.dragging != null ? this.dragging : this.elementAt(x, y);
		if (element == null || scrollY == 0.0) {
			return super.mouseScrolled(x, y, scrollX, scrollY);
		}

		HudPosition position = element.element.position();
		double scale = position.scale() + Math.signum(scrollY) * SCALE_STEP;
		position.setScale(Math.round(scale * 20.0) / 20.0);
		return true;
	}

	@Override
	public void onClose() {
		ConfigManager.save();
		this.minecraft.gui.setScreen(this.lastScreen);
	}

	/** Snaps to the screen edges and centre when within a few pixels. */
	private double snap(final double start, final double size, final int screen, final boolean horizontal) {
		boolean centred = Math.abs(start + size / 2.0 - screen / 2.0) < SNAP;
		if (horizontal) {
			this.snappedX = centred;
		} else {
			this.snappedY = centred;
		}

		if (centred) {
			return (screen - size) / 2.0;
		}

		if (Math.abs(start) < SNAP) {
			return 0.0;
		}

		if (Math.abs(start + size - screen) < SNAP) {
			return screen - size;
		}

		return Math.clamp(start, 0.0, Math.max(0.0, screen - size));
	}

	private void layoutElements() {
		this.placed.clear();
		for (HudModule element : HudManager.elements()) {
			if (element.module().enabled()) {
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
}
