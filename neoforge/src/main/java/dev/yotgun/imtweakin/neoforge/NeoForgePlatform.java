package dev.yotgun.imtweakin.neoforge;

import dev.yotgun.imtweakin.platform.Platform;
import java.nio.file.Path;
import java.util.Optional;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.network.PacketDistributor;

public final class NeoForgePlatform implements Platform {
	@Override
	public String loaderName() {
		return "NeoForge";
	}

	@Override
	public boolean isDevelopment() {
		return !FMLEnvironment.isProduction();
	}

	@Override
	public Path configDir() {
		return FMLPaths.CONFIGDIR.get();
	}

	@Override
	public Path gameDir() {
		return FMLPaths.GAMEDIR.get();
	}

	@Override
	public boolean isModLoaded(final String id) {
		return ModList.get().isLoaded(id);
	}

	@Override
	public Optional<String> modVersion(final String id) {
		return ModList.get().getModContainerById(id).map(mod -> mod.getModInfo().getVersion().toString());
	}

	@Override
	public Optional<String> modName(final String id) {
		return ModList.get().getModContainerById(id).map(mod -> mod.getModInfo().getDisplayName());
	}

	@Override
	public boolean canSend(final ServerPlayer player, final CustomPacketPayload.Type<?> type) {
		return player.connection != null && player.connection.hasChannel(type);
	}

	@Override
	public void send(final ServerPlayer player, final CustomPacketPayload payload) {
		PacketDistributor.sendToPlayer(player, payload);
	}
}
