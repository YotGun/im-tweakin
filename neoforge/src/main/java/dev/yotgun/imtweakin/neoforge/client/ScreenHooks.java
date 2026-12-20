package dev.yotgun.imtweakin.neoforge.client;

import dev.yotgun.imtweakin.client.platform.ClientPlatform;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.BiPredicate;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import org.jspecify.annotations.Nullable;

/**
 * One screen's own hooks (Fabric API keeps these on the screen too). Stored on the screen itself (see
 * {@code ScreenMixin}) and replaced each time the screen is set up, so a resize never doubles them.
 */
public final class ScreenHooks {
	final List<BiPredicate<Screen, KeyEvent>> keyPress = new ArrayList<>(1);
	final List<ClientPlatform.ScrollListener> scroll = new ArrayList<>(1);
	final List<BiConsumer<Screen, GuiGraphicsExtractor>> beforeExtract = new ArrayList<>(1);
	final List<BiConsumer<Screen, GuiGraphicsExtractor>> afterExtract = new ArrayList<>(1);
	final List<Consumer<Screen>> remove = new ArrayList<>(1);
	final List<Consumer<Screen>> afterTick = new ArrayList<>(1);

	/** Implemented on every screen by {@code ScreenMixin}. */
	public interface Holder {
		@Nullable ScreenHooks imtweakin$hooks();

		void imtweakin$hooks(@Nullable ScreenHooks hooks);
	}

	static @Nullable ScreenHooks get(final Screen screen) {
		return ((Holder) screen).imtweakin$hooks();
	}

	static ScreenHooks getOrCreate(final Screen screen) {
		ScreenHooks hooks = get(screen);
		if (hooks == null) {
			hooks = new ScreenHooks();
			((Holder) screen).imtweakin$hooks(hooks);
		}
		return hooks;
	}

	static void reset(final Screen screen) {
		((Holder) screen).imtweakin$hooks(null);
	}
}
