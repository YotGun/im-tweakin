package dev.yotgun.imtweakin.client.mixin;

import com.mojang.authlib.GameProfile;
import dev.yotgun.imtweakin.client.feature.survival.ChatHeads;
import java.time.Instant;
import net.minecraft.client.multiplayer.chat.ChatListener;
import net.minecraft.network.chat.ChatType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.PlayerChatMessage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Better Chat → Player Heads: remembers who sent the signed chat message being added. */
@Mixin(ChatListener.class)
abstract class ChatListenerMixin {
	@Inject(method = "showMessageToPlayer", at = @At("HEAD"))
	private void imtweakin$senderStart(
		final ChatType.Bound boundChatType, final PlayerChatMessage message, final Component displayedContent, final GameProfile sender,
		final boolean onlyShowSecure, final Instant received, final CallbackInfoReturnable<Boolean> cir
	) {
		ChatHeads.beginPlayerMessage(message.sender());
	}

	@Inject(method = "showMessageToPlayer", at = @At("RETURN"))
	private void imtweakin$senderEnd(
		final ChatType.Bound boundChatType, final PlayerChatMessage message, final Component displayedContent, final GameProfile sender,
		final boolean onlyShowSecure, final Instant received, final CallbackInfoReturnable<Boolean> cir
	) {
		ChatHeads.endPlayerMessage();
	}
}
