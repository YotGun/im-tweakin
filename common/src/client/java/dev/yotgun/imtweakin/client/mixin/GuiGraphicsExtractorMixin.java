package dev.yotgun.imtweakin.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.yotgun.imtweakin.client.feature.inventory.ItemBars;
import dev.yotgun.imtweakin.client.feature.world.DarkMode;
import net.minecraft.client.gui.Font;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** #54 Durability bar colours, everywhere an item's bar is drawn (inventory, hotbar, tooltips). Dark Mode label colour. */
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

	/** Dark Mode: the dark grey container titles become light grey on the dark panels. */
	@ModifyVariable(
		method = "text(Lnet/minecraft/client/gui/Font;Lnet/minecraft/util/FormattedCharSequence;IIIZ)V",
		at = @At("HEAD"), argsOnly = true, ordinal = 2
	)
	private int imtweakin$darkLabel(final int color, final Font font, final FormattedCharSequence text, final int x, final int y,
		final int originalColor, final boolean dropShadow) {
		return DarkMode.labelColor(color, dropShadow);
	}
}
