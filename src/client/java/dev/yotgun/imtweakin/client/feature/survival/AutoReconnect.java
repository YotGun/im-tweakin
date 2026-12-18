package dev.yotgun.imtweakin.client.feature.survival;

import dev.yotgun.imtweakin.client.config.Modules;
import java.util.Objects;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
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
		boolean tickRegistered;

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
		ClientPlayConnectionEvents.JOIN.register((handler, sender, minecraft) -> {
			ServerData server = minecraft.getCurrentServer();
			if (server == null || minecraft.isLocalServer() || server.isRealm()) {
				lastServer = null;
				attempts = 0;
			} else {
				lastServer = server;
			}
			connectedTicks = 0;
		});
		ScreenEvents.AFTER_INIT.register((minecraft, screen, width, height) -> {
			if (screen instanceof DisconnectedScreen) {
				addButtons(minecraft, screen);
			}
		});
	}

	public static void tick(final Minecraft minecraft) {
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
		for (AbstractWidget widget : Screens.getWidgets(screen)) {
			bottom = Math.max(bottom, widget.getBottom());
		}

		boolean automaticAllowed = attempts < Modules.AUTO_RECONNECT_ATTEMPTS.getInt();
		CountdownState state = STATES.computeIfAbsent(
			screen,
			s -> new CountdownState(automaticAllowed ? Modules.AUTO_RECONNECT_DELAY.getInt() * 20 : -1, !automaticAllowed)
		);
		boolean active = !state.cancelled && state.ticksLeft >= 0;

		Button reconnect = Button.builder(label(active ? state.ticksLeft : -1), button -> connect(minecraft, server))
			.bounds(screen.width / 2 - 100, bottom + 4, active ? 98 : 200, 20)
			.build();
		Screens.getWidgets(screen).add(reconnect);
		if (!active) {
			return;
		}

		Button cancel = Button.builder(CommonComponents.GUI_CANCEL, button -> {
			state.cancelled = true;
			state.ticksLeft = -1;
			reconnect.setMessage(label(-1));
			reconnect.setWidth(200);
			button.setVisible(false);
		}).bounds(screen.width / 2 + 2, bottom + 4, 98, 20).build();
		Screens.getWidgets(screen).add(cancel);

		if (!state.tickRegistered) {
			state.tickRegistered = true;
			ScreenEvents.afterTick(screen).register(current -> {
				if (state.cancelled || state.ticksLeft < 0) {
					return;
				}

				if (--state.ticksLeft <= 0) {
					state.ticksLeft = -1;
					connect(minecraft, server);
				} else if (state.ticksLeft % 20 == 0) {
					// Update current reconnect button on screen if resized.
					for (AbstractWidget w : Screens.getWidgets(current)) {
						if (w instanceof Button btn && btn.getX() == current.width / 2 - 100 && btn.getWidth() == 98) {
							btn.setMessage(label(state.ticksLeft));
						}
					}
				}
			});
		}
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
