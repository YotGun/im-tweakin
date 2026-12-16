package dev.yotgun.imtweakin.client.mixin;

import dev.yotgun.imtweakin.client.feature.CombatTracker;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Remembers each swing's target and distance for reach and target info (#28, #29). */
@Mixin(MultiPlayerGameMode.class)
abstract class MultiPlayerGameModeMixin {
	@Inject(method = "attack", at = @At("HEAD"))
	private void imtweakin$trackAttack(final Player player, final Entity entity, final CallbackInfo ci) {
		CombatTracker.attack(player, entity);
	}
}
