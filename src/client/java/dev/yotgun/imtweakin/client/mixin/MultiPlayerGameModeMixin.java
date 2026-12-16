package dev.yotgun.imtweakin.client.mixin;

import dev.yotgun.imtweakin.client.feature.AutoReplant;
import dev.yotgun.imtweakin.client.feature.CombatTracker;
import dev.yotgun.imtweakin.client.feature.inventory.SlotLocks;
import net.minecraft.client.player.LocalPlayer;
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
 * (#77a) which block the player broke. Stops dropping items from locked slots (#53).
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

	/** #53: Q does nothing while a locked hotbar slot is selected. */
	@Inject(method = "dropItem", at = @At("HEAD"), cancellable = true)
	private void imtweakin$lockedDrop(final LocalPlayer player, final boolean all, final CallbackInfo ci) {
		if (SlotLocks.blocksWorldDrop(player.getInventory())) {
			ci.cancel();
		}
	}
}
