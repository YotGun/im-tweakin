package dev.yotgun.imtweakin.client.feature.inventory;

import dev.yotgun.imtweakin.client.config.Modules;
import net.minecraft.util.Mth;

/**
 * Bundle Preview: the bundle tooltip shows every item instead of the first 11 and a "+N", in a wider grid, and
 * scrolling over a bundle can select any of them. The server accepts any selected index, so taking out the selected
 * item works for all of them too.
 */
public final class BundlePreview {
	/** Vanilla's grid width, in slots. */
	public static final int VANILLA_COLUMNS = 4;
	/** Vanilla shows up to this many items without a "+N". */
	private static final int VANILLA_SLOTS = 12;

	private BundlePreview() {
	}

	public static boolean active() {
		return Modules.BUNDLE_PREVIEW.enabled();
	}

	/** Columns of the grid for a bundle with {@code size} different stacks: vanilla's 4 until they no longer fit. */
	public static int columns(final int size) {
		var window = net.minecraft.client.Minecraft.getInstance().getWindow();
		int rows = Math.max(1, (window.getGuiScaledHeight() - 74) / 24);
		int max = Math.max(VANILLA_COLUMNS, (window.getGuiScaledWidth() - 24) / 24);
		int requested = size <= VANILLA_SLOTS ? VANILLA_COLUMNS : Modules.BUNDLE_PREVIEW_COLUMNS.getInt();
		return Math.clamp(Math.max(requested, Math.ceilDiv(size, rows)), VANILLA_COLUMNS, max);
	}

	public static int rows(final int size) {
		int available = net.minecraft.client.Minecraft.getInstance().getWindow().getGuiScaledHeight() - 74;
		return Math.min(Math.max(1, available / 24), Mth.positiveCeilDiv(size, columns(size)));
	}
}
