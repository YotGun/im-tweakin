package dev.yotgun.imtweakin.fabric.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.yotgun.imtweakin.client.platform.ClientPlatform;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.BiPredicate;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.chunk.LevelChunk;

/** Every hook maps straight onto Fabric API, exactly as the mod used it before it supported NeoForge. */
public final class FabricClientPlatform implements ClientPlatform {
	@Override
	public KeyMapping.Category keyCategory(final Identifier id) {
		return KeyMapping.Category.register(id);
	}

	@Override
	public KeyMapping registerKey(final KeyMapping key) {
		return KeyMappingHelper.registerKeyMapping(key);
	}

	@Override
	public InputConstants.Key boundKey(final KeyMapping key) {
		return KeyMappingHelper.getBoundKeyOf(key);
	}

	@Override
	public boolean canSend(final CustomPacketPayload.Type<?> type) {
		return ClientPlayNetworking.canSend(type);
	}

	@Override
	public void send(final CustomPacketPayload payload) {
		ClientPlayNetworking.send(payload);
	}

	@Override
	public void onTickEnd(final Consumer<Minecraft> listener) {
		ClientTickEvents.END_CLIENT_TICK.register(listener::accept);
	}

	@Override
	public void onStopping(final Consumer<Minecraft> listener) {
		ClientLifecycleEvents.CLIENT_STOPPING.register(listener::accept);
	}

	@Override
	public void onConnectionInit(final BiConsumer<ClientPacketListener, Minecraft> listener) {
		ClientPlayConnectionEvents.INIT.register(listener::accept);
	}

	@Override
	public void onJoin(final BiConsumer<ClientPacketListener, Minecraft> listener) {
		ClientPlayConnectionEvents.JOIN.register((handler, sender, minecraft) -> listener.accept(handler, minecraft));
	}

	@Override
	public void onDisconnect(final BiConsumer<ClientPacketListener, Minecraft> listener) {
		ClientPlayConnectionEvents.DISCONNECT.register(listener::accept);
	}

	@Override
	public void onChunkLoad(final BiConsumer<ClientLevel, LevelChunk> listener) {
		ClientChunkEvents.CHUNK_LOAD.register(listener::accept);
	}

	@Override
	public void onChunkUnload(final BiConsumer<ClientLevel, LevelChunk> listener) {
		ClientChunkEvents.CHUNK_UNLOAD.register(listener::accept);
	}

	@Override
	public void onTooltip(final TooltipListener listener) {
		ItemTooltipCallback.EVENT.register(listener::append);
	}

	@Override
	public void onScreenInit(final ScreenInitListener listener) {
		ScreenEvents.AFTER_INIT.register(listener::afterInit);
	}

	@Override
	public List<AbstractWidget> widgets(final Screen screen) {
		return Screens.getWidgets(screen);
	}

	@Override
	public void allowKeyPress(final Screen screen, final BiPredicate<Screen, KeyEvent> listener) {
		ScreenKeyboardEvents.allowKeyPress(screen).register(listener::test);
	}

	@Override
	public void allowMouseScroll(final Screen screen, final ScrollListener listener) {
		ScreenMouseEvents.allowMouseScroll(screen).register(listener::allow);
	}

	@Override
	public void beforeExtract(final Screen screen, final BiConsumer<Screen, GuiGraphicsExtractor> listener) {
		ScreenEvents.beforeExtract(screen).register(listener::accept);
	}

	@Override
	public void afterExtract(final Screen screen, final BiConsumer<Screen, GuiGraphicsExtractor> listener) {
		ScreenEvents.afterExtract(screen).register(listener::accept);
	}

	@Override
	public void onRemove(final Screen screen, final Consumer<Screen> listener) {
		ScreenEvents.remove(screen).register(listener::accept);
	}

	@Override
	public void afterTick(final Screen screen, final Consumer<Screen> listener) {
		ScreenEvents.afterTick(screen).register(listener::accept);
	}
}
