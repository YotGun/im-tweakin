package dev.yotgun.imtweakin.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.yotgun.imtweakin.client.feature.render.NoRender;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.AbstractSignRenderer;
import net.minecraft.client.renderer.blockentity.state.SignRenderState;
import net.minecraft.world.level.block.entity.SignText;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** No Render: hides only sign text rather than cancelling the entire sign block entity. */
@Mixin(AbstractSignRenderer.class)
abstract class AbstractSignRendererMixin<S extends SignRenderState> {
	@Inject(method = "submitSignText", at = @At("HEAD"), cancellable = true)
	private void imtweakin$noRenderSignText(final S state, final PoseStack poseStack, final SubmitNodeCollector submitNodeCollector, final SignText signText, final CallbackInfo ci) {
		if (NoRender.hidesSignText()) {
			ci.cancel();
		}
	}
}
