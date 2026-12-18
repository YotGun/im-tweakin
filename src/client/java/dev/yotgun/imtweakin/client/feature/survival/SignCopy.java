package dev.yotgun.imtweakin.client.feature.survival;

import dev.yotgun.imtweakin.client.config.ConfigManager;
import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.config.TextSetting;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundSignUpdatePacket;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.entity.SignTextSlot;
import org.jspecify.annotations.Nullable;

/**
 * Sign Copy: placing a sign writes it straight away, without opening the sign editor, so signs place like any
 * other block. The text is either the last sign you wrote by hand (Copy Last Sign) or the template from the
 * settings. With nothing to write yet (no sign written so far, or an empty template) the editor opens as usual,
 * and the sign you write there becomes the one that is copied. Signs that already have text open the editor too.
 */
public final class SignCopy {
	private static final int LINES = 4;

	private SignCopy() {
	}

	/**
	 * Called when the server asks to edit a sign. Writes the text and returns true if the editor should not open.
	 * Holding Sneak always opens the editor normally, and the unwritten back face of an existing written sign is
	 * never overwritten automatically.
	 */
	public static boolean autoWrite(final SignBlockEntity sign, final SignTextSlot slot) {
		if (!Modules.SIGN_COPY.enabled() || !isEmpty(sign.getText(slot))) {
			return false;
		}

		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.player != null && minecraft.player.isShiftKeyDown()) {
			return false;
		}

		if (slot == SignTextSlot.BACK && !isEmpty(sign.getText(SignTextSlot.FRONT))) {
			return false;
		}

		String @Nullable [] lines = Modules.SIGN_COPY_LAST.get() ? lastText() : template();
		ClientPacketListener connection = minecraft.getConnection();
		if (lines == null || connection == null) {
			return false;
		}

		// The server checks and filters the text and sends it back; set it here too so it shows without a flicker.
		SignText.Mutable text = sign.getText(slot).asMutable();
		for (int i = 0; i < LINES; i++) {
			text.setLine(i, Component.literal(lines[i]));
		}

		sign.setText(text.asImmutable(), slot);
		connection.send(new ServerboundSignUpdatePacket(sign.getBlockPos(), List.of(lines), slot));
		return true;
	}

	/** Called when the sign editor closes: remembers what was written for Copy Last Sign. */
	public static void remember(final String[] messages) {
		String text = String.join("\n", messages);
		if (Arrays.stream(messages).anyMatch(line -> !line.isEmpty()) && !text.equals(Modules.SIGN_COPY_LAST_TEXT.get())) {
			Modules.SIGN_COPY_LAST_TEXT.set(text);
			ConfigManager.save();
		}
	}

	private static boolean isEmpty(final SignText text) {
		for (Component line : text.getMessages(false)) {
			if (!line.getString().isEmpty()) {
				return false;
			}
		}

		return true;
	}

	private static String @Nullable [] lastText() {
		String saved = Modules.SIGN_COPY_LAST_TEXT.get();
		return saved.isEmpty() ? null : lines(saved.split("\n", -1));
	}

	private static String @Nullable [] template() {
		TextSetting[] settings = {Modules.SIGN_COPY_LINE_1, Modules.SIGN_COPY_LINE_2, Modules.SIGN_COPY_LINE_3, Modules.SIGN_COPY_LINE_4};
		String[] lines = new String[LINES];
		boolean any = false;
		for (int i = 0; i < LINES; i++) {
			lines[i] = settings[i].get();
			any |= !lines[i].isBlank();
		}

		return any ? lines : null;
	}

	/** Exactly four lines, padded with empty ones. */
	private static String[] lines(final String[] parts) {
		String[] lines = new String[LINES];
		for (int i = 0; i < LINES; i++) {
			lines[i] = i < parts.length ? parts[i] : "";
		}

		return lines;
	}
}
