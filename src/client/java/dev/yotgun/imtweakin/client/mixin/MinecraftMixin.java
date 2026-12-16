package dev.yotgun.imtweakin.client.mixin;

import dev.yotgun.imtweakin.client.feature.VillagerRefresh;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Villager trade refresh (#77b) mines the lectern itself; vanilla would cancel that because the attack key is up. */
@Mixin(Minecraft.class)
abstract class MinecraftMixin {
	@Inject(method = "continueAttack", at = @At("HEAD"), cancellable = true)
	private void imtweakin$keepMining(final boolean down, final CallbackInfo ci) {
		if (!down && VillagerRefresh.breaking()) {
			ci.cancel();
		}
	}
}
