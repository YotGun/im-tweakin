package dev.yotgun.imtweakin.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.yotgun.imtweakin.client.feature.survival.ChatHeads;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.client.multiplayer.chat.GuiMessageTag;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Better Chat → Player Heads: draws the face and moves the message text (and its tag icon) right to make room. */
@Mixin(targets = "net.minecraft.client.gui.components.ChatComponent$1")
abstract class ChatLineConsumerMixin {
	@WrapOperation(
		method = "accept",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/gui/components/ChatComponent$ChatGraphicsAccess;handleMessage(IFLnet/minecraft/util/FormattedCharSequence;)Z"
		)
	)
	private boolean imtweakin$headAndText(
		final ChatComponent.ChatGraphicsAccess access, final int textTop, final float opacity, final FormattedCharSequence content,
		final Operation<Boolean> original, @Local(argsOnly = true) final GuiMessage.Line line
	) {
		if (!ChatHeads.shifted(line)) {
			return original.call(access, textTop, opacity, content);
		}

		ChatHeads.drawFace(line, textTop, opacity);
		access.updatePose(ChatHeads.SHIFT_RIGHT);
		boolean hovered = original.call(access, textTop, opacity, content);
		access.updatePose(ChatHeads.SHIFT_BACK);
		return hovered;
	}

	@WrapOperation(
		method = "accept",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/gui/components/ChatComponent$ChatGraphicsAccess;handleTagIcon(IIZLnet/minecraft/client/multiplayer/chat/GuiMessageTag;Lnet/minecraft/client/multiplayer/chat/GuiMessageTag$Icon;)V"
		)
	)
	private void imtweakin$tagIcon(
		final ChatComponent.ChatGraphicsAccess access, final int left, final int bottom, final boolean forceVisible, final GuiMessageTag tag,
		final GuiMessageTag.Icon icon, final Operation<Void> original, @Local(argsOnly = true) final GuiMessage.Line line
	) {
		original.call(access, ChatHeads.shifted(line) ? left + ChatHeads.OFFSET : left, bottom, forceVisible, tag, icon);
	}
}
