package dev.yotgun.imtweakin.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.feature.survival.ChatLines;
import dev.yotgun.imtweakin.client.feature.survival.ChatTweaks;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Chat tweaks (#73): longer history, timestamps, stacked repeats, and finding the message under the mouse. */
@Mixin(ChatComponent.class)
abstract class ChatComponentMixin implements ChatLines {
	@Shadow
	@Final
	private Minecraft minecraft;

	@Shadow
	@Final
	private List<GuiMessage> allMessages;

	@Shadow
	@Final
	private List<GuiMessage.Line> trimmedMessages;

	@Shadow
	private int chatScrollbarPos;

	@Unique
	private @Nullable String imtweakin$lastText;

	@Unique
	private @Nullable GuiMessage imtweakin$lastMessage;

	@Unique
	private int imtweakin$repeats;

	@Shadow
	private double getScale() {
		throw new AssertionError();
	}

	@Shadow
	private int getWidth() {
		throw new AssertionError();
	}

	@Shadow
	public abstract int getLinesPerPage();

	@ModifyConstant(method = {"addMessageToDisplayQueue", "addMessageToQueue"}, constant = @Constant(intValue = 100))
	private int imtweakin$history(final int vanilla) {
		return ChatTweaks.history(vanilla);
	}

	@ModifyVariable(method = "addMessage", at = @At("HEAD"), argsOnly = true)
	private Component imtweakin$decorate(final Component contents) {
		String text = contents.getString();
		GuiMessage last = this.imtweakin$lastMessage;
		if (ChatTweaks.stackRepeats() && text.equals(this.imtweakin$lastText) && last != null
			&& !this.allMessages.isEmpty() && this.allMessages.getFirst() == last) {
			// The same message again: take the old one away and show it once more with a count.
			this.imtweakin$repeats++;
			this.allMessages.removeFirst();
			this.trimmedMessages.removeIf(line -> line.parent() == last);
		} else {
			this.imtweakin$repeats = 1;
		}

		this.imtweakin$lastText = text;
		return ChatTweaks.decorate(contents, this.imtweakin$repeats);
	}

	@Inject(method = "addMessageToQueue", at = @At("HEAD"))
	private void imtweakin$rememberLast(final GuiMessage message, final CallbackInfo ci) {
		this.imtweakin$lastMessage = message;
	}

	/** Same layout maths as {@code ChatComponent.extractRenderState} with the chat open. */
	@Override
	public @Nullable GuiMessage imtweakin$messageAt(final double mouseX, final double mouseY) {
		double scale = this.getScale();
		int screenHeight = this.minecraft.getWindow().getGuiScaledHeight();
		int chatBottom = (int) Math.floor((screenHeight - 40) / scale);
		double spacing = this.minecraft.options.chatLineSpacing().get();
		int entryHeight = (int) (9 * (spacing + 1.0));
		double x = mouseX / scale - 4.0;
		double y = mouseY / scale;
		int maxWidth = (int) Math.ceil(this.getWidth() / scale);
		if (x < -4.0 || x > maxWidth + 8.0 || y > chatBottom) {
			return null;
		}

		int lineIndex = (int) Math.floor((chatBottom - y) / entryHeight);
		int shown = Math.min(this.trimmedMessages.size() - this.chatScrollbarPos, this.getLinesPerPage());
		if (lineIndex < 0 || lineIndex >= shown) {
			return null;
		}

		return this.trimmedMessages.get(lineIndex + this.chatScrollbarPos).parent();
	}

	/** Better Chat: the chat background in the chosen colour; vanilla's background opacity still applies. */
	@WrapOperation(
		method = {
			"extractRenderState(Lnet/minecraft/client/gui/components/ChatComponent$ChatGraphicsAccess;IILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;)V",
			"lambda$extractRenderState$1"
		},
		at = @At(value = "INVOKE", target = "Lnet/minecraft/util/ARGB;black(F)I")
	)
	private static int imtweakin$background(final float alpha, final Operation<Integer> original) {
		int color = original.call(alpha);
		return ChatTweaks.enabled() ? (color & 0xFF000000) | (Modules.CHAT_TWEAKS_BACKGROUND.get() & 0xFFFFFF) : color;
	}
}
