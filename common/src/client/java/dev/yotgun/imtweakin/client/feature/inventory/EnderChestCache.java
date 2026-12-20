package dev.yotgun.imtweakin.client.feature.inventory;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.mojang.serialization.JsonOps;
import dev.yotgun.imtweakin.ImTweakin;
import dev.yotgun.imtweakin.client.config.DataStore;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * #49 Ender chest preview: remembers what was in the ender chest the last time it was open, per world or
 * server, so the ender chest item's tooltip can show it. Only accepts the vanilla title and shape
 * after a contents update for the same open menu.
 */
public final class EnderChestCache {
	public static final int DEFAULT_SIZE = 27;

	private static @Nullable String loadedWorld;
	private static @Nullable List<ItemStack> items;
	private static ChestMenu openMenu;
	private static String openWorld;
	private static boolean synced;

	private static boolean enabled() {
		return dev.yotgun.imtweakin.client.config.Modules.SHULKER_PREVIEW.enabled()
			&& dev.yotgun.imtweakin.client.config.Modules.SHULKER_PREVIEW_ENDER.get();
	}

	public static void clear() {
		openMenu = null;
		openWorld = loadedWorld = null;
		items = null;
		synced = false;
	}

	private EnderChestCache() {
	}

	public static boolean isEnderChest(final AbstractContainerScreen<?> screen) {
		if (!(screen.getMenu() instanceof ChestMenu menu)) {
			return false;
		}
		if (menu.getRowCount() != 3) {
			return false;
		}
		if (screen.getTitle().getContents() instanceof TranslatableContents title && title.getKey().equals("container.enderchest")) {
			return true;
		}
		return false;
	}

	public static void opened(AbstractContainerScreen<?> screen) {
		if (enabled() && isEnderChest(screen) && openMenu != screen.getMenu()) {
			openMenu = (ChestMenu) screen.getMenu();
			openWorld = DataStore.worldKey(Minecraft.getInstance());
			synced = false;
		}
	}

	public static void received(int id) {
		var player = Minecraft.getInstance().player;
		if (enabled() && player != null && openMenu != null && player.containerMenu == openMenu && openMenu.containerId == id) {
			synced = true;
		}
	}

	public static void closed(final Minecraft minecraft, final AbstractContainerScreen<?> screen) {
		ChestMenu menu = openMenu;
		boolean stillOpen = minecraft.player != null && minecraft.player.containerMenu == menu;
		if (!stillOpen) {
			openMenu = null;
		}
		if (!enabled() || !synced || menu == null || screen.getMenu() != menu || minecraft.level == null
			|| openWorld == null || !openWorld.equals(DataStore.worldKey(minecraft))) {
			return;
		}
		String world = openWorld;
		int size = Math.min(menu.getRowCount() * 9, menu.slots.size());
		List<ItemStack> contents = new ArrayList<>(size);
		for (int i = 0; i < size; i++) {
			contents.add(menu.getSlot(i).getItem().copy());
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
		String world = DataStore.worldKey(minecraft);
		if (!enabled() || world == null || minecraft.level == null) {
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
		int size = DEFAULT_SIZE;
		List<ItemStack> result = new ArrayList<>(size);
		for (int i = 0; i < size; i++) {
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
}
