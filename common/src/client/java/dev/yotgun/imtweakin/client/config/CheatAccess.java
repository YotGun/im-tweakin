package dev.yotgun.imtweakin.client.config;

import dev.yotgun.imtweakin.CheatModules;
import dev.yotgun.imtweakin.ImTweakin;
import dev.yotgun.imtweakin.network.CheatPermissionsPayload;
import java.util.Set;
import java.util.stream.Collectors;
import dev.yotgun.imtweakin.client.platform.ClientPlatform;
import dev.yotgun.imtweakin.platform.Platform;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.permissions.Permissions;
import org.jspecify.annotations.Nullable;

/**
 * Decides whether the cheat modules may run. A cheat works when the player could cheat anyway (cheats on in
 * singleplayer, or an operator on a server) or when the server approved it with {@code /tweakin enable}.
 * A server without the mod never approves anything.
 *
 * <p>Outside a world nothing is locked in the menu, so cheats can be set up ahead of time, but they can't run.
 */
public final class CheatAccess {
	/** Why a cheat module is locked. */
	public enum Restriction {
		/** Singleplayer (or hosting LAN) without cheats on. */
		CHEATS("imtweakin.gui.locked.cheats"),
		/** On a server that hasn't approved it. */
		SERVER("imtweakin.gui.locked.server");

		private final String key;

		Restriction(final String key) {
			this.key = key;
		}

		public Component message() {
			return Component.translatable(this.key);
		}
	}

	/** What the connected server approved. Written on the network thread's hand-off to the main thread. */
	private static net.minecraft.client.multiplayer.ClientPacketListener connection;
	private static boolean warned;
	private static volatile Set<String> approved = Set.of();

	private CheatAccess() {
	}

	public static void init() {
		ClientPlatform.INSTANCE.onConnectionInit((handler, minecraft) -> {
			connection = handler;
			warned = false;
			approved = Set.of();
			dev.yotgun.imtweakin.client.feature.cheat.Xray.reset();
		});
		ClientPlatform.INSTANCE.onDisconnect((handler, minecraft) -> {
			if (connection == handler) {
				connection = null;
				approved = Set.of();
				dev.yotgun.imtweakin.client.feature.cheat.Xray.reset();
			}
		});
		checkIds();
	}

	/** The server's list of allowed cheats arrived (on the main thread; the loader glue registers the packet). */
	public static void receive(final @Nullable LocalPlayer player, final CheatPermissionsPayload payload) {
		if (player == null || player != Minecraft.getInstance().player || player.connection != connection) {
			return;
		}
		if (payload.protocol() != CheatPermissionsPayload.PROTOCOL) {
			if (!warned) {
				ImTweakin.LOGGER.warn("Ignoring incompatible permission protocol {}", payload.protocol());
				warned = true;
			}
			approved = Set.of();
		} else {
			approved = payload.allowed().stream().filter(CheatModules.IDS::contains).collect(Collectors.toUnmodifiableSet());
		}
		dev.yotgun.imtweakin.client.feature.cheat.Xray.key();
	}

	/** Whether the player is in a world, where cheat modules can be locked. */
	public static boolean inWorld() {
		return Minecraft.getInstance().player != null;
	}

	/** Whether this cheat module may run right now. Always false outside a world. */
	public static boolean allowed(final Module module) {
		LocalPlayer player = Minecraft.getInstance().player;
		if (player == null) {
			return false;
		}

		return player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER) || approved.contains(module.id());
	}

	/** Why this cheat module is locked, or {@code null} when it isn't (or the player isn't in a world). */
	public static @Nullable Restriction restriction(final Module module) {
		if (!module.isCheat() || !inWorld() || allowed(module)) {
			return null;
		}

		return Minecraft.getInstance().hasSingleplayerServer() ? Restriction.CHEATS : Restriction.SERVER;
	}

	/**
	 * Changes whenever any cheat module gets locked or unlocked, so an open menu knows to rebuild. Each bit is one
	 * cheat module, plus a bit for being in a world.
	 */
	public static long signature() {
		long bits = inWorld() ? 1L : 0L;
		int bit = 1;
		for (Module module : Modules.all()) {
			if (module.isCheat()) {
				if (restriction(module) != null) {
					bits |= 1L << bit;
				}

				bit = Math.min(bit + 1, 63);
			}
		}

		return bits;
	}

	/** The server's command list and the client's cheat modules must agree, or {@code /tweakin} would miss some. */
	private static void checkIds() {
		Set<String> client = Modules.all().stream().filter(Module::isCheat).map(Module::id).collect(Collectors.toSet());
		Set<String> shared = Set.copyOf(CheatModules.IDS);
		if (!client.equals(shared)) {
			String message = "CheatModules.IDS " + shared + " doesn't match the modules marked .cheat() " + client;
			if (Platform.INSTANCE.isDevelopment()) {
				throw new IllegalStateException(message);
			}

			ImTweakin.LOGGER.error(message);
		}
	}
}
