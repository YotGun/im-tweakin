package dev.yotgun.imtweakin.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.yotgun.imtweakin.client.feature.inventory.ItemBars;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** #54 Durability bar colours, everywhere an item's bar is drawn (inventory, hotbar, tooltips). */
@Mixin(GuiGraphicsExtractor.class)
abstract class GuiGraphicsExtractorMixin {
	@WrapOperation(method = "itemBar", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;isBarVisible()Z"))
	private boolean imtweakin$barVisible(final ItemStack stack, final Operation<Boolean> original) {
		return ItemBars.barVisible(stack, original.call(stack));
	}

	@WrapOperation(method = "itemBar", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;getBarColor()I"))
	private int imtweakin$barColor(final ItemStack stack, final Operation<Integer> original) {
		return ItemBars.barColor(stack, original.call(stack));
	}
}
