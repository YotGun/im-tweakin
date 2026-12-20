package dev.yotgun.imtweakin.client.gui.ui;

import dev.yotgun.imtweakin.ImTweakin;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;

/**
 * Tooltips in the menu's own style (same dark surface as the panels). They only appear after the pointer rests
 * on something for a moment, so moving across the menu never flashes text everywhere.
 */
public final class Tooltips {
	/** Tooltip sprites {@code imtweakin:tooltip/panel_background} and {@code ..._frame}. */
	public static final Identifier STYLE = Identifier.fromNamespaceAndPath(ImTweakin.MOD_ID, "panel");
	private static final long DELAY_MS = 450L;
	private static final int MAX_WIDTH = 190;

	private static @Nullable Object owner;
	private static long since;

	private Tooltips() {
	}

	/**
	 * Shows {@code text} near the pointer once {@code who} has been hovered for a moment.
	 * Call every frame for everything that has a tooltip.
	 */
	public static void clear() {
		owner = null;
	}

	public static void offer(final GuiGraphicsExtractor graphics, final Object who, final boolean hovered, final @Nullable Component text) {
		if (!hovered || text == null) {
			if (owner == who) {
				owner = null;
			}

			return;
		}

		long now = Util.getMillis();
		if (owner != who) {
			owner = who;
			since = now;
		}

		if (now - since >= DELAY_MS) {
			show(graphics, text);
		}
	}

	/** Shows {@code text} near the pointer right away. */
	public static void show(final GuiGraphicsExtractor graphics, final Component text) {
		// Deferred tooltips render outside MenuFade, so wait until the surface finishes fading in.
		if (MenuFade.opacity() < 0.99F) {
			return;
		}
		Font font = Minecraft.getInstance().font;
		// Narrower than usual on a small (big GUI scale) screen, so the tooltip still fits beside the pointer.
		int width = Math.max(80, Math.min(MAX_WIDTH, Minecraft.getInstance().getWindow().getGuiScaledWidth() / 2 - 16));
		List<FormattedCharSequence> lines = font.split(text, width);
		int limit = Math.max(1, (graphics.guiHeight() - 26) / 10);
		graphics.setTooltipForNextFrame(font, lines.subList(0, Math.min(limit, lines.size())), graphics.mouseX(), graphics.mouseY(), STYLE);
	}
}
