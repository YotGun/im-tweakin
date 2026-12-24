package dev.yotgun.imtweakin.client.gui.ui;

import com.mojang.blaze3d.platform.cursor.CursorTypes;
import dev.yotgun.imtweakin.client.config.ColorSetting;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * A colour picker that pops up next to the swatch that opened it, instead of a separate screen: a
 * saturation/brightness square, a hue strip, an opacity strip (for colours that can be see-through), the 16 dye
 * colours and a hex box. Every change applies live, so the result is visible right away. Click outside or press
 * Esc to close it.
 */
public final class ColorPicker implements Popup {
	private static final int PAD = 8;
	private static final int INNER = 143;
	private static final int SV_W = 129;
	private static final int SV_H = 64;
	private static final int HUE_W = 10;
	private static final int BAR_H = 6;
	private static final int CELL = 8;
	private static final int ROW_H = 14;
	private static final List<Preset> PRESETS = List.of(
		new Preset(0xF9FFFE, "white"), new Preset(0x9D9D97, "light_gray"), new Preset(0x474F52, "gray"), new Preset(0x1D1D21, "black"),
		new Preset(0x835432, "brown"), new Preset(0xB02E26, "red"), new Preset(0xF9801D, "orange"), new Preset(0xFED83D, "yellow"),
		new Preset(0x80C71F, "lime"), new Preset(0x5E7C16, "green"), new Preset(0x169C9C, "cyan"), new Preset(0x3AB3DA, "light_blue"),
		new Preset(0x3C44AA, "blue"), new Preset(0x8932B8, "purple"), new Preset(0xC74EBD, "magenta"), new Preset(0xF38BAA, "pink")
	);

	private record Preset(int rgb, String dye) {
		Component name() {
			return Component.translatable("color.minecraft." + this.dye);
		}
	}

	private enum Area { NONE, SATURATION_VALUE, HUE, ALPHA }

	private final Font font = Minecraft.getInstance().font;
	private final ColorSetting setting;
	private final TextField hex;
	private final ButtonWidget reset;
	private final int x;
	private final int y;
	private final int width;
	private final int height;
	private final Tween openAnim = new Tween(0.14F);
	private boolean closing;
	private float hue;
	private float saturation;
	private float value;
	private int alpha;
	private Area dragging = Area.NONE;
	private boolean syncing;
	private int palette = -1;

	/** Opens below the anchor (or above it if there's no room), kept inside {@code bounds}. */
	public ColorPicker(final ColorSetting setting, final int anchorX, final int anchorY, final int anchorW, final int anchorH,
		final int boundsX, final int boundsY, final int boundsW, final int boundsH) {
		this.setting = setting;
		this.hex = new TextField(Component.translatable("imtweakin.gui.color.hex"), 9);
		this.hex.setResponder(this::onHexTyped);
		this.reset = new ButtonWidget(Component.translatable("imtweakin.gui.color.default"), ButtonWidget.Style.GHOST, this::resetToDefault);
		this.reset.setHeight(ROW_H);
		int minBottomInner = ROW_H + 4 + 54 + 4 + this.reset.getWidth();
		int inner = Math.min(Math.max(INNER, minBottomInner), Math.max(INNER, boundsW - PAD * 2 - 4));
		this.width = inner + PAD * 2;
		this.height = PAD + SV_H + 4 + (setting.hasAlpha() ? BAR_H + 4 : 0) + 4 + CELL + 6 + ROW_H + PAD;
		int px = anchorX + anchorW - this.width;
		int py = anchorY + anchorH + 3;
		if (py + this.height > boundsY + boundsH) {
			py = anchorY - this.height - 3;
		}

		this.x = Math.clamp(px, boundsX + 2, Math.max(boundsX + 2, boundsX + boundsW - this.width - 2));
		this.y = Math.clamp(py, boundsY + 2, Math.max(boundsY + 2, boundsY + boundsH - this.height - 2));

		int rowY = this.y + this.height - PAD - ROW_H;
		int hexX = this.x + PAD + ROW_H + 4;
		int maxResetW = Math.max(24, this.width - PAD * 2 - ROW_H - 4 - 44 - 4);
		if (this.reset.getWidth() > maxResetW) {
			this.reset.setWidth(maxResetW);
		}
		this.reset.setPosition(this.x + this.width - PAD - this.reset.getWidth(), rowY);
		this.hex.place(hexX, rowY, Math.max(40, this.reset.getX() - 4 - hexX), ROW_H);

		this.load(setting.get());
		this.openAnim.restart();
	}

	public boolean isInside(final double mouseX, final double mouseY) {
		return Draw.inside(mouseX, mouseY, this.x, this.y, this.width, this.height);
	}

