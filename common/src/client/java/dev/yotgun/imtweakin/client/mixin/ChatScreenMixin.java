package dev.yotgun.imtweakin.client.mixin;

import dev.yotgun.imtweakin.client.feature.survival.ChatLines;
import dev.yotgun.imtweakin.client.feature.survival.ChatTweaks;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Chat tweaks (#73): clicking a message (that has no link or command of its own) copies it. */
@Mixin(ChatScreen.class)
abstract class ChatScreenMixin extends Screen {
	protected ChatScreenMixin(final Component title) {
		super(title);
	}

	@Inject(
		method = "mouseClicked",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Screen;mouseClicked(Lnet/minecraft/client/input/MouseButtonEvent;Z)Z"),
		cancellable = true
	)
	private void imtweakin$copy(final MouseButtonEvent event, final boolean doubleClick, final CallbackInfoReturnable<Boolean> cir) {
		// Require Ctrl or Shift so accidental unmodified clicks in chat never overwrite the clipboard.
		if (event.isLeftMouse() && (event.hasControlDown() || event.hasShiftDown()) && ChatTweaks.enabled()) {
			ChatLines chat = (ChatLines) this.minecraft.gui.hud.getChat();
			if (ChatTweaks.copy(this.minecraft, chat.imtweakin$messageAt(event.x(), event.y()))) {
				cir.setReturnValue(true);
			}
		}
	}
}
