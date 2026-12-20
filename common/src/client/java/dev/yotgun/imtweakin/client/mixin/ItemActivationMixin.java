package dev.yotgun.imtweakin.client.mixin;

import dev.yotgun.imtweakin.client.feature.TotemAnimation;
import net.minecraft.client.player.ItemActivation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** Totem Animation duration (3): the animation starts with our length instead of 40 ticks. */
@Mixin(ItemActivation.class)
abstract class ItemActivationMixin {
	@ModifyConstant(method = "activate", constant = @Constant(intValue = 40))
	private int imtweakin$length(final int vanilla) {
		return TotemAnimation.start();
	}
}