	// ---- Colour state ----

	private void load(final int argb) {
		float[] hsv = toHsv(argb);
		// Keep the hue when the colour has none (grey), so dragging back out of grey doesn't jump to red.
		if (hsv[1] > 0.0F && hsv[2] > 0.0F) {
			this.hue = hsv[0];
		}

		this.saturation = hsv[1];
		this.value = hsv[2];
		this.alpha = this.setting.hasAlpha() ? argb >>> 24 : 0xFF;
		this.syncHex();
	}

	private int color() {
		return (this.alpha << 24) | (hsv(this.hue, this.saturation, this.value) & 0xFFFFFF);
	}

	private void apply() {
		this.setting.set(this.color());
		this.syncHex();
	}

	private void syncHex() {
		this.syncing = true;
		this.hex.setValue(ColorSetting.toHex(this.color(), this.setting.hasAlpha()));
		this.syncing = false;
	}

	private void onHexTyped(final String text) {
		if (this.syncing) {
			return;
		}

		Integer parsed = ColorSetting.parseHex(text, this.alpha);
		if (parsed != null) {
			int argb = this.setting.hasAlpha() ? parsed : parsed | 0xFF000000;
			this.setting.set(argb);
			float[] hsv = toHsv(argb);
			if (hsv[1] > 0.0F && hsv[2] > 0.0F) {
				this.hue = hsv[0];
			}

			this.saturation = hsv[1];
			this.value = hsv[2];
			this.alpha = argb >>> 24;
		}
	}

	private void resetToDefault() {
		this.setting.reset();
		this.load(this.setting.get());
	}

	// ---- Layout ----

	private int svX() {
		return this.x + PAD;
	}

	private int svY() {
		return this.y + PAD;
	}

	private int hueX() {
		return this.x + PAD + INNER - HUE_W;
	}

	private int alphaY() {
		return this.svY() + SV_H + 4;
	}

	private int presetsY() {
		return this.alphaY() + (this.setting.hasAlpha() ? BAR_H + 4 : 0) + 4;
	}

	// ---- Drawing ----

