package dev.yotgun.imtweakin.client.mixin;

import dev.yotgun.imtweakin.client.config.Choices.SafeWalkMode;
import dev.yotgun.imtweakin.client.config.Modules;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Safe Walk in Stop mode: you stop at block edges as if sneaking, without slowing down. Only your own player.
 * Sneak mode presses sneak for you instead (see {@code KeyboardInputMixin}).
 */
@Mixin(Player.class)
abstract class PlayerSafeWalkMixin {
	@Inject(method = "isStayingOnGroundSurface", at = @At("HEAD"), cancellable = true)
	private void imtweakin$safeWalk(final CallbackInfoReturnable<Boolean> cir) {
		if (Modules.SAFE_WALK.enabled() && Modules.SAFE_WALK_MODE.is(SafeWalkMode.STOP) && (Object) this instanceof LocalPlayer) {
			cir.setReturnValue(true);
		}
	}
}
