package dev.yotgun.imtweakin.client.mixin;

import dev.yotgun.imtweakin.client.config.Choices.SafeWalkMode;
import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.feature.cheat.Scaffold;
import dev.yotgun.imtweakin.client.feature.inventory.ClickPacer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Safe Walk in Stop mode: you stop at block edges as if sneaking, without slowing down. Only your own player.
 * Scaffold's Safe Walk does the same. When Server Compatibility mode is on, Safe Walk falls back to Sneak mode ({@code SafeWalk}) to avoid movement prediction flags.
 */
@Mixin(Player.class)
abstract class PlayerSafeWalkMixin {
	@Inject(method = "isStayingOnGroundSurface", at = @At("HEAD"), cancellable = true)
	private void imtweakin$safeWalk(final CallbackInfoReturnable<Boolean> cir) {
		boolean safeWalk = Modules.SAFE_WALK.enabled() && Modules.SAFE_WALK_MODE.is(SafeWalkMode.STOP);
		if (!ClickPacer.isServerCompat() && (safeWalk || Scaffold.safeWalk()) && (Object) this instanceof LocalPlayer) {
			cir.setReturnValue(true);
		}
	}
}
