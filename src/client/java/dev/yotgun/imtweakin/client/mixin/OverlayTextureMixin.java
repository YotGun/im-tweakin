package dev.yotgun.imtweakin.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.GpuTexture;
import dev.yotgun.imtweakin.client.feature.HitColor;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Hit Color (5). The top half of this 16x16 texture is the red flash entities get when hurt. Vanilla closes its
 * handle to the texture after uploading it once; we keep it so the colour can be rewritten when the setting changes.
 */
@Mixin(OverlayTexture.class)
abstract class OverlayTextureMixin implements HitColor.Texture {
	@Unique
	private @Nullable GpuTexture imtweakin$texture;

	@WrapOperation(method = "<init>", at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/textures/GpuTexture;close()V"))
	private void imtweakin$keepTexture(final GpuTexture texture, final Operation<Void> original) {
		this.imtweakin$texture = texture; // closed in close() instead
	}

	@Inject(method = "close", at = @At("TAIL"))
	private void imtweakin$closeTexture(final CallbackInfo ci) {
		if (this.imtweakin$texture != null) {
			this.imtweakin$texture.close();
			this.imtweakin$texture = null;
		}
	}

	@Override
	public void imtweakin$setHurtColor(final int argb) {
		GpuTexture texture = this.imtweakin$texture;
		if (texture == null || texture.isClosed()) {
			return;
		}

		// Entity overlay shader blends mix(overlay.rgb, entity.rgb, overlay.a): alpha 255 = invisible, 0 = solid.
		int alpha = (argb >>> 24) & 0xFF;
		int overlayArgb = (argb & 0x00FFFFFF) | ((255 - alpha) << 24);

		try (NativeImage pixels = new NativeImage(16, 8, false)) {
			for (int y = 0; y < 8; y++) {
				for (int x = 0; x < 16; x++) {
					pixels.setPixel(x, y, overlayArgb);
				}
			}

			pixels.writeToGpuTexture(RenderSystem.getDevice().createCommandEncoder(), texture, 0, 0, 0, 0);
		}
	}
}
