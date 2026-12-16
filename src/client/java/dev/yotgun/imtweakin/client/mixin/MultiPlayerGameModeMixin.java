package dev.yotgun.imtweakin.client.mixin;

import dev.yotgun.imtweakin.client.feature.AutoReplant;
import dev.yotgun.imtweakin.client.feature.CombatTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Remembers each swing's target and distance for reach and target info (#28, #29), and tells auto replant
 * (#77a) which block the player broke.
 */
@Mixin(MultiPlayerGameMode.class)
abstract class MultiPlayerGameModeMixin {
	@Shadow
	@Final
	private Minecraft minecraft;

	@Unique
	private @Nullable BlockState imtweakin$brokenState;

	@Inject(method = "attack", at = @At("HEAD"))
	private void imtweakin$trackAttack(final Player player, final Entity entity, final CallbackInfo ci) {
		CombatTracker.attack(player, entity);
	}

	@Inject(method = "destroyBlock", at = @At("HEAD"))
	private void imtweakin$rememberBroken(final BlockPos pos, final CallbackInfoReturnable<Boolean> cir) {
		this.imtweakin$brokenState = this.minecraft.level != null ? this.minecraft.level.getBlockState(pos) : null;
	}

	@Inject(method = "destroyBlock", at = @At("RETURN"))
	private void imtweakin$replant(final BlockPos pos, final CallbackInfoReturnable<Boolean> cir) {
		BlockState state = this.imtweakin$brokenState;
		this.imtweakin$brokenState = null;
		if (cir.getReturnValueZ() && state != null) {
			AutoReplant.broken(this.minecraft, pos, state);
		}
	}
}
