package dev.yotgun.imtweakin.client.mixin;

import dev.yotgun.imtweakin.client.feature.CombatTracker;
import dev.yotgun.imtweakin.client.feature.TpsTracker;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundDamageEventPacket;
import net.minecraft.network.protocol.game.ClientboundSetTimePacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Damage events confirm hits for the combo counter (#28); time packets measure server TPS (#32).
 * Both inject at TAIL, which only runs once the packet is handled on the main thread.
 */
@Mixin(ClientPacketListener.class)
abstract class ClientPacketListenerMixin {
	@Inject(method = "handleDamageEvent", at = @At("TAIL"))
	private void imtweakin$trackDamage(final ClientboundDamageEventPacket packet, final CallbackInfo ci) {
		CombatTracker.damage(packet);
	}

	@Inject(method = "handleSetTime", at = @At("TAIL"))
	private void imtweakin$trackTime(final ClientboundSetTimePacket packet, final CallbackInfo ci) {
		TpsTracker.time(packet.gameTime());
	}
}
