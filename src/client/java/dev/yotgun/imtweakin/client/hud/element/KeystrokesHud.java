package dev.yotgun.imtweakin.client.hud.element;

import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.feature.CombatTracker;
import dev.yotgun.imtweakin.client.hud.HudModule;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Options;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/**
 * #27: movement keys, mouse buttons and jump, lit up while held. Key labels come from the actual key binds,
 * so they follow a changed layout (e.g. ZQSD).
 */
public final class KeystrokesHud extends HudModule {
	private static final int KEY = 22;
	private static final int GAP = 2;
	private static final int FULL_WIDTH = KEY * 3 + GAP * 2;
	private static final int MOUSE_WIDTH = (FULL_WIDTH - GAP) / 2;
	private static final int SPACE_HEIGHT = 10;
	private static final int IDLE = 0x80000000;
	private static final int PRESSED = 0xB0FFFFFF;

	public KeystrokesHud() {
		super(Modules.KEYSTROKES);
	}

	private static int mouseHeight() {
		return Modules.KEYSTROKES_CPS.get() ? KEY + 4 : KEY;
	}

	@Override
	protected boolean prepare(final boolean preview) {
		this.width = FULL_WIDTH;
		this.height = KEY * 2 + GAP;
		if (Modules.KEYSTROKES_MOUSE.get()) {
			this.height += GAP + mouseHeight();
		}

		if (Modules.KEYSTROKES_SPACE.get()) {
			this.height += GAP + SPACE_HEIGHT;
		}

		return true;
	}

	@Override
	protected void draw(final GuiGraphicsExtractor graphics) {
		Options options = this.minecraft.options;
		this.key(graphics, options.keyUp, KEY + GAP, 0, KEY, KEY);
		this.key(graphics, options.keyLeft, 0, KEY + GAP, KEY, KEY);
		this.key(graphics, options.keyDown, KEY + GAP, KEY + GAP, KEY, KEY);
		this.key(graphics, options.keyRight, (KEY + GAP) * 2, KEY + GAP, KEY, KEY);
		int y = KEY * 2 + GAP * 2;
		if (Modules.KEYSTROKES_MOUSE.get()) {
			int height = mouseHeight();
			this.mouse(graphics, options.keyAttack, Component.translatable("imtweakin.hud.keystrokes.lmb"), CombatTracker.leftCps(), 0, y, height);
			this.mouse(graphics, options.keyUse, Component.translatable("imtweakin.hud.keystrokes.rmb"), CombatTracker.rightCps(), MOUSE_WIDTH + GAP, y, height);
			y += height + GAP;
		}

		if (Modules.KEYSTROKES_SPACE.get()) {
			boolean down = options.keyJump.isDown();
			graphics.fill(0, y, FULL_WIDTH, y + SPACE_HEIGHT, down ? PRESSED : IDLE);
			int lineY = y + SPACE_HEIGHT / 2;
			graphics.fill(FULL_WIDTH / 4, lineY, FULL_WIDTH * 3 / 4, lineY + 1, down ? 0xFF000000 : WHITE);
		}
	}

	private void key(final GuiGraphicsExtractor graphics, final KeyMapping key, final int x, final int y, final int w, final int h) {
		boolean down = key.isDown();
		graphics.fill(x, y, x + w, y + h, down ? PRESSED : IDLE);
		this.label(graphics, key.getTranslatedKeyMessage(), x, y + (h - 8) / 2, w, down ? 0xFF000000 : WHITE);
	}

	private void mouse(final GuiGraphicsExtractor graphics, final KeyMapping key, final Component name, final int cps, final int x, final int y, final int h) {
		boolean down = key.isDown();
		int color = down ? 0xFF000000 : WHITE;
		graphics.fill(x, y, x + MOUSE_WIDTH, y + h, down ? PRESSED : IDLE);
		if (Modules.KEYSTROKES_CPS.get()) {
			this.label(graphics, name, x, y + 4, MOUSE_WIDTH, color);
			this.label(graphics, Component.translatable("imtweakin.hud.cps", cps), x, y + 14, MOUSE_WIDTH, down ? 0xFF555555 : GRAY);
		} else {
			this.label(graphics, name, x, y + (h - 8) / 2, MOUSE_WIDTH, color);
		}
	}

	/** Centred text, shrunk to fit if a key name is too long for its box (e.g. "Left Shift"). */
	private void label(final GuiGraphicsExtractor graphics, final Component text, final int x, final int y, final int w, final int color) {
		int textWidth = this.font().width(text);
		int room = w - 4;
		boolean shadow = color == WHITE;
		if (textWidth <= room) {
			graphics.text(this.font(), text, x + (w - textWidth) / 2, y, color, shadow);
			return;
		}

		float scale = (float) room / textWidth;
		graphics.pose().pushMatrix();
		graphics.pose().translate(x + 2, y + 4 - 4 * scale);
		graphics.pose().scale(scale);
		graphics.text(this.font(), text, 0, 0, color, shadow);
		graphics.pose().popMatrix();
	}
}
