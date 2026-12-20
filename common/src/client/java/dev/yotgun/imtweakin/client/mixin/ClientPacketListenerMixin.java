package dev.yotgun.imtweakin.client.mixin;

import dev.yotgun.imtweakin.client.feature.CombatTracker;
import dev.yotgun.imtweakin.client.feature.TpsTracker;
import dev.yotgun.imtweakin.client.feature.world.OreLight;
import dev.yotgun.imtweakin.client.hud.element.PickupHud;
import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.game.ClientboundTakeItemEntityPacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundLightUpdatePacketData;
import net.minecraft.network.protocol.game.ClientboundDamageEventPacket;
import net.minecraft.network.protocol.game.ClientboundSetTimePacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Damage events confirm hits for the combo counter (#28); time packets measure server TPS (#32).
 * Both inject at TAIL, which only runs once the packet is handled on the main thread. Item pickups feed the
 * pickup notifications (#57). Light from the server replaces the client's, so Glowing Ores re-adds its ore light.
 */
@Mixin(ClientPacketListener.class)
abstract class ClientPacketListenerMixin {
	@Shadow
	private ClientLevel level;

	@Inject(method = "handlePlayerAbilities", at = @At("TAIL"))
	private void imtweakin$abilityUpdate(CallbackInfo ci) {
		dev.yotgun.imtweakin.client.feature.cheat.Flight.serverUpdate(Minecraft.getInstance().player);
	}

	@Inject(method = "handleContainerContent", at = @At("TAIL"))
	private void imtweakin$authoritativeChest(net.minecraft.network.protocol.game.ClientboundContainerSetContentPacket packet, CallbackInfo ci) {
		dev.yotgun.imtweakin.client.feature.inventory.EnderChestCache.received(packet.containerId());
	}

	@Inject(method = "applyLightData", at = @At("TAIL"))
	private void imtweakin$oreLight(final int x, final int z, final ClientboundLightUpdatePacketData lightData, final boolean scheduleRebuild, final CallbackInfo ci) {
		OreLight.lightApplied(this.level, x, z);
	}

	@Inject(method = "handleDamageEvent", at = @At("TAIL"))
	private void imtweakin$trackDamage(final ClientboundDamageEventPacket packet, final CallbackInfo ci) {
		CombatTracker.damage(packet);
	}

	@Inject(method = "handleSetTime", at = @At("TAIL"))
	private void imtweakin$trackTime(final ClientboundSetTimePacket packet, final CallbackInfo ci) {
		TpsTracker.time(packet.gameTime());
	}

	/** #57: the picked up entity still exists here; it is removed further down. Runs on the main thread. */
	@Inject(method = "handleTakeItemEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;getEntity(I)Lnet/minecraft/world/entity/Entity;", ordinal = 0))
	private void imtweakin$pickup(final ClientboundTakeItemEntityPacket packet, final CallbackInfo ci) {
		Minecraft minecraft = Minecraft.getInstance();
		Entity entity = minecraft.level != null ? minecraft.level.getEntity(packet.itemId()) : null;
		if (entity != null) {
			PickupHud.pickedUp(minecraft, entity, packet.playerId(), packet.amount());
		}
	}
}
