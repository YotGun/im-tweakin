package dev.yotgun.imtweakin.client.feature;

import dev.yotgun.imtweakin.client.config.Modules;
import net.minecraft.client.Minecraft;

/** Hit Color (5): recolours the red flash on hurt entities. */
public final class HitColor {
	/** Vanilla's colour: red at 70% opacity. */
	public static final int VANILLA = 0xB2FF0000;

	private static int uploaded = VANILLA;

	private HitColor() {
	}

	/** Implemented by {@code OverlayTextureMixin}. */
	public interface Texture {
		void imtweakin$setHurtColor(int argb);
	}

	/** Called every client tick; only touches the GPU when the wanted colour changed. */
	public static void tick(final Minecraft minecraft) {
		int wanted = Modules.HIT_COLOR.enabled() ? Modules.HIT_COLOR_COLOR.get() : VANILLA;
		if (wanted != uploaded) {
			((Texture) minecraft.gameRenderer.overlayTexture()).imtweakin$setHurtColor(wanted);
			uploaded = wanted;
		}
	}
}
