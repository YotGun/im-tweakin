package dev.yotgun.imtweakin.client.gui.ui;

import dev.yotgun.imtweakin.client.config.Category;
import dev.yotgun.imtweakin.client.config.Module;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.world.item.Items;

/**
 * Which item stands for which feature and category. Picked so the item hints at what the feature does
 * (an axe for Shield Cooldown because axes disable shields, a spectral arrow for Entity Outlines, ...).
 */
public final class Icons {
	private static final Icon FALLBACK = Icon.texture("paper");
	private static final Map<String, Icon> MODULES = new HashMap<>();
	private static final Map<Category, Icon> CATEGORIES = new HashMap<>();
	public static final Icon ALL = Icon.of(Items.NETHER_STAR, "nether_star");
	public static final Icon ENABLED = Icon.of(Items.DYE.lime(), "lime_dye");
	public static final Icon GENERAL = Icon.of(Items.COMPARATOR, "comparator");
	public static final Icon SEED_MAP = Icon.of(Items.FILLED_MAP, "filled_map");

	static {
		CATEGORIES.put(Category.PVP, Icon.of(Items.DIAMOND_SWORD, "diamond_sword"));
		CATEGORIES.put(Category.HUD, Icon.of(Items.COMPASS, "compass_00"));
		CATEGORIES.put(Category.CAMERA, Icon.of(Items.SPYGLASS, "spyglass"));
		CATEGORIES.put(Category.INVENTORY, Icon.of(Items.CHEST, "bundle"));
		CATEGORIES.put(Category.SURVIVAL, Icon.of(Items.IRON_PICKAXE, "iron_pickaxe"));
		CATEGORIES.put(Category.AUTOMATION, Icon.of(Items.REDSTONE, "redstone"));
		CATEGORIES.put(Category.CHEATS, Icon.of(Items.ELYTRA, "elytra"));
		CATEGORIES.put(Category.WAYPOINTS, Icon.of(Items.LODESTONE, "compass_00"));
		CATEGORIES.put(Category.SCREENSHOTS, Icon.of(Items.GLOW_ITEM_FRAME, "glow_item_frame"));
		CATEGORIES.put(Category.SEED_MAP, SEED_MAP);
		CATEGORIES.put(Category.GENERAL, GENERAL);

		// PvP visuals
		module("low_fire", Icon.of(Items.CAMPFIRE, "campfire"));
		module("better_totem", Icon.of(Items.TOTEM_OF_UNDYING, "totem_of_undying"));
		module("short_sword", Icon.of(Items.DIAMOND_SWORD, "diamond_sword"));
		module("low_shield", Icon.of(Items.SHIELD, "armadillo_scute"));
		module("hit_color", Icon.of(Items.DYE.red(), "red_dye"));
		module("held_items", Icon.of(Items.IRON_SWORD, "iron_sword"));
		module("hide_hand_zoom", Icon.of(Items.SPYGLASS, "spyglass"));
		module("damage_tilt", Icon.of(Items.CACTUS, "arrow"));
		module("view_bobbing", Icon.of(Items.IRON_BOOTS, "iron_boots"));
		module("particles", Icon.of(Items.FIREWORK_ROCKET, "firework_rocket"));
		module("clear_liquids", Icon.of(Items.WATER_BUCKET, "water_bucket"));
		module("potion_visuals", Icon.of(Items.FERMENTED_SPIDER_EYE, "fermented_spider_eye"));
		module("better_hitboxes", Icon.block(Items.TARGET, "target_top"));
		module("no_render", Icon.of(Items.BARRIER, "barrier"));
		// PvP HUD
		module("armor_hud", Icon.of(Items.DIAMOND_CHESTPLATE, "diamond_chestplate"));
		module("held_item_info", Icon.of(Items.DIAMOND_PICKAXE, "diamond_pickaxe"));
		module("potion_hud", Icon.of(Items.BREWING_STAND, "brewing_stand"));
		module("pearl_cooldown", Icon.of(Items.ENDER_PEARL, "ender_pearl"));
		module("shield_cooldown", Icon.of(Items.IRON_AXE, "iron_axe"));
		module("attack_cooldown", Icon.of(Items.NETHERITE_SWORD, "netherite_sword"));
		module("cps", Icon.of(Items.CLOCK, "clock_00"));
		module("keystrokes", Icon.of(Items.STONE_BUTTON, "flint"));
		module("combo_reach", Icon.of(Items.MACE, "mace"));
		module("target_info", Icon.of(Items.TARGET, "ender_eye"));
		module("durability_warning", Icon.texture("elytra_broken"));
		module("ping_tps", Icon.of(Items.REPEATER, "repeater"));
		// HUD
		module("coordinates", Icon.of(Items.COMPASS, "compass_00"));
		module("fps", Icon.of(Items.PAINTING, "painting"));
		module("clock", Icon.of(Items.CLOCK, "clock_00"));
		module("speed", Icon.of(Items.SUGAR, "sugar"));
		module("food_info", Icon.of(Items.COOKED_BEEF, "cooked_beef"));
		module("light_overlay", Icon.of(Items.TORCH, "glowstone_dust"));
		module("name_protect", Icon.of(Items.NAME_TAG, "name_tag"));
		module("better_tab", Icon.of(Items.PLAYER_HEAD, "name_tag"));
		module("boss_bars", Icon.of(Items.NETHER_STAR, "nether_star"));
		module("armor_bar_colors", Icon.of(Items.DIAMOND_CHESTPLATE, "diamond_chestplate"));
		module("better_locator_bar", Icon.of(Items.RECOVERY_COMPASS, "recovery_compass_00"));
		module("waila", Icon.of(Items.SPYGLASS, "spyglass"));
		module("chunk_entity_hud", Icon.of(Items.SLIME_BALL, "slime_ball"));
		module("music_hud", Icon.of(Items.MUSIC_DISC_5, "music_disc_5"));
		module("better_crosshair", Icon.guiSprite("hud/crosshair", 15));
		// Camera
		module("zoom", Icon.of(Items.SPYGLASS, "spyglass"));
		module("freelook", Icon.of(Items.ENDER_EYE, "ender_eye"));
		module("freecam", Icon.of(Items.PHANTOM_MEMBRANE, "phantom_membrane"));
		module("fullbright", Icon.of(Items.LANTERN, "lantern"));
		module("fov_effects", Icon.of(Items.FEATHER, "feather"));
		module("third_person", Icon.of(Items.ARMOR_STAND, "armor_stand"));
		module("sky", Icon.block(Items.WOOL.lightBlue(), "light_blue_wool"));
		module("time_changer", Icon.of(Items.CLOCK, "clock_00"));
		module("weather_changer", Icon.of(Items.WATER_BUCKET, "water_bucket"));
		module("item_physics", Icon.of(Items.APPLE, "apple"));
		module("glowing_ores", Icon.block(Items.DIAMOND_ORE, "diamond_ore"));
		module("connected_textures", Icon.block(Items.GLASS, "glass"));
		module("dynamic_lighting", Icon.of(Items.SOUL_TORCH, "soul_torch"));
		module("motion_blur", Icon.of(Items.WIND_CHARGE, "wind_charge"));
		// Inventory & items
		module("shulker_preview", Icon.of(Items.SHULKER_BOX, "shulker_shell"));
		module("map_preview", Icon.of(Items.MAP, "map"));
		module("bundle_preview", Icon.of(Items.BUNDLE, "bundle"));
		module("inventory_sort", Icon.of(Items.HOPPER, "hopper"));
		module("mouse_tweaks", Icon.of(Items.LEAD, "lead"));
		module("item_lock", Icon.of(Items.TRIAL_KEY, "trial_key"));
		module("durability_colors", Icon.of(Items.ANVIL, "iron_ingot"));
		module("tooltip_info", Icon.of(Items.KNOWLEDGE_BOOK, "knowledge_book"));
		module("pickup_notifications", Icon.of(Items.GOLD_NUGGET, "gold_nugget"));
		module("hotbar_count", Icon.of(Items.ARROW, "arrow"));
		module("container_search", Icon.of(Items.BARREL, "chest_minecart"));
		module("hotbar_swap", Icon.block(Items.OAK_SHELF, "oak_shelf"));
		module("recipe_lookup", Icon.block(Items.CRAFTING_TABLE, "crafting_table_front"));
		module("dark_mode", Icon.block(Items.TINTED_GLASS, "tinted_glass"));
		module("container_actions", Icon.of(Items.CHEST_MINECART, "chest_minecart"));
		// Survival
		module("toggle_sprint", Icon.of(Items.GOLDEN_BOOTS, "golden_boots"));
		module("auto_reconnect", Icon.of(Items.RECOVERY_COMPASS, "recovery_compass_00"));
		module("death_coords", Icon.of(Items.BONE, "bone"));
		module("waypoints", Icon.of(Items.LODESTONE, "compass_00"));
		module("seed_map", SEED_MAP);
		module("block_outline", Icon.of(Items.ITEM_FRAME, "item_frame"));
		module("entity_outlines", Icon.of(Items.SPECTRAL_ARROW, "spectral_arrow"));
		module("tool_protection", Icon.of(Items.NETHERITE_PICKAXE, "netherite_pickaxe"));
		module("bow_swap", Icon.of(Items.BOW, "bow"));
		module("placement_preview", Icon.of(Items.SCAFFOLDING, "stick"));
		module("beacon_range", Icon.of(Items.BEACON, "nether_star"));
		module("unfocused", Icon.of(Items.MUSIC_DISC_CAT, "music_disc_cat"));
		module("chat_tweaks", Icon.of(Items.WRITABLE_BOOK, "writable_book"));
		module("better_f3", Icon.of(Items.COMMAND_BLOCK, "command_block_minecart"));
		module("safe_walk", Icon.of(Items.LEATHER_BOOTS, "leather_boots"));
		module("no_axe_strip", Icon.of(Items.STONE_AXE, "stone_axe"));
		module("sign_copy", Icon.of(Items.OAK_SIGN, "oak_sign"));
		module("socd", Icon.of(Items.LEVER, "flint"));
		module("sound_blocker", Icon.of(Items.JUKEBOX, "music_disc_11"));
		module("breadcrumbs", Icon.of(Items.BREAD, "bread"));
		module("trajectories", Icon.of(Items.CROSSBOW, "crossbow_standby"));
		module("radius_overlays", Icon.block(Items.SPAWNER, "spawner"));
		module("horse_stats", Icon.of(Items.SADDLE, "saddle"));
		module("screenshot_manager", Icon.of(Items.GLOW_ITEM_FRAME, "glow_item_frame"));
		module("mouse_tuning", Icon.of(Items.CALIBRATED_SCULK_SENSOR, "amethyst_shard"));
		// Automation
		module("auto_replant", Icon.of(Items.WHEAT_SEEDS, "wheat_seeds"));
		module("villager_refresh", Icon.of(Items.EMERALD, "emerald"));
		module("autoclicker", Icon.of(Items.COMPARATOR, "comparator"));
		module("auto_replenish", Icon.block(Items.DISPENSER, "dispenser_front"));
		module("auto_tool", Icon.of(Items.IRON_PICKAXE, "iron_pickaxe"));
		module("auto_elytra", Icon.of(Items.ELYTRA, "elytra"));
		module("auto_respawn", Icon.of(Items.RESPAWN_ANCHOR, "totem_of_undying"));
		module("anti_afk", Icon.of(Items.REDSTONE_TORCH, "redstone"));
		module("auto_fish", Icon.of(Items.FISHING_ROD, "fishing_rod"));
		// Cheats
		module("flight", Icon.of(Items.FEATHER, "feather"));
		module("boat_fly", Icon.of(Items.OAK_BOAT, "oak_boat"));
		module("xray", Icon.block(Items.DIAMOND_ORE, "diamond_ore"));
		module("block_highlights", Icon.block(Items.SPAWNER, "spawner"));
		module("air_place", Icon.block(Items.GLASS, "glass"));
		module("no_click_cooldown", Icon.of(Items.STONE_BUTTON, "flint"));
		module("scaffold", Icon.of(Items.SCAFFOLDING, "stick"));
		module("no_fall", Icon.of(Items.SLIME_BALL, "slime_ball"));

		module("interface", GENERAL);
	}

	private Icons() {
	}

	private static void module(final String id, final Icon icon) {
		MODULES.put(id, icon);
	}

	public static Icon of(final Module module) {
		return MODULES.getOrDefault(module.id(), FALLBACK);
	}

	public static Icon of(final Category category) {
		return CATEGORIES.getOrDefault(category, FALLBACK);
	}
}
