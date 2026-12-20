package dev.yotgun.imtweakin.client.gui.ui;

import dev.yotgun.imtweakin.client.config.Modules;
import net.minecraft.util.ARGB;

/**
 * The design tokens shared by the menu, the HUD editor and the HUD itself, so they all look like one thing:
 * dark neutral surfaces, one accent colour (the player can change it) and a few semantic colours.
 *
 * <p>There are no borders between things: hierarchy comes from surface tone and spacing instead.
 */
public final class Theme {
	// ---- Surfaces, darkest to lightest ----
	/** The menu window. */
	public static final int PANEL = 0xFF141519;
	/** The sidebar, a step darker than the window. */
	public static final int SIDEBAR = 0xFF0E0F12;
	/** Text fields and other places you type into. */
	public static final int FIELD = 0xFF0E0F12;
	/** Cards, tiles and buttons. */
	public static final int SURFACE = 0xFF1D1F24;
	public static final int SURFACE_HOVER = 0xFF262930;
	/** The selected sidebar entry and pressed things. */
	public static final int SURFACE_SELECTED = 0xFF2C3038;
	/** A hairline around the window so it stays defined over bright backgrounds. */
	public static final int HAIRLINE = 0x1FFFFFFF;

	// ---- Text ----
	public static final int TEXT = 0xFFEEF0F3;
	public static final int TEXT_MUTED = 0xFF959BA4;
	public static final int TEXT_DISABLED = 0xFF5E636B;

	// ---- Semantic colours (never the only signal: always paired with text or an icon) ----
	public static final int GOOD = 0xFF5BD68A;
	public static final int WARNING = 0xFFF5C451;
	public static final int DANGER = 0xFFF2555A;
	/** Light red for the Cheats page note: a caution, softer than an error. */
	public static final int CHEAT_NOTICE = 0xFFFF8F8F;

	// ---- Controls ----
	public static final int TRACK = 0xFF363A42;
	public static final int KNOB = 0xFFF2F3F5;

	// ---- HUD ----
	/** Labels such as "FPS" or "Ping:" next to a value. */
	public static final int HUD_LABEL = 0xFFB9BFC7;
	/** The values themselves. */
	public static final int HUD_VALUE = 0xFFF4F5F7;
	private static final int HUD_BACKGROUND_RGB = 0x0E0F12;

	private Theme() {
	}

	/** The accent colour: switches that are on, slider fills, the selected thing. */
	public static int accent() {
		return Modules.INTERFACE_ACCENT.get() | 0xFF000000;
	}

	/** Black or white, whichever reads better on top of the accent colour. */
	public static int onAccent() {
		return luminance(accent()) > 0.179F ? 0xFF000000 : 0xFFFFFFFF;
	}

	/** Accent colour lightened when needed so it stays readable as text on dark surfaces. */
	public static int accentText() {
		int accent = accent();
		return luminance(accent) < 0.15F ? mix(accent, TEXT, 0.55F) : accent;
	}

	/** Current visual HUD style preset. */
	public static dev.yotgun.imtweakin.client.config.Choices.HudStyle hudStyle() {
		return Modules.INTERFACE_HUD_STYLE.get();
	}

	/** Whether the HUD draws its translucent backgrounds. */
	public static boolean hudBackgrounds() {
		return !Modules.INTERFACE_HUD_STYLE.is(dev.yotgun.imtweakin.client.config.Choices.HudStyle.PLAIN);
	}

	/** The colour behind HUD elements, at the opacity the player picked. */
	public static int hudBackground() {
		return ARGB.color(Math.round(Modules.INTERFACE_HUD_OPACITY.getFloat() * 255.0F), HUD_BACKGROUND_RGB);
	}

	/** Optional 1px border around HUD chips so they remain crisp over bright daytime sky. */
	public static int hudBorder() {
		return switch (hudStyle()) {
			case GLASS, UNIFIED -> HAIRLINE;
			case ACCENT_BORDER -> fade(accent(), 0.38F);
			case MINIMAL -> 0x18FFFFFF;
			case PLAIN -> 0;
		};
	}

	/** Global HUD scale multiplier. */
	public static float hudScale() {
		return Modules.INTERFACE_HUD_SCALE.getFloat();
	}

	/** Global safe inset from screen edges in GUI pixels. */
	public static int hudMargin() {
		return Modules.INTERFACE_HUD_MARGIN.getInt();
	}

	/** Smart text shadow: always on for Plain text, and on for translucent chips under 75% opacity when enabled. */
	public static boolean hudTextShadow() {
		if (!hudBackgrounds()) {
			return true;
		}
		return Modules.INTERFACE_HUD_SHADOW.get() && Modules.INTERFACE_HUD_OPACITY.get() < 0.75;
	}

	public static boolean hudAutoHide() {
		return Modules.INTERFACE_HUD_AUTO_HIDE.get();
	}

	public static boolean animations() {
		return Modules.INTERFACE_ANIMATIONS.get();
	}

	/** {@code color} with its alpha multiplied by {@code alpha}. */
	public static int fade(final int color, final float alpha) {
		int a = Math.round(ARGB.alpha(color) * Math.clamp(alpha, 0.0F, 1.0F));
		return ARGB.color(a, color);
	}

	/** Linear blend from {@code from} to {@code to}, alpha included. */
	public static int mix(final int from, final int to, final float t) {
		return ARGB.srgbLerp(Math.clamp(t, 0.0F, 1.0F), from, to);
	}

	/** Relative luminance (0 = black, 1 = white), used to pick readable text on coloured backgrounds. */
	public static float luminance(final int color) {
		return 0.2126F * linear(ARGB.red(color)) + 0.7152F * linear(ARGB.green(color)) + 0.0722F * linear(ARGB.blue(color));
	}

	private static float linear(int channel) {
		float c = channel / 255F;
		return c <= 0.04045F ? c / 12.92F : (float) Math.pow((c + 0.055F) / 1.055F, 2.4);
	}
}
