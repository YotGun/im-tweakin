package dev.yotgun.imtweakin.client.feature;

import dev.yotgun.imtweakin.client.config.Modules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.jspecify.annotations.Nullable;

/** Hit Color (5): recolours the red flash on hurt entities. */
public final class HitColor {
	/** Vanilla's hurt flash strength: red at ~30% opacity (inverted to 0xB2FF0000 in the overlay texture). */
	public static final int VANILLA = 0x4DFF0000;

	private static int uploaded = VANILLA;
	private static @Nullable OverlayTexture uploadedTexture;

	private HitColor() {
	}

	/** Implemented by {@code OverlayTextureMixin}. */
	public interface Texture {
		void imtweakin$setHurtColor(int argb);
	}

	/** Called every client tick; only touches the GPU when the wanted colour or texture instance changed. */
	public static void tick(final Minecraft minecraft) {
		OverlayTexture texture = minecraft.gameRenderer.overlayTexture();
		int wanted = Modules.HIT_COLOR.enabled() ? Modules.HIT_COLOR_COLOR.get() : VANILLA;
		if (wanted != uploaded || texture != uploadedTexture) {
			((Texture) texture).imtweakin$setHurtColor(wanted);
			uploaded = wanted;
			uploadedTexture = texture;
		}
	}
}
