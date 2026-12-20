package dev.yotgun.imtweakin.client.mixin;

import dev.yotgun.imtweakin.client.feature.inventory.recipes.RecipeLookup;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.EffectsInInventory;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Recipe Lookup sits beside the inventory, so the effect list switches to vanilla's narrow icon-only layout. */
@Mixin(EffectsInInventory.class)
abstract class EffectsInInventoryMixin {
	@Shadow
	@Final
	private AbstractContainerScreen<?> screen;

	@ModifyVariable(method = "extractRenderState", at = @At("STORE"), ordinal = 2)
	private int imtweakin$compact(final int maxWidth) {
		return RecipeLookup.compactEffects(this.screen) ? 32 : maxWidth;
	}
}
