package dev.yotgun.imtweakin.client.feature.render;

import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;

/** The RGB option shared by outlines: a hue that goes round the rainbow (once every 3 seconds at 1x). */
public final class Rainbow {
	private Rainbow() {
	}

	/** The current rainbow colour, keeping the chosen colour's exact opacity. */
	public static int color(final int chosen, final double speed) {
		float hue = (float) ((Util.getMillis() * speed / 3000.0) % 1.0);
		return ARGB.color(ARGB.alpha(chosen), Mth.hsvToRgb(hue, 1.0F, 1.0F));
	}
}
