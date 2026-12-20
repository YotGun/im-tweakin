package dev.yotgun.imtweakin.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.feature.CameraControl;
import dev.yotgun.imtweakin.client.feature.VillagerRefresh;
import dev.yotgun.imtweakin.client.feature.cheat.AirPlace;
import dev.yotgun.imtweakin.client.feature.inventory.ClickPacer;
import dev.yotgun.imtweakin.client.feature.inventory.SlotLocks;
import dev.yotgun.imtweakin.client.feature.world.RuntimePack;
import java.util.List;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.server.packs.PackResources;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Villager trade refresh (#77b) mines the lectern itself; vanilla would cancel that because the attack key is up.
 * Freecam: no attacking, using or picking blocks while the camera is away. Third Person (47): skip the front view.
 */
@Mixin(Minecraft.class)
abstract class MinecraftMixin {
	/**
	 * Third Person crosshair with a shoulder offset: pick what is under the middle of the screen. The player's rotation
	 * is only changed for this one ray and put back straight away, so it is never sent to the server.
	 */
	@WrapOperation(
		method = "pick",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;raycastHitResult(FLnet/minecraft/world/entity/Entity;)Lnet/minecraft/world/phys/HitResult;")
	)
	private HitResult imtweakin$thirdPersonAim(final LocalPlayer player, final float partialTicks, final Entity cameraEntity, final Operation<HitResult> original) {
		if (ClickPacer.isServerCompat()) {
			return original.call(player, partialTicks, cameraEntity);
		}
		Vec3 target = cameraEntity == player ? CameraControl.thirdPersonAimTarget((Minecraft) (Object) this, partialTicks) : null;
		if (target == null) {
			return original.call(player, partialTicks, cameraEntity);
		}

		Vec3 aim = target.subtract(player.getEyePosition(partialTicks));
		float yRot = player.getYRot();
		float xRot = player.getXRot();
		float yRotO = player.yRotO;
		float xRotO = player.xRotO;
		float newY = (float) (Mth.atan2(aim.z, aim.x) * Mth.RAD_TO_DEG) - 90.0F;
		float newX = (float) -(Mth.atan2(aim.y, aim.horizontalDistance()) * Mth.RAD_TO_DEG);
		// Keep the yaw close to the current one so nothing that reads it sees a jump of 360 degrees.
		newY = yRot + Mth.wrapDegrees(newY - yRot);
		player.setYRot(newY);
		player.setXRot(newX);
		player.yRotO = newY;
		player.xRotO = player.getXRot();
		try {
			return original.call(player, partialTicks, cameraEntity);
		} finally {
			player.setYRot(yRot);
			player.setXRot(xRot);
			player.yRotO = yRotO;
			player.xRotO = xRotO;
		}
	}

	@Inject(method = "continueAttack", at = @At("HEAD"), cancellable = true)
	private void imtweakin$keepMining(final boolean down, final CallbackInfo ci) {
		if (!down && VillagerRefresh.breaking() || down && CameraControl.freecam()) {
			ci.cancel();
		}
	}

	@Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
	private void imtweakin$freecamAttack(final CallbackInfoReturnable<Boolean> cir) {
		if (CameraControl.freecam()) {
			cir.setReturnValue(false);
		}
	}

	@Inject(method = {"startUseItem", "pickBlockOrEntity"}, at = @At("HEAD"), cancellable = true)
	private void imtweakin$freecamUse(final CallbackInfo ci) {
		if (CameraControl.freecam()) {
			ci.cancel();
		}
	}

	/** Air Place: a right click at nothing with a block in hand is aimed at the air block in front instead. */
	@WrapOperation(method = "startUseItem", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;useItem(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/world/InteractionResult;"))
	private net.minecraft.world.InteractionResult imtweakin$airPlace(net.minecraft.client.multiplayer.MultiPlayerGameMode mode,
			net.minecraft.world.entity.player.Player player, net.minecraft.world.InteractionHand hand,
			Operation<net.minecraft.world.InteractionResult> original) {
		Minecraft client = (Minecraft) (Object) this;
		var hit = AirPlace.forHand(client, hand);
		return hit == null ? original.call(mode, player, hand) : mode.useItemOn(client.player, hand, hit);
	}

	@ModifyConstant(method = "startAttack", constant = @Constant(intValue = 10))
	private int imtweakin$noMissDelay(final int delay) {
		return Modules.NO_CLICK_COOLDOWN.enabled() && Modules.NO_CLICK_COOLDOWN_ATTACK.get() ? 0 : delay;
	}

	/** No Click Cooldown: no 4 tick wait between right clicks while the button is held. */
	@ModifyConstant(method = "startUseItem", constant = @Constant(intValue = 4))
	private int imtweakin$noUseDelay(final int delay) {
		return Modules.NO_CLICK_COOLDOWN.enabled() && Modules.NO_CLICK_COOLDOWN_USE.get() ? 0 : delay;
	}

	@WrapOperation(method = "handleKeybinds", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/CameraType;cycle()Lnet/minecraft/client/CameraType;"))
	private CameraType imtweakin$skipFront(final CameraType type, final Operation<CameraType> original) {
		CameraType next = original.call(type);
		if (next == CameraType.THIRD_PERSON_FRONT && Modules.THIRD_PERSON.enabled() && Modules.THIRD_PERSON_SKIP_FRONT.get()) {
			return original.call(next);
		}

		return next;
	}

	@WrapOperation(method = "handleKeybinds", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientPacketListener;send(Lnet/minecraft/network/protocol/Packet;)V"))
	private void imtweakin$blockLockedOffhandSwap(final ClientPacketListener connection, final Packet<?> packet, final Operation<Void> original) {
		if (packet instanceof ServerboundPlayerActionPacket action
			&& action.getAction() == ServerboundPlayerActionPacket.Action.SWAP_ITEM_WITH_OFFHAND) {
			if (CameraControl.freecam() || SlotLocks.blocksOffhandSwap(((Minecraft) (Object) this).player)) {
				return;
			}
			dev.yotgun.imtweakin.client.feature.misc.Automation.onManualDropOrSwap();
		}
		original.call(connection, packet);
	}

	/** Dark Mode, Glowing Ores and Connected Textures: slot the in-memory pack into every client resource reload. */
	@ModifyExpressionValue(
		method = {"<init>", "reloadResourcePacks(ZLnet/minecraft/client/GameLoadCookie;)Ljava/util/concurrent/CompletableFuture;"},
		at = @At(value = "INVOKE", target = "Lnet/minecraft/server/packs/repository/PackRepository;openAllSelected()Ljava/util/List;")
	)
	private List<PackResources> imtweakin$runtimePack(final List<PackResources> packs) {
		return RuntimePack.install(packs);
	}
}
