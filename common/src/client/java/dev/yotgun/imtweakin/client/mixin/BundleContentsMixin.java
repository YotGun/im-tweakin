package dev.yotgun.imtweakin.client.mixin;

import dev.yotgun.imtweakin.client.feature.inventory.BundlePreview;
import net.minecraft.world.item.component.BundleContents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Bundle Preview: every item of a bundle can be shown and selected. Only the client's tooltip and bundle scrolling
 * ask how many items to show.
 */
@Mixin(BundleContents.class)
abstract class BundleContentsMixin {
	@Shadow
	public abstract int size();

	@Inject(method = "getNumberOfItemsToShow", at = @At("HEAD"), cancellable = true)
	private void imtweakin$showAll(final CallbackInfoReturnable<Integer> cir) {
		if (BundlePreview.active()) {
			cir.setReturnValue(this.size());
		}
	}
}
