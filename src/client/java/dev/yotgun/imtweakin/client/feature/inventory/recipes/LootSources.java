package dev.yotgun.imtweakin.client.feature.inventory.recipes;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.block.Block;
import org.jspecify.annotations.Nullable;

/**
 * Ways to get an item that are not recipes: blocks that drop it, mobs, chests, fishing, bartering and so on. Found
 * by reading every loot table (as JSON) for the items it names. Chances are not shown, only where an item can come
 * from.
 */
public final class LootSources {
	/** One loot table that can give the item, ready to show: an icon and a line of text. */
	public record Source(ItemStack icon, Component label, Identifier table) {
	}

	private LootSources() {
	}

	static Map<Item, List<Source>> index(final Map<Identifier, JsonElement> tables) {
		Map<Identifier, Set<Identifier>> items = new HashMap<>();
		Map<Identifier, Set<Identifier>> nested = new HashMap<>();
		for (Map.Entry<Identifier, JsonElement> table : tables.entrySet()) {
			Set<Identifier> found = new LinkedHashSet<>();
			Set<Identifier> references = new LinkedHashSet<>();
			scan(table.getValue(), found, references);
			items.put(table.getKey(), found);
			nested.put(table.getKey(), references);
		}

		Map<Item, List<Source>> result = new HashMap<>();
		for (Identifier table : tables.keySet()) {
			Set<Identifier> all = new LinkedHashSet<>();
			collect(table, items, nested, all, 0);
			Source source = null;
			for (Identifier itemId : all) {
				Item item = BuiltInRegistries.ITEM.getOptional(itemId).orElse(null);
				if (item == null || item == Items.AIR || isSelfDrop(table, item)) {
					continue;
				}

				if (source == null) {
					source = describe(table);
				}

				result.computeIfAbsent(item, i -> new ArrayList<>()).add(source);
			}
		}

		return result;
	}

	private static void collect(final Identifier table, final Map<Identifier, Set<Identifier>> items, final Map<Identifier, Set<Identifier>> nested,
		final Set<Identifier> out, final int depth) {
		out.addAll(items.getOrDefault(table, Set.of()));
		if (depth < 4) {
			for (Identifier child : nested.getOrDefault(table, Set.of())) {
				collect(child, items, nested, out, depth + 1);
			}
		}
	}

	/** Finds item entries ({@code "type": "minecraft:item", "name": ...}) and references to other tables. */
	private static void scan(final JsonElement json, final Set<Identifier> items, final Set<Identifier> references) {
		if (json instanceof JsonArray array) {
			for (JsonElement element : array) {
				scan(element, items, references);
			}
		} else if (json instanceof JsonObject object) {
			String type = string(object, "type");
			if (type != null) {
				String plain = type.startsWith("minecraft:") ? type.substring("minecraft:".length()) : type;
				if (plain.equals("item")) {
					Identifier id = id(string(object, "name"));
					if (id != null) {
						items.add(id);
					}
				} else if (plain.equals("loot_table") && object.get("value") != null && object.get("value").isJsonPrimitive()) {
					Identifier id = id(object.get("value").getAsString());
					if (id != null) {
						references.add(id);
					}
				}
			}

			for (Map.Entry<String, JsonElement> entry : object.entrySet()) {
				if (entry.getValue().isJsonObject() || entry.getValue().isJsonArray()) {
					scan(entry.getValue(), items, references);
				}
			}
		}
	}

	private static @Nullable String string(final JsonObject object, final String key) {
		JsonElement element = object.get(key);
		return element != null && element.isJsonPrimitive() ? element.getAsString() : null;
	}

	private static @Nullable Identifier id(final @Nullable String text) {
		return text == null ? null : Identifier.tryParse(text);
	}

	/** A block dropping itself is not worth listing (dirt drops dirt). */
	private static boolean isSelfDrop(final Identifier table, final Item item) {
		if (!table.getPath().startsWith("blocks/")) {
			return false;
		}

		Block block = BuiltInRegistries.BLOCK.getOptional(table.withPath(table.getPath().substring("blocks/".length()))).orElse(null);
		return block != null && block.asItem() == item;
	}

	private static Source describe(final Identifier table) {
		String path = table.getPath();
		String[] parts = path.split("/");
		String kind = parts[0];
		String rest = path.substring(Math.min(path.length(), kind.length() + 1));
		Component name = Component.literal(humanize(parts[parts.length - 1]));
		return switch (kind) {
			case "blocks" -> {
				Block block = BuiltInRegistries.BLOCK.getOptional(table.withPath(rest)).orElse(null);
				ItemStack icon = block == null || block.asItem() == Items.AIR ? new ItemStack(Items.STONE) : new ItemStack(block);
				yield new Source(icon, Component.translatable("imtweakin.recipes.source.block", block == null ? name : block.getName()), table);
			}
			case "entities" -> {
				EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.getOptional(table.withPath(parts.length > 1 ? parts[1] : rest)).orElse(null);
				ItemStack icon = type == null ? new ItemStack(Items.BONE)
					: SpawnEggItem.byId(type).map(holder -> new ItemStack(holder.value())).orElse(new ItemStack(Items.BONE));
				yield new Source(icon, Component.translatable("imtweakin.recipes.source.entity", type == null ? name : type.getDescription()), table);
			}
			case "chests" -> new Source(new ItemStack(Items.CHEST), Component.translatable("imtweakin.recipes.source.chest", name), table);
			case "archaeology" -> new Source(new ItemStack(Items.BRUSH), Component.translatable("imtweakin.recipes.source.archaeology", name), table);
			case "shearing" -> new Source(new ItemStack(Items.SHEARS), Component.translatable("imtweakin.recipes.source.shearing", name), table);
			case "spawners", "equipment", "dispensers", "pots" ->
				new Source(new ItemStack(Items.TRIAL_KEY), Component.translatable("imtweakin.recipes.source.trial", name), table);
			case "gameplay" -> gameplay(table, rest, name);
			default -> new Source(new ItemStack(Items.PAPER), name, table);
		};
	}

	private static Source gameplay(final Identifier table, final String rest, final Component name) {
		if (rest.startsWith("fishing")) {
			return new Source(new ItemStack(Items.FISHING_ROD), Component.translatable("imtweakin.recipes.source.fishing"), table);
		}

		if (rest.startsWith("piglin_bartering")) {
			return new Source(new ItemStack(Items.GOLD_INGOT), Component.translatable("imtweakin.recipes.source.bartering"), table);
		}

		if (rest.startsWith("hero_of_the_village")) {
			return new Source(new ItemStack(Items.EMERALD), Component.translatable("imtweakin.recipes.source.hero", name), table);
		}

		return new Source(new ItemStack(Items.PAPER), Component.translatable("imtweakin.recipes.source.gameplay", name), table);
	}

	/** {@code village_weaponsmith} → {@code Village Weaponsmith}. */
	static String humanize(final String id) {
		StringBuilder out = new StringBuilder();
		for (String word : id.split("_")) {
			if (word.isEmpty()) {
				continue;
			}

			if (!out.isEmpty()) {
				out.append(' ');
			}

			out.append(word.substring(0, 1).toUpperCase(Locale.ROOT)).append(word.substring(1));
		}

		return out.toString();
	}
}
