package dev.yotgun.imtweakin.client.feature.survival;

import net.minecraft.client.multiplayer.chat.GuiMessage;
import org.jspecify.annotations.Nullable;

/** Added to {@code ChatComponent}: the message shown at a point on the screen while the chat is open. */
public interface ChatLines {
	@Nullable GuiMessage imtweakin$messageAt(double mouseX, double mouseY);
}
