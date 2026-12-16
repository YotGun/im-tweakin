package dev.yotgun.imtweakin.client.feature.survival;

import dev.yotgun.imtweakin.client.config.Modules;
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
	private static @Nullable ServerData lastServer;
	private static int attempts;
	private static int connectedTicks;

	private AutoReconnect() {
	}

	public static void init() {
		ClientPlayConnectionEvents.JOIN.register((handler, sender, minecraft) -> {
			ServerData server = minecraft.getCurrentServer();
			lastServer = server != null && !minecraft.isLocalServer() && !server.isRealm() ? server : null;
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

		boolean automatic = attempts < Modules.AUTO_RECONNECT_ATTEMPTS.getInt();
		int[] ticksLeft = {automatic ? Modules.AUTO_RECONNECT_DELAY.getInt() * 20 : -1};
		Button reconnect = Button.builder(label(ticksLeft[0]), button -> connect(minecraft, server)).bounds(screen.width / 2 - 100, bottom + 4, automatic ? 98 : 200, 20).build();
		Screens.getWidgets(screen).add(reconnect);
		if (!automatic) {
			return;
		}

		Button cancel = Button.builder(CommonComponents.GUI_CANCEL, button -> {
			ticksLeft[0] = -1;
			reconnect.setMessage(label(-1));
			reconnect.setWidth(200);
			button.setVisible(false);
		}).bounds(screen.width / 2 + 2, bottom + 4, 98, 20).build();
		Screens.getWidgets(screen).add(cancel);
		ScreenEvents.afterTick(screen).register(current -> {
			if (ticksLeft[0] < 0) {
				return;
			}

			if (--ticksLeft[0] <= 0) {
				ticksLeft[0] = -1;
				connect(minecraft, server);
			} else if (ticksLeft[0] % 20 == 0) {
				reconnect.setMessage(label(ticksLeft[0]));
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
