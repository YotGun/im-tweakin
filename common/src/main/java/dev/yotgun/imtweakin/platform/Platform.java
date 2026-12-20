package dev.yotgun.imtweakin.platform;

import java.nio.file.Path;
import java.util.Optional;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

/**
 * The few things the shared code needs from the mod loader (Fabric or NeoForge), on both client and server. The
 * instance is resolved once into a static final field, so calls cost the same as calling the loader directly.
 */
public interface Platform {
	Platform INSTANCE = Services.load(Platform.class);

	/** "Fabric" or "NeoForge", for logs and the menu footer. */
	String loaderName();

	boolean isDevelopment();

	Path configDir();

	Path gameDir();

	boolean isModLoaded(String id);

	Optional<String> modVersion(String id);

	Optional<String> modName(String id);

	/** Whether this player's client accepts the payload (false for clients without the mod). */
	boolean canSend(ServerPlayer player, CustomPacketPayload.Type<?> type);

	void send(ServerPlayer player, CustomPacketPayload payload);
}
