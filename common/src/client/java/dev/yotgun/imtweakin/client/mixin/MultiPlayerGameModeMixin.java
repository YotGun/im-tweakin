package dev.yotgun.imtweakin.client.mixin;

import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.feature.AutoReplant;
import dev.yotgun.imtweakin.client.feature.CombatTracker;
import dev.yotgun.imtweakin.client.feature.inventory.SlotLocks;
import dev.yotgun.imtweakin.client.feature.misc.Automation;
import dev.yotgun.imtweakin.client.feature.misc.NoAxeStrip;
import dev.yotgun.imtweakin.client.feature.survival.ToolProtection;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.phys.BlockHitResult;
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
 * (#77a) which block the player broke. Stops dropping items from locked slots (#53), and stops using a tool
 * that is about to break (#67).
 */
@Mixin(MultiPlayerGameMode.class)
abstract class MultiPlayerGameModeMixin {
	/** Item Lock: the lock follows a clicked item at once, before anything else can drop it from its new slot. */
	@Inject(method = "handleContainerInput", at = @At("HEAD"))
	private void imtweakin$cancelPending(final CallbackInfo ci) {
		dev.yotgun.imtweakin.client.feature.inventory.ClickPacer.manualInput();
	}

	@Inject(method = "handleContainerInput", at = @At("TAIL"))
	private void imtweakin$lockFollows(final int containerId, final int slot, final int button, final net.minecraft.world.inventory.ContainerInput input, final Player player, final CallbackInfo ci) {
		SlotLocks.afterClick(player);
	}

	@Shadow
	@Final
	private Minecraft minecraft;

	@Shadow
	private int destroyDelay;

	/** No Click Cooldown: no 5 tick wait before mining the next block. */
	@Inject(method = "continueDestroyBlock", at = @At("HEAD"))
	private void imtweakin$noBreakDelay(final BlockPos pos, final Direction direction, final CallbackInfoReturnable<Boolean> cir) {
		if (Modules.NO_CLICK_COOLDOWN.enabled() && Modules.NO_CLICK_COOLDOWN_BREAK.get()) {
			this.destroyDelay = 0;
		}
	}

	@Unique
	private @Nullable BlockState imtweakin$brokenState;

	/** #67: no hitting with a tool that is about to break. Runs before the combat tracking below. */
	@Inject(method = "attack", at = @At("HEAD"), cancellable = true)
	private void imtweakin$protectAttack(final Player player, final Entity entity, final CallbackInfo ci) {
		if (ToolProtection.blocks(this.minecraft, player)) {
			ci.cancel();
		}
	}

	/** Auto Tool: pick the best hotbar tool first, so tool protection below checks the tool that will be used. */
	@Inject(method = "startDestroyBlock", at = @At("HEAD"))
	private void imtweakin$autoTool(final BlockPos pos, final Direction direction, final CallbackInfoReturnable<Boolean> cir) {
		Automation.startBreaking(this.minecraft, pos);
	}

	/** No Axe Strip & Tool Protection on right-click entity/block uses (shears, brush, flint & steel, hoes, shovels, axes). */
	@Inject(method = "interact", at = @At("HEAD"), cancellable = true)
	private void imtweakin$protectShears(Player player, Entity target, net.minecraft.world.phys.EntityHitResult hit,
			InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir) {
		var held = player.getItemInHand(hand);
		boolean shear = target instanceof net.minecraft.world.entity.Shearable shearable && shearable.readyForShearing()
			&& held.is(net.minecraft.world.item.Items.SHEARS);
		boolean brush = target instanceof net.minecraft.world.entity.animal.armadillo.Armadillo
			&& held.getItem() instanceof net.minecraft.world.item.BrushItem;
		boolean ignite = target instanceof net.minecraft.world.entity.monster.Creeper
			&& held.getItem() instanceof net.minecraft.world.item.FlintAndSteelItem;
		if ((shear || brush || ignite) && ToolProtection.blocks(this.minecraft, player, hand)) {
			cir.setReturnValue(InteractionResult.FAIL);
		}
	}

	@Inject(method = "useItemOn", at = @At("HEAD"), cancellable = true)
	private void imtweakin$noAxeStrip(final LocalPlayer player, final InteractionHand hand, final BlockHitResult hit, final CallbackInfoReturnable<InteractionResult> cir) {
		if (NoAxeStrip.blocks(player, hand, hit) || ToolProtection.blocksBlockUse(this.minecraft, player, hand, hit)) {
			cir.setReturnValue(InteractionResult.PASS);
		}
	}

	/** #67: protect right-click tools in both hands (bows, crossbows, tridents, fishing rods, brushes, shears). */
	@Inject(method = "useItem", at = @At("HEAD"), cancellable = true)
	private void imtweakin$protectUseItem(final Player player, final InteractionHand hand, final CallbackInfoReturnable<InteractionResult> cir) {
		if (ToolProtection.blocksItemUse(this.minecraft, player, hand)) {
			cir.setReturnValue(InteractionResult.PASS);
		}
	}

	/** #67: no mining with a tool that is about to break. */
	@Inject(method = {"startDestroyBlock", "continueDestroyBlock"}, at = @At("HEAD"), cancellable = true)
	private void imtweakin$protectMining(final BlockPos pos, final Direction direction, final CallbackInfoReturnable<Boolean> cir) {
		if (this.minecraft.player != null && ToolProtection.blocks(this.minecraft, this.minecraft.player)) {
			cir.setReturnValue(false);
		}
	}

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

	/** #53: Q does nothing while a locked hotbar slot is selected or while in Freecam. Also notifies Auto Replenish of manual drops. */
	@Inject(method = "dropItem", at = @At("HEAD"), cancellable = true)
	private void imtweakin$lockedDrop(final LocalPlayer player, final boolean all, final CallbackInfo ci) {
		if (dev.yotgun.imtweakin.client.feature.CameraControl.freecam() || SlotLocks.blocksWorldDrop(player.getInventory())) {
			ci.cancel();
			return;
		}
		Automation.onManualDropOrSwap();
	}
}
