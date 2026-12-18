package dev.yotgun.imtweakin.client.feature.survival;

import dev.yotgun.imtweakin.client.config.Modules;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.util.ARGB;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Matrix3x2f;
import org.jspecify.annotations.Nullable;

/**
 * Better Chat → Player Heads: the sender's face in front of their chat messages.
 *
 * <p>Signed player chat knows its sender. Many servers send chat as plain server messages instead, so for those
 * the first online player name found in the message is used (that also gives "Steve joined the game" a head).
 */
public final class ChatHeads {
	/** Head size plus the gap before the text. */
	public static final int OFFSET = 10;
	public static final Consumer<Matrix3x2f> SHIFT_RIGHT = pose -> pose.translate(OFFSET, 0.0F);
	public static final Consumer<Matrix3x2f> SHIFT_BACK = pose -> pose.translate(-OFFSET, 0.0F);
	private static final int MAX_NAME_SCAN = 512;

	/** What a message was given: the face, and its first line as last wrapped (only that line shows the face). */
	private static final class Entry {
		final @Nullable PlayerInfo player;
		boolean wrappedForHead;
		@Nullable FormattedCharSequence firstLine;

		Entry(final @Nullable PlayerInfo player) {
			this.player = player;
		}
	}

	private static final Map<GuiMessage, Entry> ENTRIES = new WeakHashMap<>();
	/** The sender of the signed chat message being added right now. */
	private static @Nullable UUID pendingSender;
	/** The chat's graphics while it draws (null while it only collects clickable text). */
	private static @Nullable GuiGraphicsExtractor graphics;

	private ChatHeads() {
	}

	public static boolean enabled() {
		return ChatTweaks.enabled() && Modules.CHAT_TWEAKS_HEADS.get();
	}

	public static void beginPlayerMessage(final UUID sender) {
		pendingSender = sender;
	}

	public static void endPlayerMessage() {
		pendingSender = null;
	}

	public static void beginDraw(final GuiGraphicsExtractor drawing) {
		graphics = drawing;
	}

	public static void endDraw() {
		graphics = null;
	}

	/** The width to wrap a message to: a little narrower when it gets a face. */
	public static int wrapWidth(final GuiMessage message, final int width) {
		Entry entry = ENTRIES.get(message);
		if (entry == null) {
			if (!enabled()) {
				return width;
			}

			entry = new Entry(findPlayer(message));
			ENTRIES.put(message, entry);
		}

		entry.wrappedForHead = enabled() && entry.player != null;
		return entry.wrappedForHead ? width - OFFSET : width;
	}

	public static void wrapped(final GuiMessage message, final java.util.List<FormattedCharSequence> lines) {
		Entry entry = ENTRIES.get(message);
		if (entry != null) {
			entry.firstLine = lines.isEmpty() ? null : lines.getFirst();
		}
	}

	/** Whether this line's text moves right to make room for a face. */
	public static boolean shifted(final GuiMessage.Line line) {
		Entry entry = ENTRIES.get(line.parent());
		return entry != null && entry.wrappedForHead && enabled();
	}

	/** Draws the face beside the message's first line, in the chat's own (already scaled) coordinates. */
	public static void drawFace(final GuiMessage.Line line, final int textTop, final float opacity) {
		Entry entry = ENTRIES.get(line.parent());
		if (graphics == null || entry == null || entry.player == null || line.content() != entry.firstLine) {
			return;
		}

		PlayerFaceExtractor.extractRenderState(graphics, entry.player.getSkin(), 0, textTop, 8, ARGB.white(opacity));
	}

	private static @Nullable PlayerInfo findPlayer(final GuiMessage message) {
		ClientPacketListener connection = Minecraft.getInstance().getConnection();
		if (connection == null) {
			return null;
		}

		if (pendingSender != null) {
			PlayerInfo sender = connection.getPlayerInfo(pendingSender);
			if (sender != null) {
				return sender;
			}
		}

		// Server messages: the earliest whole-word player name wins, e.g. "[Admin] Steve: hi" → Steve.
		String text = message.content().getString();
		if (text.length() > MAX_NAME_SCAN) {
			text = text.substring(0, MAX_NAME_SCAN);
		}

		PlayerInfo best = null;
		int bestIndex = Integer.MAX_VALUE;
		for (PlayerInfo info : connection.getOnlinePlayers()) {
			String name = info.getProfile().name();
			if (name.isEmpty()) {
				continue;
			}

			int index = wholeWord(text, name);
			// Longer names win ties, so "Steve" doesn't take "Steve2"'s message.
			if (index >= 0 && (index < bestIndex || index == bestIndex && best != null && name.length() > best.getProfile().name().length())) {
				best = info;
				bestIndex = index;
			}
		}

		return best;
	}

	private static int wholeWord(final String text, final String name) {
		int from = 0;
		while (true) {
			int index = text.indexOf(name, from);
			if (index < 0) {
				return -1;
			}

			int end = index + name.length();
			boolean startOk = index == 0 || !isNameChar(text.charAt(index - 1));
			boolean endOk = end >= text.length() || !isNameChar(text.charAt(end));
			if (startOk && endOk) {
				return index;
			}

			from = index + 1;
		}
	}

	private static boolean isNameChar(final char c) {
		return c == '_' || Character.isLetterOrDigit(c);
	}
}
