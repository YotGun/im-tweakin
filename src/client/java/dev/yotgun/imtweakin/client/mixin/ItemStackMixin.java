package dev.yotgun.imtweakin.client.mixin;

import dev.yotgun.imtweakin.client.feature.inventory.TooltipPreviews;
import java.util.Optional;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Container (#49) and map (#50) previews are tooltip images, like the bundle's. */
@Mixin(ItemStack.class)
abstract class ItemStackMixin {
	@Inject(method = "getTooltipImage", at = @At("HEAD"), cancellable = true)
	private void imtweakin$preview(final CallbackInfoReturnable<Optional<TooltipComponent>> cir) {
		Optional<TooltipComponent> image = TooltipPreviews.image((ItemStack) (Object) this);
		if (image.isPresent()) {
			cir.setReturnValue(image);
		}
	}
}
