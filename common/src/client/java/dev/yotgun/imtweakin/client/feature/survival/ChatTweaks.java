package dev.yotgun.imtweakin.client.feature.survival;

import dev.yotgun.imtweakin.client.config.Modules;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.sounds.SoundEvents;
import org.jspecify.annotations.Nullable;

/**
 * #73 Chat tweaks: timestamps, a longer history, repeated messages shown once with a count (which also keeps
 * spam from filling the chat), and click a message to copy it.
 */
public final class ChatTweaks {
	private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT);
	/** Message as shown → the original text, for copying without the timestamp and count. */
	private static final Map<Component, String> ORIGINAL_TEXT = new WeakHashMap<>();

	private ChatTweaks() {
	}

	public static boolean enabled() {
		return Modules.CHAT_TWEAKS.enabled();
	}

	public static int history(final int vanilla) {
		return enabled() ? Math.max(vanilla, Modules.CHAT_TWEAKS_HISTORY.getInt()) : vanilla;
	}

	public static boolean stackRepeats() {
		return enabled() && Modules.CHAT_TWEAKS_STACK.get();
	}

	/** The message as shown: with the time in front and "(x3)" after it when repeated. */
	public static Component decorate(final Component message, final int repeats) {
		boolean timestamps = Modules.CHAT_TWEAKS_TIMESTAMPS.get();
		if (!enabled() || !timestamps && repeats <= 1) {
			return message;
		}

		MutableComponent result = Component.empty();
		if (timestamps) {
			result.append(Component.literal("[" + LocalTime.now().format(TIME) + "] ").withStyle(ChatFormatting.GRAY));
		}

		result.append(message);
		if (repeats > 1) {
			result.append(Component.literal(" (x" + repeats + ")").withStyle(ChatFormatting.GRAY));
		}

		ORIGINAL_TEXT.put(result, message.getString());
		return result;
	}

	/** Copies a clicked message. Returns whether something was copied. */
	public static boolean copy(final Minecraft minecraft, final @Nullable GuiMessage message) {
		if (!enabled() || !Modules.CHAT_TWEAKS_COPY.get() || message == null) {
			return false;
		}

		String text = ORIGINAL_TEXT.getOrDefault(message.content(), message.content().getString());
		minecraft.keyboardHandler.setClipboard(Modules.CHAT_TWEAKS_MASK_COPY.get()
			? dev.yotgun.imtweakin.client.feature.misc.NameProtect.apply(text) : text);
		minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F, 1.0F));
		minecraft.gui.hud.setOverlayMessage(Component.translatable("imtweakin.chat_tweaks.copied"), false);
		return true;
	}
}
