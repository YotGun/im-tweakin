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
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.RegistryOps;
import net.minecraft.util.Util;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * #49 Ender chest preview: remembers what was in the ender chest the last time it was open, per world or
 * server, so the ender chest item's tooltip can show it. Handles custom titles / 6-row server ender chests
 * and avoids wiping the cache if closed on high ping before slot contents arrive.
 */
public final class EnderChestCache {
	public static final int DEFAULT_SIZE = 27;

	private static @Nullable String loadedWorld;
	private static @Nullable List<ItemStack> items;
	private static long openedAtMs;

	private EnderChestCache() {
	}

	public static boolean isEnderChest(final AbstractContainerScreen<?> screen) {
		if (!(screen.getMenu() instanceof ChestMenu menu)) {
			return false;
		}
		if (menu.getRowCount() < 1 || menu.getRowCount() > 6) {
			return false;
		}
		if (screen.getTitle().getContents() instanceof TranslatableContents title && title.getKey().equals("container.enderchest")) {
			return true;
		}
		String plain = screen.getTitle().getString().toLowerCase(Locale.ROOT);
		return plain.contains("ender chest") || plain.contains("enderchest");
	}

	/** Called when an ender chest screen opens so we can guard against high-ping empty closes. */
	public static void opened() {
		openedAtMs = Util.getMillis();
	}

	/** Called when an ender chest screen closes: stores what it held. */
	public static void closed(final Minecraft minecraft, final AbstractContainerScreen<?> screen) {
		String world = DataStore.worldKey(minecraft);
		if (world == null || minecraft.level == null || !(screen.getMenu() instanceof ChestMenu menu)) {
			return;
		}

		int size = Math.min(menu.getRowCount() * 9, menu.slots.size());
		List<ItemStack> contents = new ArrayList<>(size);
		boolean anyNonEmpty = false;
		for (int i = 0; i < size; i++) {
			ItemStack stack = menu.getSlot(i).getItem().copy();
			if (!stack.isEmpty()) {
				anyNonEmpty = true;
			}
			contents.add(stack);
		}

		// High-ping guard: if closed within 300ms of opening while completely empty and we already had cached items,
		// the server's SetContent packet likely hadn't arrived yet — don't wipe the cache!
		List<ItemStack> existing = items(minecraft);
		if (!anyNonEmpty && Util.getMillis() - openedAtMs < 300L && existing != null && existing.stream().anyMatch(s -> !s.isEmpty())) {
			return;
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
		int size = Math.max(DEFAULT_SIZE, json.size());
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
