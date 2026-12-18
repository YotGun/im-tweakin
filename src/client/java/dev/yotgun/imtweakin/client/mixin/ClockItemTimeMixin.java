package dev.yotgun.imtweakin.client.mixin;

import dev.yotgun.imtweakin.client.feature.render.RealTimeAccess;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.properties.numeric.Time;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Keeps in-world clock items showing real server time even when cosmetic Time Changer is active. */
@Mixin(Time.class)
abstract class ClockItemTimeMixin {
	@Inject(method = "calculate", at = @At("HEAD"))
	private void imtweakin$enterRealTime(final ItemStack stack, final ClientLevel level, final int seed, final ItemOwner owner, final CallbackInfoReturnable<Float> cir) {
		RealTimeAccess.enter();
	}

	@Inject(method = "calculate", at = @At("RETURN"))
	private void imtweakin$exitRealTime(final ItemStack stack, final ClientLevel level, final int seed, final ItemOwner owner, final CallbackInfoReturnable<Float> cir) {
		RealTimeAccess.exit();
	}
}
