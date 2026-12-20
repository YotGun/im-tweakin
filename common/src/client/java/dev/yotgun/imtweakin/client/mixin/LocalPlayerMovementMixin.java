package dev.yotgun.imtweakin.client.mixin;

import dev.yotgun.imtweakin.client.feature.cheat.MovementPackets;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LocalPlayer.class)
abstract class LocalPlayerMovementMixin {
	@Inject(method = "tick", at = @At("HEAD"))
	private void imtweakin$syncRequests(CallbackInfo ci) {
		MovementPackets.sync((LocalPlayer) (Object) this);
	}
}
