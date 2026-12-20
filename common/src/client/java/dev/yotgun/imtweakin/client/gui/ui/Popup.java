package dev.yotgun.imtweakin.client.gui.ui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;

/** A small window over the menu (colour picker, dropdown) that gets all input while it's open. */
public interface Popup {
	void render(GuiGraphicsExtractor graphics, int mouseX, int mouseY);

	/** Returns {@code false} when the click was outside, which means "close". */
	boolean mouseClicked(MouseButtonEvent event, boolean doubleClick);

	default void mouseDragged(final MouseButtonEvent event) {
	}

	default void mouseReleased(final MouseButtonEvent event) {
	}

	default void mouseScrolled(final double mouseX, final double mouseY, final double scrollY) {
	}

	/** Returns {@code true} if the popup used the key (Esc is left to the screen, which closes the popup). */
	boolean keyPressed(KeyEvent event);

	boolean charTyped(CharacterEvent event);

	/** True once the popup has finished (a value was picked) and should be closed. */
	default boolean done() {
		return false;
	}

	/** Starts playing the popup's close fade. */
	default void close() {
	}

	/** True once closing has begun and input should no longer go to this popup. */
	default boolean closing() {
		return false;
	}

	/** True once the close fade has finished and the popup can be discarded. */
	default boolean closed() {
		return true;
	}
}
