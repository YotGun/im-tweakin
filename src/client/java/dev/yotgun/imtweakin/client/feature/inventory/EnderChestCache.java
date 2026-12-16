package dev.yotgun.imtweakin.client.feature.inventory;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.mojang.serialization.JsonOps;
import dev.yotgun.imtweakin.ImTweakin;
import dev.yotgun.imtweakin.client.config.DataStore;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.LevelResource;
import org.jspecify.annotations.Nullable;

/**
 * #49 Ender chest preview: remembers what was in the ender chest the last time it was open, per world or
 * server, so the ender chest item's tooltip can show it. Works in multiplayer because it only uses what the
 * client was shown.
 */
public final class EnderChestCache {
	public static final int SIZE = 27;

	private static @Nullable String loadedWorld;
	private static @Nullable List<ItemStack> items;

	private EnderChestCache() {
	}

	public static boolean isEnderChest(final AbstractContainerScreen<?> screen) {
		return screen.getMenu() instanceof ChestMenu menu
			&& menu.getRowCount() == 3
			&& screen.getTitle().getContents() instanceof TranslatableContents title
			&& title.getKey().equals("container.enderchest");
	}

	/** Called when an ender chest screen closes: stores what it held. */
	public static void closed(final Minecraft minecraft, final AbstractContainerScreen<?> screen) {
		String world = worldKey(minecraft);
		if (world == null || minecraft.level == null) {
			return;
		}

		List<ItemStack> contents = new ArrayList<>(SIZE);
		for (int i = 0; i < SIZE; i++) {
			contents.add(screen.getMenu().getSlot(i).getItem().copy());
		}

		RegistryOps<JsonElement> ops = minecraft.level.registryAccess().createSerializationContext(JsonOps.INSTANCE);
		JsonArray json = new JsonArray();
		for (ItemStack stack : contents) {
			json.add(ItemStack.OPTIONAL_CODEC.encodeStart(ops, stack).result().orElse(JsonNull.INSTANCE));
		}

		items = contents;
		loadedWorld = world;
		DataStore.setEnderChest(world, json);
		DataStore.save();
	}

	/** The remembered contents for the current world, or null if its ender chest hasn't been opened yet. */
	public static @Nullable List<ItemStack> items(final Minecraft minecraft) {
		String world = worldKey(minecraft);
		if (world == null || minecraft.level == null) {
			return null;
		}

		if (!world.equals(loadedWorld)) {
			loadedWorld = world;
			items = decode(minecraft, DataStore.enderChest(world));
		}

		return items;
	}

	private static @Nullable List<ItemStack> decode(final Minecraft minecraft, final @Nullable JsonArray json) {
		if (json == null) {
			return null;
		}

		RegistryOps<JsonElement> ops = minecraft.level.registryAccess().createSerializationContext(JsonOps.INSTANCE);
		List<ItemStack> result = new ArrayList<>(SIZE);
		for (int i = 0; i < SIZE; i++) {
			JsonElement element = i < json.size() ? json.get(i) : JsonNull.INSTANCE;
			ItemStack stack = ItemStack.EMPTY;
			if (!element.isJsonNull()) {
				try {
					stack = ItemStack.OPTIONAL_CODEC.parse(ops, element).result().orElse(ItemStack.EMPTY);
				} catch (RuntimeException e) {
					ImTweakin.LOGGER.warn("Could not read a remembered ender chest item", e);
				}
			}

			result.add(stack);
		}

		return result;
	}

	/** "sp:&lt;save folder&gt;" in singleplayer, "mp:&lt;address&gt;" on a server. */
	private static @Nullable String worldKey(final Minecraft minecraft) {
		IntegratedServer server = minecraft.getSingleplayerServer();
		if (server != null) {
			return "sp:" + server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().getFileName();
		}

		ServerData data = minecraft.getCurrentServer();
		return data != null ? "mp:" + data.ip.toLowerCase(Locale.ROOT) : null;
	}
}
