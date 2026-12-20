package dev.yotgun.imtweakin.client.feature.inventory.recipes;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.JsonOps;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.ServerPacksSource;
import net.minecraft.util.Util;
import net.minecraft.util.context.ContextMap;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.display.FurnaceRecipeDisplay;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.item.crafting.display.ShapedCraftingRecipeDisplay;
import net.minecraft.world.item.crafting.display.ShapelessCraftingRecipeDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplayContext;
import net.minecraft.world.item.crafting.display.SmithingRecipeDisplay;
import net.minecraft.world.item.crafting.display.StonecutterRecipeDisplay;
import net.minecraft.world.level.storage.loot.LootTable;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Every recipe and loot table, indexed by the items they give and use. In singleplayer it reads the world's own
 * recipes and loot tables (data packs included); on a server, where the client is never sent recipes, it reads the
 * vanilla ones built into the game, so custom server recipes are missing there.
 *
 * <p>Built on a background thread the first time it is needed in a world, and dropped when the world changes.
 */
public final class RecipeIndex {
	private static final Logger LOGGER = LoggerFactory.getLogger("imtweakin/recipes");
	private static @Nullable RecipeIndex current;
	private static @Nullable ClientLevel currentLevel;
	private static @Nullable CompletableFuture<RecipeIndex> loading;

	/** One recipe as the recipe book shows it, with its slots already resolved to items. */
	public record Entry(RecipeDisplay display, List<List<ItemStack>> inputs, List<ItemStack> results, ItemStack station) {
	}

	private final Map<Item, List<Entry>> byResult = new HashMap<>();
	private final Map<Item, List<Entry>> byInput = new HashMap<>();
	private final Map<Item, List<LootSources.Source>> loot;
	private final boolean vanillaOnly;

	private RecipeIndex(final List<Entry> entries, final Map<Item, List<LootSources.Source>> loot, final boolean vanillaOnly) {
		this.loot = loot;
		this.vanillaOnly = vanillaOnly;
		for (Entry entry : entries) {
			for (Item item : items(entry.results())) {
				this.byResult.computeIfAbsent(item, i -> new ArrayList<>()).add(entry);
			}

			Set<Item> used = new LinkedHashSet<>();
			for (List<ItemStack> input : entry.inputs()) {
				used.addAll(items(input));
			}

			for (Item item : used) {
				this.byInput.computeIfAbsent(item, i -> new ArrayList<>()).add(entry);
			}
		}

		Comparator<Entry> order = Comparator.comparing(e -> category(e.display()));
		this.byResult.values().forEach(list -> list.sort(order));
		this.byInput.values().forEach(list -> list.sort(order));
	}

	private record Inputs(List<Recipe<?>> recipes, HolderLookup.Provider registries) {
		static Inputs snapshot(MinecraftServer server) {
			List<Recipe<?>> recipes = new ArrayList<>();
			for (RecipeHolder<?> holder : server.getRecipeManager().getRecipes()) {
				recipes.add(holder.value());
			}
			return new Inputs(List.copyOf(recipes), server.reloadableRegistries().lookup());
		}
	}

	static void start() {
		if (loading == null && current == null) {
			currentLevel = null;
		}
		get();
	}

	/** The index for the current world, or null while it is still being built (call again next frame). */
	public static @Nullable RecipeIndex get() {
		Minecraft minecraft = Minecraft.getInstance();
		ClientLevel level = minecraft.level;
		if (level == null) {
			return null;
		}

		if (level != currentLevel) {
			clear();
			currentLevel = level;
			MinecraftServer server = minecraft.getSingleplayerServer();
			ContextMap context = SlotDisplayContext.fromLevel(level);
			HolderLookup.Provider clientRegistries = level.registryAccess();
			loading = server == null
				? CompletableFuture.supplyAsync(() -> build(null, context, clientRegistries), Util.backgroundExecutor())
				: server.submit(() -> Inputs.snapshot(server))
					.thenApplyAsync(inputs -> build(inputs, context, clientRegistries), Util.backgroundExecutor());
		}

		if (current == null && loading != null && loading.isDone()) {
			try {
				current = loading.getNow(null);
			} catch (java.util.concurrent.CompletionException | java.util.concurrent.CancellationException e) {
				LOGGER.warn("Recipe lookup failed. Reopen to retry.", e);
			} finally {
				loading = null;
			}
		}

		return current;
	}

	/** Drops the index, e.g. after leaving a world or reloading data packs. */
	public static void clear() {
		if (loading != null) {
			loading.cancel(false);
		}
		currentLevel = null;
		current = null;
		loading = null;
	}

	public List<Entry> recipesFor(final Item item) {
		return this.byResult.getOrDefault(item, List.of());
	}

	public List<Entry> usesOf(final Item item) {
		return this.byInput.getOrDefault(item, List.of());
	}

	public List<LootSources.Source> lootFor(final Item item) {
		return this.loot.getOrDefault(item, List.of());
	}

	/** True on servers, where only the vanilla recipes are known. */
	public boolean vanillaOnly() {
		return this.vanillaOnly;
	}

	/** Sort key so crafting comes first, then furnaces, stonecutter and smithing. */
	private static int category(final RecipeDisplay display) {
		if (display instanceof ShapedCraftingRecipeDisplay || display instanceof ShapelessCraftingRecipeDisplay) {
			return 0;
		}

		if (display instanceof FurnaceRecipeDisplay) {
			return 1;
		}

		return display instanceof StonecutterRecipeDisplay ? 2 : 3;
	}

