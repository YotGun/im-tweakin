package dev.yotgun.imtweakin.fabric;

import dev.yotgun.imtweakin.platform.Platform;
import java.nio.file.Path;
import java.util.Optional;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

public final class FabricPlatform implements Platform {
	@Override
	public String loaderName() {
		return "Fabric";
	}

	@Override
	public boolean isDevelopment() {
		return FabricLoader.getInstance().isDevelopmentEnvironment();
	}

	@Override
	public Path configDir() {
		return FabricLoader.getInstance().getConfigDir();
	}

	@Override
	public Path gameDir() {
		return FabricLoader.getInstance().getGameDir();
	}

	@Override
	public boolean isModLoaded(final String id) {
		return FabricLoader.getInstance().isModLoaded(id);
	}

	@Override
	public Optional<String> modVersion(final String id) {
		return FabricLoader.getInstance().getModContainer(id).map(mod -> mod.getMetadata().getVersion().getFriendlyString());
	}

	@Override
	public Optional<String> modName(final String id) {
		return FabricLoader.getInstance().getModContainer(id).map(mod -> mod.getMetadata().getName());
	}

	@Override
	public boolean canSend(final ServerPlayer player, final CustomPacketPayload.Type<?> type) {
		return ServerPlayNetworking.canSend(player, type);
	}

	@Override
	public void send(final ServerPlayer player, final CustomPacketPayload payload) {
		ServerPlayNetworking.send(player, payload);
	}
}