	@Override
	public void close() {
		if (!this.closing) {
			this.closing = true;
			this.dragging = Area.NONE;
			this.hex.setFocused(false);
			this.reset.setFocused(false);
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

		int svX = this.svX();
		int svY = this.svY();
		// Render SV square in 4px gradient bands (33 calls instead of 129) — identical visual smoothness, 4x less CPU overhead.
		int step = 4;
		for (int i = 0; i < SV_W; i += step) {
			int w = Math.min(step, SV_W - i);
			float sat = (i + w * 0.5F) / SV_W;
			int top = hsv(this.hue, sat, 1.0F);
			graphics.fillGradient(svX + i, svY, svX + i + w, svY + SV_H, top, 0xFF000000);
		}

		int markX = svX + Math.round(this.saturation * (SV_W - 1));
		int markY = svY + Math.round((1.0F - this.value) * (SV_H - 1));
		ring(graphics, markX, markY);

		int hueX = this.hueX();
		for (int i = 0; i < 6; i++) {
			int top = svY + i * SV_H / 6;
			int bottom = svY + (i + 1) * SV_H / 6;
			graphics.fillGradient(hueX, top, hueX + HUE_W, bottom, hsv(i / 6.0F, 1.0F, 1.0F), hsv((i + 1) / 6.0F, 1.0F, 1.0F));
		}

		int hueMark = svY + Math.round(this.hue * (SV_H - 1));
		graphics.fill(hueX - 1, hueMark - 2, hueX + HUE_W + 1, hueMark + 2, 0xFF000000);
		graphics.fill(hueX - 1, hueMark - 1, hueX + HUE_W + 1, hueMark + 1, 0xFFFFFFFF);

		if (this.setting.hasAlpha()) {
			int barY = this.alphaY();
			Draw.checkerboard(graphics, svX, barY, INNER, BAR_H, 3);
			int rgb = this.color() & 0xFFFFFF;
			int aStep = 5;
			for (int i = 0; i < INNER; i += aStep) {
				int w = Math.min(aStep, INNER - i);
				int a = Math.round((i + w * 0.5F) * 255.0F / INNER);
				graphics.fill(svX + i, barY, svX + i + w, barY + BAR_H, (a << 24) | rgb);
			}

			int alphaMark = svX + Math.round(this.alpha / 255.0F * (INNER - 1));
			graphics.fill(alphaMark - 2, barY - 1, alphaMark + 2, barY + BAR_H + 1, 0xFF000000);
			graphics.fill(alphaMark - 1, barY - 1, alphaMark + 1, barY + BAR_H + 1, 0xFFFFFFFF);
		}

		int presetsY = this.presetsY();
		int current = this.color() & 0xFFFFFF;
		for (int i = 0; i < PRESETS.size(); i++) {
			Preset preset = PRESETS.get(i);
			int cellX = svX + i * (CELL + 1);
			graphics.fill(cellX, presetsY, cellX + CELL, presetsY + CELL, 0xFF000000 | preset.rgb());
			boolean hovered = Draw.inside(mouseX, mouseY, cellX, presetsY, CELL, CELL);
			if (hovered || this.palette == i || preset.rgb() == current) {
				Draw.outline(graphics, cellX - 1, presetsY - 1, CELL + 2, CELL + 2, hovered ? 0xFFFFFFFF : 0xAAFFFFFF, 0);
			}

			if (hovered) {
				Tooltips.show(graphics, preset.name());
				graphics.requestCursor(CursorTypes.POINTING_HAND);
			}
		}

		int rowY = this.y + this.height - PAD - ROW_H;
		ColorSwatch.drawSwatch(graphics, svX, rowY, ROW_H, ROW_H, this.color(), this.setting.hasAlpha());
		this.hex.extractRenderState(graphics);
		if (this.hex.isFocused() && !this.hex.getValue().matches("#?[0-9a-fA-F]*")) {
			// Not a colour, whatever comes next: say so. A code that's just not finished yet is fine.
			Draw.outline(graphics, this.hex.fieldX(), this.hex.fieldY(), this.hex.fieldWidth(), ROW_H, Theme.DANGER, 2);
		}
		this.reset.extractRenderState(graphics);

		if (this.dragging != Area.NONE || this.areaAt(mouseX, mouseY) != Area.NONE) {
			graphics.requestCursor(CursorTypes.CROSSHAIR);
		}
	}

	/** A small ring, readable on both light and dark colours. */
	private static void ring(final GuiGraphicsExtractor graphics, final int cx, final int cy) {
		Draw.outline(graphics, cx - 3, cy - 3, 7, 7, 0xFF000000, 1);
		Draw.outline(graphics, cx - 2, cy - 2, 5, 5, 0xFFFFFFFF, 0);
	}

	// ---- Input ----

	private Area areaAt(final double mouseX, final double mouseY) {
		if (Draw.inside(mouseX, mouseY, this.svX(), this.svY(), SV_W, SV_H)) {
			return Area.SATURATION_VALUE;
		}

		if (Draw.inside(mouseX, mouseY, this.hueX() - 1, this.svY(), HUE_W + 2, SV_H)) {
			return Area.HUE;
		}

		if (this.setting.hasAlpha() && Draw.inside(mouseX, mouseY, this.svX(), this.alphaY() - 1, INNER, BAR_H + 2)) {
			return Area.ALPHA;
		}

		return Area.NONE;
	}

	private void dragTo(final double mouseX, final double mouseY) {
		switch (this.dragging) {
			case SATURATION_VALUE -> {
				this.saturation = (float) Math.clamp((mouseX - this.svX()) / (SV_W - 1), 0.0, 1.0);
				this.value = 1.0F - (float) Math.clamp((mouseY - this.svY()) / (SV_H - 1), 0.0, 1.0);
			}
			case HUE -> this.hue = (float) Math.clamp((mouseY - this.svY()) / (SV_H - 1), 0.0, 1.0);
			case ALPHA -> this.alpha = (int) Math.round(Math.clamp((mouseX - this.svX()) / (INNER - 1), 0.0, 1.0) * 255.0);
			case NONE -> {
				return;
			}
		}

		this.apply();
	}

	/** Returns {@code false} when the click was outside, which means "close". */
	public boolean mouseClicked(final MouseButtonEvent event, final boolean doubleClick) {
		if (!this.isInside(event.x(), event.y())) {
			return false;
		}

		this.hex.setFocused(false);
		this.reset.setFocused(false);
		if (this.hex.mouseClicked(event, doubleClick)) {
			this.hex.setFocused(true);
			return true;
		}

		// Leaving the hex field half typed goes back to showing the colour it still is.
		this.syncHex();
		if (this.reset.mouseClicked(event, doubleClick)) {
			return true;
		}

		int presetsY = this.presetsY();
		for (int i = 0; i < PRESETS.size(); i++) {
			int cellX = this.svX() + i * (CELL + 1);
			if (Draw.inside(event.x(), event.y(), cellX, presetsY, CELL, CELL)) {
				this.load((this.alpha << 24) | PRESETS.get(i).rgb());
				this.apply();
				return true;
			}
		}

		this.dragging = this.areaAt(event.x(), event.y());
		this.dragTo(event.x(), event.y());
		return true;
	}

	public void mouseDragged(final MouseButtonEvent event) {
		if (this.dragging != Area.NONE) {
			this.dragTo(event.x(), event.y());
		} else if (this.hex.isFocused()) {
			this.hex.mouseDragged(event, 0, 0);
		}
	}

	public void mouseReleased(final MouseButtonEvent event) {
		this.dragging = Area.NONE;
	}

	/** Returns {@code true} if the picker used the key (Esc is left to the screen, which closes the picker). */
	public boolean keyPressed(final KeyEvent event) {
		if (event.key() == com.mojang.blaze3d.platform.InputConstants.KEY_TAB) {
			if (this.hex.isFocused()) {
				this.hex.setFocused(false);
				this.syncHex();
				this.reset.setFocused(true);
				this.palette = -1;
			} else if (this.reset.isFocused()) {
				this.reset.setFocused(false);
				this.palette = 0;
			} else {
				this.hex.setFocused(true);
				this.reset.setFocused(false);
				this.palette = -1;
			}
			return true;
		}
		if (this.reset.isFocused() && this.reset.keyPressed(event)) {
			return true;
		}
		if (!this.hex.isFocused()) {
			if (event.isLeft() || event.isRight()) {
				if (this.palette < 0) {
					this.palette = event.isLeft() ? PRESETS.size() - 1 : 0;
				} else {
					this.palette = Math.floorMod(this.palette + (event.isLeft() ? -1 : 1), PRESETS.size());
				}
				this.reset.setFocused(false);
				this.load((this.alpha << 24) | PRESETS.get(this.palette).rgb());
				this.apply();
				return true;
			}
			if (this.setting.hasAlpha() && (event.isUp() || event.isDown())) {
				this.alpha = Math.clamp(this.alpha + (event.isUp() ? 1 : -1) * (event.hasShiftDown() ? 16 : 1), 0, 255);
				this.apply();
				return true;
			}
			if (event.key() == com.mojang.blaze3d.platform.InputConstants.KEY_R) {
				this.resetToDefault();
				return true;
			}
		}
		if (this.hex.isFocused() && !event.isEscape()) {
			if (event.isConfirmation()) {
				this.hex.setFocused(false);
				this.syncHex();
				return true;
			}

			return this.hex.keyPressed(event);
		}

		return false;
	}

	public boolean charTyped(final CharacterEvent event) {
		if (!this.hex.isFocused()) {
			int cp = event.codepoint();
			boolean hexChar = cp == '#' || (cp >= '0' && cp <= '9') || (cp >= 'a' && cp <= 'f') || (cp >= 'A' && cp <= 'F');
			if (!hexChar) {
				return false;
			}
			this.reset.setFocused(false);
			this.hex.setFocused(true);
			this.hex.setValue("");
		}

		return this.hex.charTyped(event);
	}

	// ---- Colour maths (no java.awt on the client) ----

	/** HSV (each 0–1) to opaque RGB. */
	public static int hsv(final float h, final float s, final float v) {
		float hh = (h - (float) Math.floor(h)) * 6.0F;
		int sector = (int) hh % 6;
		float f = hh - (int) hh;
		float p = v * (1.0F - s);
		float q = v * (1.0F - f * s);
		float t = v * (1.0F - (1.0F - f) * s);
		float r;
		float g;
		float b;
		switch (sector) {
			case 0 -> { r = v; g = t; b = p; }
			case 1 -> { r = q; g = v; b = p; }
			case 2 -> { r = p; g = v; b = t; }
			case 3 -> { r = p; g = q; b = v; }
			case 4 -> { r = t; g = p; b = v; }
			default -> { r = v; g = p; b = q; }
		}

		return 0xFF000000 | Math.round(r * 255.0F) << 16 | Math.round(g * 255.0F) << 8 | Math.round(b * 255.0F);
	}

	/** RGB to {hue, saturation, value}, each 0–1. */
	public static float[] toHsv(final int rgb) {
		float r = ((rgb >> 16) & 0xFF) / 255.0F;
		float g = ((rgb >> 8) & 0xFF) / 255.0F;
		float b = (rgb & 0xFF) / 255.0F;
		float max = Math.max(r, Math.max(g, b));
		float min = Math.min(r, Math.min(g, b));
		float delta = max - min;
		float h;
		if (delta == 0.0F) {
			h = 0.0F;
		} else if (max == r) {
			h = ((g - b) / delta) / 6.0F;
		} else if (max == g) {
			h = ((b - r) / delta + 2.0F) / 6.0F;
		} else {
			h = ((r - g) / delta + 4.0F) / 6.0F;
		}

		if (h < 0.0F) {
			h += 1.0F;
		}

		return new float[] {h, max == 0.0F ? 0.0F : delta / max, max};
	}
}