	private static Set<Item> items(final List<ItemStack> stacks) {
		Set<Item> result = new LinkedHashSet<>();
		for (ItemStack stack : stacks) {
			if (!stack.isEmpty()) {
				result.add(stack.getItem());
			}
		}

		return result;
	}

	private static RecipeIndex build(final @Nullable Inputs inputs, final ContextMap context, final HolderLookup.Provider clientRegistries) {
		long start = System.nanoTime();
		List<Recipe<?>> recipes = new ArrayList<>();
		Map<Identifier, JsonElement> lootTables = new LinkedHashMap<>();
		try {
			if (inputs != null) {
				recipes.addAll(inputs.recipes());
				HolderLookup.Provider lookup = inputs.registries();
				DynamicOps<JsonElement> ops = lookup.createSerializationContext(JsonOps.INSTANCE);
				lookup.lookupOrThrow(Registries.LOOT_TABLE).listElements().forEach(holder ->
					LootTable.DIRECT_CODEC.encodeStart(ops, holder.value()).ifSuccess(json -> lootTables.put(holder.key().identifier(), json)));
			} else {
				readVanilla(clientRegistries, recipes, lootTables);
			}
		} catch (RuntimeException e) {
			LOGGER.error("Could not read recipes", e);
		}

		List<Entry> entries = new ArrayList<>();
		for (Recipe<?> recipe : recipes) {
			try {
				for (RecipeDisplay display : recipe.display()) {
					Entry entry = entry(display, context);
					if (entry != null) {
						entries.add(entry);
					}
				}
			} catch (RuntimeException e) {
				LOGGER.debug("Skipping a recipe that could not be shown", e);
			}
		}

		Map<Item, List<LootSources.Source>> loot = LootSources.index(lootTables);
		LOGGER.info("Indexed {} recipes and {} loot tables in {} ms", entries.size(), lootTables.size(), (System.nanoTime() - start) / 1_000_000);
		return new RecipeIndex(entries, loot, inputs == null);
	}

	private static void readVanilla(final HolderLookup.Provider registries, final Collection<Recipe<?>> recipes, final Map<Identifier, JsonElement> lootTables) {
		DynamicOps<JsonElement> ops = registries.createSerializationContext(JsonOps.INSTANCE);
		try (PackResources pack = ServerPacksSource.createVanillaPackSource().fullResources()) {
			pack.listResources(PackType.SERVER_DATA, Identifier.DEFAULT_NAMESPACE, "recipe", (id, supplier) -> {
				JsonElement json = read(supplier);
				if (json != null) {
					Recipe.DIRECT_CODEC.parse(ops, json).ifSuccess(recipes::add);
				}
			});
			pack.listResources(PackType.SERVER_DATA, Identifier.DEFAULT_NAMESPACE, "loot_table", (id, supplier) -> {
				JsonElement json = read(supplier);
				if (json != null) {
					String path = id.getPath();
					if (path.startsWith("loot_table/") && path.endsWith(".json")) {
						lootTables.put(id.withPath(path.substring("loot_table/".length(), path.length() - ".json".length())), json);
					}
				}
			});
		}
	}

	private static @Nullable JsonElement read(final net.minecraft.server.packs.resources.IoSupplier<InputStream> supplier) {
		try (Reader reader = new InputStreamReader(supplier.get(), StandardCharsets.UTF_8)) {
			return JsonParser.parseReader(reader);
		} catch (Exception e) {
			return null;
		}
	}

	private static @Nullable Entry entry(final RecipeDisplay display, final ContextMap context) {
		List<SlotDisplay> inputs = switch (display) {
			case ShapedCraftingRecipeDisplay shaped -> shaped.ingredients();
			case ShapelessCraftingRecipeDisplay shapeless -> shapeless.ingredients();
			case FurnaceRecipeDisplay furnace -> List.of(furnace.ingredient());
			case StonecutterRecipeDisplay stonecutter -> List.of(stonecutter.input());
			case SmithingRecipeDisplay smithing -> List.of(smithing.template(), smithing.base(), smithing.addition());
			default -> null;
		};
		if (inputs == null) {
			return null;
		}

		List<List<ItemStack>> resolved = new ArrayList<>();
		for (SlotDisplay input : inputs) {
			resolved.add(input.resolveForStacks(context));
		}

		List<ItemStack> results = display.result().resolveForStacks(context);
		if (results.isEmpty()) {
			return null;
		}

		ItemStack station = display.craftingStation().resolveForFirstStack(context);
		if (station.isEmpty() && (display instanceof ShapedCraftingRecipeDisplay || display instanceof ShapelessCraftingRecipeDisplay)) {
			station = new ItemStack(Items.CRAFTING_TABLE);
		}

		return new Entry(display, resolved, results, station);
	}

	/** Every item the search can find, in creative-menu-like registry order. */
	public static List<Item> searchable(final ClientLevel level) {
		List<Item> items = new ArrayList<>();
		for (Item item : BuiltInRegistries.ITEM) {
			if (item != Items.AIR && item.isEnabled(level.enabledFeatures())) {
				items.add(item);
			}
		}

		return items;
	}
}
