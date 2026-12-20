package dev.yotgun.imtweakin.client.feature.survival;

import dev.yotgun.imtweakin.client.config.Modules;
import java.util.Objects;
import java.util.WeakHashMap;
import dev.yotgun.imtweakin.client.platform.ClientPlatform;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/**
 * #62 Auto-reconnect: the "Disconnected" screen gets a "Reconnect" button with a countdown, and a button to
 * cancel it. After the set number of failed attempts in a row it stops. Singleplayer and Realms are left alone.
 */
public final class AutoReconnect {
	/** Ticks connected after which the attempt counter starts over. */
	private static final int STABLE_TICKS = 20 * 30;
	/** Per-screen countdown state so window resizes never restart a cancelled or running countdown. */
	private static final WeakHashMap<Screen, CountdownState> STATES = new WeakHashMap<>();
	private static @Nullable ServerData lastServer;
	private static int attempts;
	private static int connectedTicks;

	private static final class CountdownState {
		int ticksLeft;
		boolean cancelled;
		java.lang.ref.WeakReference<Button> reconnect = new java.lang.ref.WeakReference<>(null);
		java.lang.ref.WeakReference<Button> cancel = new java.lang.ref.WeakReference<>(null);

		CountdownState(final int ticksLeft, final boolean cancelled) {
			this.ticksLeft = ticksLeft;
			this.cancelled = cancelled;
		}
	}

	private AutoReconnect() {
	}

	/** Called when initiating a connection so failed logins reconnect to the intended server, not the previous one. */
	public static void connecting(final @Nullable ServerData server) {
		if (server == null || server.isRealm()) {
			lastServer = null;
			attempts = 0;
			return;
		}

		if (lastServer == null || !Objects.equals(lastServer.ip, server.ip)) {
			attempts = 0;
		}

		lastServer = server;
		connectedTicks = 0;
	}

	public static void init() {
		ClientPlatform.INSTANCE.onJoin((handler, minecraft) -> {
			ServerData server = minecraft.getCurrentServer();
			if (server == null || minecraft.isLocalServer() || server.isRealm()) {
				lastServer = null;
				attempts = 0;
			} else {
				lastServer = server;
			}
			connectedTicks = 0;
		});
		ClientPlatform.INSTANCE.onScreenInit((minecraft, screen, width, height) -> {
			if (screen instanceof DisconnectedScreen) {
				addButtons(minecraft, screen);
			} else if (screen instanceof TitleScreen && minecraft.hasSingleplayerServer()) {
				lastServer = null;
				attempts = 0;
			}
		});
	}

	public static void tick(final Minecraft minecraft) {
		if (minecraft.hasSingleplayerServer() && lastServer != null) {
			lastServer = null;
			attempts = 0;
		}
		if (minecraft.level != null && ++connectedTicks == STABLE_TICKS) {
			attempts = 0;
		}
	}

	private static void addButtons(final Minecraft minecraft, final Screen screen) {
		ServerData server = lastServer;
		if (!Modules.AUTO_RECONNECT.enabled() || server == null) {
			return;
		}

		int bottom = 0;
		int top = screen.height;
		for (AbstractWidget widget : ClientPlatform.INSTANCE.widgets(screen)) {
			bottom = Math.max(bottom, widget.getBottom());
			top = Math.min(top, widget.getY());
		}

		boolean automaticAllowed = attempts < Modules.AUTO_RECONNECT_ATTEMPTS.getInt();
		CountdownState state = STATES.computeIfAbsent(
			screen,
			s -> new CountdownState(automaticAllowed ? Modules.AUTO_RECONNECT_DELAY.getInt() * 20 : -1, !automaticAllowed)
		);
		int y = bottom + 24 <= screen.height ? bottom + 4 : top - 24;
		int width = Math.min(200, screen.width - 8);
		int left = (screen.width - width) / 2;
		if (y < 0 || width < 120) {
			// Never start an automatic reconnect without a reachable cancel button.
			state.cancelled = true;
			state.ticksLeft = -1;
			return;
		}
		boolean active = !state.cancelled && state.ticksLeft >= 0;

		Button reconnect = Button.builder(label(active ? state.ticksLeft : -1), button -> connect(minecraft, server))
			.bounds(left, y, active ? width / 2 - 2 : width, 20)
			.build();
		state.reconnect = new java.lang.ref.WeakReference<>(reconnect);
		ClientPlatform.INSTANCE.widgets(screen).add(reconnect);
		if (!active) {
			return;
		}

		Button cancel = Button.builder(CommonComponents.GUI_CANCEL, button -> {
			state.cancelled = true;
			state.ticksLeft = -1;
			reconnect.setMessage(label(-1));
			reconnect.setWidth(width);
			button.setVisible(false);
		}).bounds(left + width / 2 + 2, y, width / 2 - 2, 20).build();
		state.cancel = new java.lang.ref.WeakReference<>(cancel);
		ClientPlatform.INSTANCE.widgets(screen).add(cancel);

		// Per-screen hooks are dropped on every resize/re-init, so register on each init.
		ClientPlatform.INSTANCE.afterTick(screen, current -> {
			if (state.cancelled || state.ticksLeft < 0) {
				return;
			}
			if (!Modules.AUTO_RECONNECT.enabled()) {
				state.cancelled = true;
				state.ticksLeft = -1;
				Button currentButton = state.reconnect.get();
				if (currentButton != null) {
					currentButton.setMessage(label(-1));
					currentButton.setWidth(width);
				}
				Button cancelButton = state.cancel.get();
				if (cancelButton != null) {
					cancelButton.setVisible(false);
				}
				return;
			}

			if (--state.ticksLeft <= 0) {
				state.ticksLeft = -1;
				connect(minecraft, server);
			} else if (state.ticksLeft % 20 == 0) {
				Button currentButton = state.reconnect.get();
				if (currentButton != null) {
					currentButton.setMessage(label(state.ticksLeft));
				}
			}
		});
	}

	private static Component label(final int ticksLeft) {
		return ticksLeft < 0
			? Component.translatable("imtweakin.auto_reconnect.button")
			: Component.translatable("imtweakin.auto_reconnect.countdown", (ticksLeft + 19) / 20);
	}

	private static void connect(final Minecraft minecraft, final ServerData server) {
		attempts++;
		ConnectScreen.startConnecting(new JoinMultiplayerScreen(new TitleScreen()), minecraft, ServerAddress.parseString(server.ip), server, false, null);
	}
}
