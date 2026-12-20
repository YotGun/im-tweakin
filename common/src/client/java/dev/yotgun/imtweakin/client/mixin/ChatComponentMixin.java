package dev.yotgun.imtweakin.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.feature.survival.ChatHeads;
import dev.yotgun.imtweakin.client.feature.survival.ChatLines;
import dev.yotgun.imtweakin.client.feature.survival.ChatTweaks;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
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

/** Chat tweaks (#73): longer history (with scaled wrapped-line cap), timestamps, non-consecutive repeat stacking, and click lookup. */
@Mixin(ChatComponent.class)
abstract class ChatComponentMixin implements ChatLines {
	@Unique
	private static final int STACK_WINDOW = 10;

	@Unique
	private static final class RecentEntry {
		final Component rawText;
		@Nullable GuiMessage message;
		int count;

		RecentEntry(final Component rawText, final int count) {
			this.rawText = rawText;
			this.count = count;
		}
	}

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
	private final List<RecentEntry> imtweakin$recent = new ArrayList<>();

	@Unique
	private @Nullable RecentEntry imtweakin$pendingEntry;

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

	@ModifyConstant(method = "addMessageToQueue", constant = @Constant(intValue = 100))
	private int imtweakin$history(final int vanilla) {
		return ChatTweaks.history(vanilla);
	}

	/** Wrapped messages span multiple lines, so trimmedMessages gets 4x the message cap. */
	@ModifyConstant(method = "addMessageToDisplayQueue", constant = @Constant(intValue = 100))
	private int imtweakin$displayHistory(final int vanilla) {
		int cap = ChatTweaks.history(vanilla);
		return cap == vanilla ? vanilla : cap * 4;
	}

	@Inject(method = "clearMessages", at = @At("HEAD"))
	private void imtweakin$reset(CallbackInfo ci) {
		this.imtweakin$recent.clear();
		this.imtweakin$pendingEntry = null;
	}

	@ModifyVariable(method = "addMessage", at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private Component imtweakin$decorate(Component contents, Component original, net.minecraft.network.chat.MessageSignature signature,
			net.minecraft.client.multiplayer.chat.GuiMessageSource source, net.minecraft.client.multiplayer.chat.GuiMessageTag tag) {
		this.imtweakin$pendingEntry = null;
		if (!ChatTweaks.enabled()) {
			this.imtweakin$recent.clear();
			return contents;
		}
		if (!ChatTweaks.stackRepeats() || signature != null || source == net.minecraft.client.multiplayer.chat.GuiMessageSource.PLAYER
			|| this.chatScrollbarPos != 0) {
			return ChatTweaks.decorate(contents, 1);
		}
		Component text = contents;
		int count = 1;
		if (ChatTweaks.stackRepeats()) {
			for (int i = this.imtweakin$recent.size() - 1; i >= 0; i--) {
				RecentEntry entry = this.imtweakin$recent.get(i);
				if (text.equals(entry.rawText) && entry.message != null && entry.message.source() == source && java.util.Objects.equals(entry.message.tag(), tag)
					&& this.allMessages.contains(entry.message)) {
					GuiMessage old = entry.message;
					count = entry.count + 1;
					this.allMessages.remove(old);
					this.trimmedMessages.removeIf(line -> line.parent() == old);
					this.imtweakin$recent.remove(i);
					break;
				}
			}
		}

		RecentEntry next = new RecentEntry(text, count);
		this.imtweakin$recent.add(next);
		if (this.imtweakin$recent.size() > STACK_WINDOW) {
			this.imtweakin$recent.removeFirst();
		}
		this.imtweakin$pendingEntry = next;
		return ChatTweaks.decorate(contents, count);
	}

	@Inject(method = "addMessageToQueue", at = @At("HEAD"))
	private void imtweakin$rememberLast(final GuiMessage message, final CallbackInfo ci) {
		if (this.imtweakin$pendingEntry != null) {
			this.imtweakin$pendingEntry.message = message;
			this.imtweakin$pendingEntry = null;
		}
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

	/** Better Chat → Player Heads: wrap messages with a face a little narrower, and note their first line. */
	@WrapOperation(
		method = "addMessageToDisplayQueue",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/chat/GuiMessage;splitLines(Lnet/minecraft/client/gui/Font;I)Ljava/util/List;")
	)
	private List<FormattedCharSequence> imtweakin$headWrap(final GuiMessage message, final Font font, final int maxWidth, final Operation<List<FormattedCharSequence>> original) {
		List<FormattedCharSequence> lines = original.call(message, font, ChatHeads.wrapWidth(message, maxWidth));
		ChatHeads.wrapped(message, lines);
		return lines;
	}

	@Inject(
		method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/gui/Font;ILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;Z)V",
		at = @At("HEAD")
	)
	private void imtweakin$headsDrawStart(final GuiGraphicsExtractor graphics, final Font font, final int ticks, final ChatComponent.DisplayMode mode,
		final boolean cursor, final CallbackInfo ci) {
		ChatHeads.beginDraw(graphics);
	}

	@Inject(
		method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/gui/Font;ILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;Z)V",
		at = @At("RETURN")
	)
	private void imtweakin$headsDrawEnd(final GuiGraphicsExtractor graphics, final Font font, final int ticks, final ChatComponent.DisplayMode mode,
		final boolean cursor, final CallbackInfo ci) {
		ChatHeads.endDraw();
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
