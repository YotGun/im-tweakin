package dev.yotgun.imtweakin.client.hud.element;

import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.feature.CombatTracker;
import dev.yotgun.imtweakin.client.gui.ui.Anim;
import dev.yotgun.imtweakin.client.gui.ui.Draw;
import dev.yotgun.imtweakin.client.gui.ui.Theme;
import dev.yotgun.imtweakin.client.hud.HudModule;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Options;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/**
 * #27: movement keys, mouse buttons and jump, lit up in the accent colour while held. Key labels come from the
 * actual key binds, so they follow a changed layout (e.g. ZQSD). Each key is its own small chip in the shared
 * HUD style.
 */
public final class KeystrokesHud extends HudModule {
	private static final int KEY = 20;
	private static final int GAP = 2;
	private static final int FULL_WIDTH = KEY * 3 + GAP * 2;
	private static final int MOUSE_WIDTH = (FULL_WIDTH - GAP) / 2;
	private static final int SPACE_HEIGHT = 10;
	/** Without HUD backgrounds the keys still need a box to read as keys, so they get vanilla's dark one. */
	private static final int PLAIN_IDLE = 0x80000000;

	/** How lit each key is, so presses flash in and fade out instead of blinking. */
	private final Map<KeyMapping, Anim> lit = new IdentityHashMap<>();

	public KeystrokesHud() {
		super(Modules.KEYSTROKES);
	}

	@Override
	protected boolean wantsBackground() {
		return false;
	}

	private static int mouseHeight() {
		return Modules.KEYSTROKES_CPS.get() ? KEY + 4 : KEY;
	}

	@Override
	protected boolean endsWithText() {
		return false;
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
			float t = this.box(graphics, options.keyJump, 0, y, FULL_WIDTH, SPACE_HEIGHT);
			int lineY = y + SPACE_HEIGHT / 2 - 1;
			Draw.round(graphics, FULL_WIDTH / 4, lineY, FULL_WIDTH / 2, 2, Theme.mix(LABEL, Theme.onAccent(), t), 1);
		}
	}

	/** Draws the chip of a key and returns how lit it is (0 to 1). */
	private float box(final GuiGraphicsExtractor graphics, final KeyMapping key, final int x, final int y, final int w, final int h) {
		Anim anim = this.lit.computeIfAbsent(key, k -> new Anim(30.0F));
		// Light up at once and fade out gently, like a key cap's backlight.
		boolean down = key.isDown();
		if (down) {
			anim.set(1.0F);
		} else {
			anim.target(0.0F);
		}

		float t = anim.get();
		int idle = Theme.hudBackgrounds() ? Theme.hudBackground() : PLAIN_IDLE;
		Draw.round(graphics, x, y, w, h, Theme.mix(idle, Theme.accent(), t), 2);
		int border = Theme.hudBorder();
		if (border != 0) {
			Draw.outline(graphics, x, y, w, h, Theme.mix(border, Theme.fade(Theme.accent(), 0.7F), t), 2);
		}
		return t;
	}

	private void key(final GuiGraphicsExtractor graphics, final KeyMapping key, final int x, final int y, final int w, final int h) {
		float t = this.box(graphics, key, x, y, w, h);
		this.label(graphics, key.getTranslatedKeyMessage(), x, y + (h - 8) / 2, w, Theme.mix(VALUE, Theme.onAccent(), t), t);
	}

	private void mouse(final GuiGraphicsExtractor graphics, final KeyMapping key, final Component name, final int cps, final int x, final int y, final int h) {
		float t = this.box(graphics, key, x, y, MOUSE_WIDTH, h);
		int color = Theme.mix(VALUE, Theme.onAccent(), t);
		if (Modules.KEYSTROKES_CPS.get()) {
			this.label(graphics, name, x, y + 4, MOUSE_WIDTH, color, t);
			this.label(graphics, Component.translatable("imtweakin.hud.cps", cps), x, y + 14, MOUSE_WIDTH, Theme.mix(LABEL, Theme.fade(Theme.onAccent(), 0.7F), t), t);
		} else {
			this.label(graphics, name, x, y + (h - 8) / 2, MOUSE_WIDTH, color, t);
		}
	}

	/** Centred text, shrunk to fit if a key name is too long for its box (e.g. "Left Shift"). */
	private void label(final GuiGraphicsExtractor graphics, final Component text, final int x, final int y, final int w, final int color, final float lit) {
		int textWidth = this.font().width(text);
		int room = w - 4;
		// A shadow only helps light text on the plain dark boxes; on the accent it would smudge.
		boolean shadow = shadow() && lit < 0.5F;
		if (textWidth <= room) {
			// Centre the glyphs: the width also counts a blank spacing column after the last one.
			graphics.text(this.font(), text, x + (w - textWidth + 1) / 2, y, color, shadow);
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
