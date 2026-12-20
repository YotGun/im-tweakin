package dev.yotgun.imtweakin.client.platform;

import com.mojang.blaze3d.platform.InputConstants;
import dev.yotgun.imtweakin.platform.Services;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.BiPredicate;
import java.util.function.Consumer;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.chunk.LevelChunk;

/**
 * The client hooks the shared code needs from the mod loader. Fabric maps each one straight onto Fabric API; NeoForge
 * onto its own events. Resolved once into a static final field, so a call is as cheap as calling the loader directly.
 * Registrations that only make sense at startup (HUD layers, block models, tooltip images, packets, the config screen)
 * are done by each loader's entrypoint instead.
 */
public interface ClientPlatform {
	ClientPlatform INSTANCE = Services.load(ClientPlatform.class);

	// Keys

	KeyMapping.Category keyCategory(Identifier id);

	/** Adds the key to Options → Controls. Must be called while the client starts. */
	KeyMapping registerKey(KeyMapping key);

	/** The key it's bound to right now (the player can change it). */
	InputConstants.Key boundKey(KeyMapping key);

	// Packets to the server

	boolean canSend(CustomPacketPayload.Type<?> type);

	void send(CustomPacketPayload payload);

	// Game events

	/** Every client tick, after the game's own tick. */
	void onTickEnd(Consumer<Minecraft> listener);

	void onStopping(Consumer<Minecraft> listener);

	/** A new connection to a server (or the integrated one) is being set up; nothing has been received yet. */
	void onConnectionInit(BiConsumer<ClientPacketListener, Minecraft> listener);

	/** The player has joined the world. */
	void onJoin(BiConsumer<ClientPacketListener, Minecraft> listener);

	void onDisconnect(BiConsumer<ClientPacketListener, Minecraft> listener);

	void onChunkLoad(BiConsumer<ClientLevel, LevelChunk> listener);

	void onChunkUnload(BiConsumer<ClientLevel, LevelChunk> listener);

	void onTooltip(TooltipListener listener);

	// Screens

	/** After any screen has been set up, including again after a resize. */
	void onScreenInit(ScreenInitListener listener);

	/** The screen's widgets; adding to the list adds the widget to the screen. */
	List<AbstractWidget> widgets(Screen screen);

	// Per-screen hooks: only for this screen, and dropped when it is set up again (after a resize), like Fabric's.

	/** Return false to stop the screen from seeing the key press. */
	void allowKeyPress(Screen screen, BiPredicate<Screen, KeyEvent> listener);

	/** Return false to stop the screen from seeing the scroll. */
	void allowMouseScroll(Screen screen, ScrollListener listener);

	void beforeExtract(Screen screen, BiConsumer<Screen, GuiGraphicsExtractor> listener);

	void afterExtract(Screen screen, BiConsumer<Screen, GuiGraphicsExtractor> listener);

	void onRemove(Screen screen, Consumer<Screen> listener);

	void afterTick(Screen screen, Consumer<Screen> listener);

	@FunctionalInterface
	interface TooltipListener {
		void append(ItemStack stack, Item.TooltipContext context, TooltipFlag flag, List<Component> lines);
	}

	@FunctionalInterface
	interface ScreenInitListener {
		void afterInit(Minecraft minecraft, Screen screen, int width, int height);
	}

	@FunctionalInterface
	interface ScrollListener {
		boolean allow(Screen screen, double mouseX, double mouseY, double horizontal, double vertical);
	}
}
