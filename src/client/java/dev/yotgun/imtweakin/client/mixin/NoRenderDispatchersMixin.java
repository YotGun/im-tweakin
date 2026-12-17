package dev.yotgun.imtweakin.client.mixin;

import dev.yotgun.imtweakin.client.feature.render.NoRender;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** No Render: entities that are hidden are skipped like ones outside the view. */
@Mixin(EntityRenderDispatcher.class)
abstract class NoRenderDispatchersMixin {
	@Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
	private <E extends Entity> void imtweakin$noRender(final E entity, final Frustum culler, final double camX, final double camY, final double camZ,
		final float partialTicks, final CallbackInfoReturnable<Boolean> cir) {
		if (NoRender.hides(entity)) {
			cir.setReturnValue(false);
		}
	}
}
