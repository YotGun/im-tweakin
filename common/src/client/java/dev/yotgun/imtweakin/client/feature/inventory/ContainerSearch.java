package dev.yotgun.imtweakin.client.feature.inventory;

import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.mixin.AbstractContainerScreenAccessor;
import java.util.IdentityHashMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import org.jspecify.annotations.Nullable;

/**
 * #59 Container search: sits cleanly above the top-right edge of container screens so it never overlaps long or
 * renamed chest titles, with a quick clear button and Ctrl+F focus shortcut.
 */
public final class ContainerSearch {
	private static final int WIDTH = 84;
	private static final int CLEAR_W = 12;
	/** Kept across re-inits (resizing the window) of the same screen, cleared when it closes. */
	private static String query = "";
	private static @Nullable EditBox box;
	private static @Nullable Button clearButton;
	/** Per slot: the stack the result was worked out for, and the result. Avoids building strings every frame. */
	private static final Map<Slot, Match> CACHE = new IdentityHashMap<>();
	private static String cachedQuery = "";

	private ContainerSearch() {
	}

	public static void add(final AbstractContainerScreen<?> screen, final Minecraft minecraft) {
		box = null;
		clearButton = null;
		if (!Modules.CONTAINER_SEARCH.enabled() || screen.getMenu().slots.stream().noneMatch(Slots::isContainerStorage)) {
			return;
		}

		AbstractContainerScreenAccessor access = (AbstractContainerScreenAccessor) screen;
		EditBox search = new EditBox(minecraft.font, 0, 0, WIDTH, 12, Component.translatable("imtweakin.search"));
		search.setMaxLength(50);
		search.setHint(Component.translatable("imtweakin.search.hint").withStyle(ChatFormatting.DARK_GRAY));
		search.setValue(query);
		Button clear = Button.builder(Component.literal("×"), b -> {
			search.setValue("");
			query = "";
			b.setVisible(false);
		}).bounds(0, 0, CLEAR_W, 12).build();
		clear.setVisible(!query.isEmpty());
		search.setResponder(value -> {
			query = value;
			clear.setVisible(!value.isEmpty());
		});
		box = search;
		clearButton = clear;
		position(access);
		var widgets = dev.yotgun.imtweakin.client.platform.ClientPlatform.INSTANCE.widgets(screen);
		widgets.add(search);
		widgets.add(clear);
	}

	/** Focuses the search box (e.g. via Ctrl+F). */
	public static boolean focus(AbstractContainerScreen<?> screen) {
		if (box == null || !box.isVisible() || !screen.children().contains(box)) {
			return false;
		}
		screen.setFocused(box);
		return true;
	}

	/** Places the search bar neatly above the container's top-right edge so it never overlaps long chest titles. */
	public static void position(final AbstractContainerScreenAccessor screen) {
		if (box != null) {
			int right = screen.imtweakin$leftPos() + screen.imtweakin$imageWidth();
			int y = screen.imtweakin$topPos() >= 15 ? screen.imtweakin$topPos() - 14 : screen.imtweakin$topPos() + 3;
			int x = right - WIDTH - (clearButton != null ? CLEAR_W + 1 : 0);
			box.setPosition(x, y);
			if (clearButton != null) {
				clearButton.setPosition(x + WIDTH + 1, y);
			}
		}
	}

	public static void closed() {
		query = "";
		box = null;
		clearButton = null;
		CACHE.clear();
	}

	/** Darkens slots that don't match the search. */
	public static void extract(final GuiGraphicsExtractor graphics, final AbstractContainerMenu menu, final int left, final int top) {
		if (box == null || query.isBlank()) {
			return;
		}

		String needle = query.trim().toLowerCase(Locale.ROOT);
		if (!needle.equals(cachedQuery)) {
			cachedQuery = needle;
			CACHE.clear();
		}

		for (Slot slot : menu.slots) {
			ItemStack stack = slot.getItem();
			if (!slot.isActive()) {
				continue;
			}

			if (stack.isEmpty()) {
				// Empty slots never match, so they are darkened too and only the matches stand out.
				graphics.fill(left + slot.x, top + slot.y, left + slot.x + 16, top + slot.y + 16, 0xC0000000);
				continue;
			}

			Match match = CACHE.get(slot);
			if (match == null || match.stack != stack || match.count != stack.getCount()) {
				match = new Match(stack, stack.getCount(), matches(stack, needle));
				CACHE.put(slot, match);
			}

			if (!match.matches) {
				int x = left + slot.x;
				int y = top + slot.y;
				graphics.fill(x, y, x + 16, y + 16, 0xC0000000);
			}
		}
	}

	private static boolean matches(final ItemStack stack, final String needle) {
		if (stack.getHoverName().getString().toLowerCase(Locale.ROOT).contains(needle)
			|| BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().replace('_', ' ').contains(needle)) {
			return true;
		}

		return enchantmentsMatch(stack.get(DataComponents.ENCHANTMENTS), needle) || enchantmentsMatch(stack.get(DataComponents.STORED_ENCHANTMENTS), needle);
	}

	private static boolean enchantmentsMatch(final @Nullable ItemEnchantments enchantments, final String needle) {
		if (enchantments == null || enchantments.isEmpty()) {
			return false;
		}

		for (Holder<Enchantment> enchantment : enchantments.keySet()) {
			if (enchantment.value().description().getString().toLowerCase(Locale.ROOT).contains(needle)) {
				return true;
			}
		}

		return false;
	}

	private record Match(ItemStack stack, int count, boolean matches) {
	}
}
