package dev.yotgun.imtweakin.client.config;

import dev.yotgun.imtweakin.client.config.Choices.ClickerButton;
import dev.yotgun.imtweakin.client.config.Choices.ClickerMode;
import dev.yotgun.imtweakin.client.config.Choices.ClockFormat;
import dev.yotgun.imtweakin.client.config.Choices.CooldownStyle;
import dev.yotgun.imtweakin.client.config.Choices.DurabilityDisplay;
import dev.yotgun.imtweakin.client.config.Choices.FullbrightMode;
import dev.yotgun.imtweakin.client.config.Choices.HealthStyle;
import dev.yotgun.imtweakin.client.config.Choices.HealthTargets;
import dev.yotgun.imtweakin.client.config.Choices.HotbarRow;
import dev.yotgun.imtweakin.client.config.Choices.HudLayout;
import dev.yotgun.imtweakin.client.config.Choices.KeyMode;
import dev.yotgun.imtweakin.client.config.Choices.LightOverlayMode;
import dev.yotgun.imtweakin.client.config.Choices.SortOrder;
import dev.yotgun.imtweakin.client.config.Choices.SpeedUnit;
import dev.yotgun.imtweakin.client.config.Choices.TiltDirection;
import dev.yotgun.imtweakin.client.config.Choices.TotemModel;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.Minecraft;

/**
 * Every module and setting of the mod. Feature code reads these static fields directly
 * (e.g. {@code Modules.LOW_FIRE.enabled()} and {@code Modules.LOW_FIRE_LOWER_BY.get()}), which is just a
 * field read, so it is fine to do every frame.
 *
 * <p>The numbers in the comments match PROGRESS.md.
 */
public final class Modules {
	private static final List<Module> ALL = new ArrayList<>();

	private static Module module(final String id, final Category category) {
		Module module = new Module(id, category);
		ALL.add(module);
		return module;
	}

	// =====================================================================================================
	// PvP visuals
	// =====================================================================================================

	// 1
	public static final Module LOW_FIRE = module("low_fire", Category.PVP_VISUALS).pvp().implemented();
	public static final SliderSetting LOW_FIRE_LOWER_BY = LOW_FIRE.percent("lower_by", 0.5);
	public static final BoolSetting LOW_FIRE_HIDE = LOW_FIRE.toggle("hide", false);
	public static final BoolSetting LOW_FIRE_WORLD = LOW_FIRE.toggle("world_fire", false);

	// 2, 3
	public static final Module TOTEM_ANIMATION = module("totem_animation", Category.PVP_VISUALS).pvp().implemented();
	public static final SliderSetting TOTEM_SCALE = TOTEM_ANIMATION.slider("scale", 0.6, 0.1, 2.0, 0.05, ValueFormat.PERCENT);
	public static final BoolSetting TOTEM_HIDE = TOTEM_ANIMATION.toggle("hide", false);
	public static final SliderSetting TOTEM_OFFSET_X = TOTEM_ANIMATION.slider("offset_x", 0.0, -1.0, 1.0, 0.01, ValueFormat.PERCENT);
	public static final SliderSetting TOTEM_OFFSET_Y = TOTEM_ANIMATION.slider("offset_y", 0.0, -1.0, 1.0, 0.01, ValueFormat.PERCENT);
	public static final SliderSetting TOTEM_DURATION = TOTEM_ANIMATION.slider("duration", 1.0, 0.25, 2.0, 0.05, ValueFormat.PERCENT);
	public static final ChoiceSetting<TotemModel> TOTEM_MODEL = TOTEM_ANIMATION.choice("model", TotemModel.TOTEM);
	public static final TextSetting TOTEM_PLAYER_NAME = TOTEM_ANIMATION.text("player_name", "", 16)
		.activeWhen(() -> Modules.TOTEM_MODEL.is(TotemModel.PLAYER_SKIN));

	// 4
	public static final Module LOW_SHIELD = module("low_shield", Category.PVP_VISUALS).pvp().implemented();
	public static final SliderSetting LOW_SHIELD_LOWER_BY = LOW_SHIELD.percent("lower_by", 0.3);

	// 5
	public static final Module HIT_COLOR = module("hit_color", Category.PVP_VISUALS).pvp().implemented();
	public static final ColorSetting HIT_COLOR_COLOR = HIT_COLOR.color("color", 0xB2FF0000, true);

	// 6
	public static final Module HELD_ITEMS = module("held_items", Category.PVP_VISUALS).implemented();
	public static final SliderSetting HELD_MAIN_X = HELD_ITEMS.slider("main_x", 0.0, -1.0, 1.0, 0.01, ValueFormat.DECIMAL);
	public static final SliderSetting HELD_OFF_X = HELD_ITEMS.slider("off_x", 0.0, -1.0, 1.0, 0.01, ValueFormat.DECIMAL);
	public static final SliderSetting HELD_MAIN_Y = HELD_ITEMS.slider("main_y", 0.0, -1.0, 1.0, 0.01, ValueFormat.DECIMAL);
	public static final SliderSetting HELD_OFF_Y = HELD_ITEMS.slider("off_y", 0.0, -1.0, 1.0, 0.01, ValueFormat.DECIMAL);
	public static final SliderSetting HELD_MAIN_Z = HELD_ITEMS.slider("main_z", 0.0, -1.0, 1.0, 0.01, ValueFormat.DECIMAL);
	public static final SliderSetting HELD_OFF_Z = HELD_ITEMS.slider("off_z", 0.0, -1.0, 1.0, 0.01, ValueFormat.DECIMAL);
	public static final SliderSetting HELD_MAIN_SCALE = HELD_ITEMS.slider("main_scale", 1.0, 0.1, 2.0, 0.05, ValueFormat.PERCENT);
	public static final SliderSetting HELD_OFF_SCALE = HELD_ITEMS.slider("off_scale", 1.0, 0.1, 2.0, 0.05, ValueFormat.PERCENT);
	public static final SliderSetting HELD_MAIN_PITCH = HELD_ITEMS.slider("main_pitch", 0.0, -180.0, 180.0, 1.0, ValueFormat.DEGREES);
	public static final SliderSetting HELD_OFF_PITCH = HELD_ITEMS.slider("off_pitch", 0.0, -180.0, 180.0, 1.0, ValueFormat.DEGREES);
	public static final SliderSetting HELD_MAIN_YAW = HELD_ITEMS.slider("main_yaw", 0.0, -180.0, 180.0, 1.0, ValueFormat.DEGREES);
	public static final SliderSetting HELD_OFF_YAW = HELD_ITEMS.slider("off_yaw", 0.0, -180.0, 180.0, 1.0, ValueFormat.DEGREES);
	public static final SliderSetting HELD_MAIN_ROLL = HELD_ITEMS.slider("main_roll", 0.0, -180.0, 180.0, 1.0, ValueFormat.DEGREES);
	public static final SliderSetting HELD_OFF_ROLL = HELD_ITEMS.slider("off_roll", 0.0, -180.0, 180.0, 1.0, ValueFormat.DEGREES);

	// 9
	public static final Module HIDE_HAND_ZOOM = module("hide_hand_zoom", Category.PVP_VISUALS).implemented();

	// 10
	public static final Module PUMPKIN_BLUR = module("pumpkin_blur", Category.PVP_VISUALS).pvp().implemented();
	public static final SliderSetting PUMPKIN_BLUR_OPACITY = PUMPKIN_BLUR.slider("opacity", 0.0, 0.0, 1.0, 0.01, ValueFormat.PERCENT_OR_OFF);

	// 11
	public static final Module POWDER_SNOW = module("powder_snow", Category.PVP_VISUALS).pvp().implemented();
	public static final SliderSetting POWDER_SNOW_OPACITY = POWDER_SNOW.slider("opacity", 0.0, 0.0, 1.0, 0.01, ValueFormat.PERCENT_OR_OFF);

	// 12, 18 (strength is the vanilla Accessibility option; the module toggle controls the direction)
	public static final Module DAMAGE_TILT = module("damage_tilt", Category.PVP_VISUALS).implemented();
	public static final VanillaOptionSetting DAMAGE_TILT_STRENGTH = DAMAGE_TILT.vanilla("strength", options -> options.damageTiltStrength());
	public static final ChoiceSetting<TiltDirection> DAMAGE_TILT_DIRECTION = DAMAGE_TILT.choice("direction", TiltDirection.CLASSIC);

	// 13
	public static final Module VIEW_BOBBING = module("view_bobbing", Category.PVP_VISUALS).implemented();
	public static final SliderSetting VIEW_BOBBING_STRENGTH = VIEW_BOBBING.slider("strength", 0.5, 0.0, 1.0, 0.01, ValueFormat.PERCENT_OR_OFF);
	public static final BoolSetting VIEW_BOBBING_HAND_ONLY = VIEW_BOBBING.toggle("hand_only", false);

	// 14
	public static final Module PARTICLES = module("particles", Category.PVP_VISUALS).pvp().implemented();
	public static final SliderSetting PARTICLES_CRIT = PARTICLES.slider("crit", 0.5, 0.0, 1.0, 0.05, ValueFormat.PERCENT_OR_OFF);
	public static final SliderSetting PARTICLES_ENCHANTED_HIT = PARTICLES.slider("enchanted_hit", 0.5, 0.0, 1.0, 0.05, ValueFormat.PERCENT_OR_OFF);
	public static final SliderSetting PARTICLES_TOTEM = PARTICLES.slider("totem", 0.5, 0.0, 1.0, 0.05, ValueFormat.PERCENT_OR_OFF);
	public static final SliderSetting PARTICLES_EXPLOSION = PARTICLES.slider("explosion", 0.5, 0.0, 1.0, 0.05, ValueFormat.PERCENT_OR_OFF);
	public static final SliderSetting PARTICLES_POTION = PARTICLES.slider("potion", 0.5, 0.0, 1.0, 0.05, ValueFormat.PERCENT_OR_OFF);
	public static final SliderSetting PARTICLES_BLOCK_BREAK = PARTICLES.slider("block_break", 1.0, 0.0, 1.0, 0.05, ValueFormat.PERCENT_OR_OFF);

	// 15
	public static final Module CLEAR_LIQUIDS = module("clear_liquids", Category.PVP_VISUALS).pvp().implemented();
	public static final SliderSetting CLEAR_LIQUIDS_WATER_FOG = CLEAR_LIQUIDS.slider("water_fog", 0.0, 0.0, 1.0, 0.01, ValueFormat.PERCENT_OR_OFF);
	public static final SliderSetting CLEAR_LIQUIDS_LAVA_FOG = CLEAR_LIQUIDS.slider("lava_fog", 0.25, 0.0, 1.0, 0.01, ValueFormat.PERCENT_OR_OFF);
	public static final BoolSetting CLEAR_LIQUIDS_HIDE_OVERLAY = CLEAR_LIQUIDS.toggle("hide_overlay", true);

	// 16
	public static final Module POTION_VISUALS = module("potion_visuals", Category.PVP_VISUALS).pvp().implemented();
	public static final BoolSetting POTION_VISUALS_HIDE_ALL = POTION_VISUALS.toggle("hide_all_negative", false);
	public static final SliderSetting POTION_VISUALS_BLINDNESS = POTION_VISUALS.slider("blindness", 0.5, 0.0, 1.0, 0.01, ValueFormat.PERCENT_OR_OFF)
		.activeWhen(() -> !Modules.POTION_VISUALS_HIDE_ALL.get());
	public static final VanillaOptionSetting POTION_VISUALS_DISTORTION = POTION_VISUALS.vanilla("distortion", options -> options.screenEffectScale());
	public static final VanillaOptionSetting POTION_VISUALS_DARKNESS = POTION_VISUALS.vanilla("darkness", options -> options.darknessEffectScale());

	// 17
	public static final Module END_CRYSTALS = module("end_crystals", Category.PVP_VISUALS).pvp().implemented();
	public static final SliderSetting END_CRYSTALS_SCALE = END_CRYSTALS.slider("scale", 0.8, 0.25, 1.5, 0.05, ValueFormat.PERCENT);
	public static final BoolSetting END_CRYSTALS_NO_BOUNCE = END_CRYSTALS.toggle("no_bounce", true);
	public static final BoolSetting END_CRYSTALS_NO_SPIN = END_CRYSTALS.toggle("no_spin", false);

	// =====================================================================================================
	// PvP HUD
	// =====================================================================================================

	// 19
	public static final Module ARMOR_HUD = module("armor_hud", Category.PVP_HUD).pvp().implemented();
	public static final HudPosition ARMOR_HUD_POSITION = ARMOR_HUD.hud(1.0, 0.9);
	public static final ChoiceSetting<DurabilityDisplay> ARMOR_HUD_DISPLAY = ARMOR_HUD.choice("display", DurabilityDisplay.PERCENT);
	public static final ChoiceSetting<HudLayout> ARMOR_HUD_LAYOUT = ARMOR_HUD.choice("layout", HudLayout.VERTICAL);

	// 20
	public static final Module HELD_ITEM_INFO = module("held_item_info", Category.PVP_HUD).pvp().implemented();
	public static final HudPosition HELD_ITEM_INFO_POSITION = HELD_ITEM_INFO.hud(0.92, 1.0);
	public static final BoolSetting HELD_ITEM_INFO_DURABILITY = HELD_ITEM_INFO.toggle("durability", true);
	public static final BoolSetting HELD_ITEM_INFO_COUNT = HELD_ITEM_INFO.toggle("count", true);

	// 21
	public static final Module POTION_HUD = module("potion_hud", Category.PVP_HUD).pvp().implemented();
	public static final HudPosition POTION_HUD_POSITION = POTION_HUD.hud(1.0, 0.28);
	public static final SliderSetting POTION_HUD_WARNING_TIME = POTION_HUD.slider("warning_time", 5.0, 0.0, 30.0, 1.0, ValueFormat.SECONDS);
	public static final BoolSetting POTION_HUD_WARNING_SOUND = POTION_HUD.toggle("warning_sound", true);
	public static final BoolSetting POTION_HUD_HIDE_VANILLA = POTION_HUD.toggle("hide_vanilla", false);

	// 22
	public static final Module TOTEM_COUNTER = module("totem_counter", Category.PVP_HUD).pvp().implemented();
	public static final HudPosition TOTEM_COUNTER_POSITION = TOTEM_COUNTER.hud(0.1, 1.0);
	public static final BoolSetting TOTEM_COUNTER_SHOW_EMPTY = TOTEM_COUNTER.toggle("show_when_empty", false);

	// 23
	public static final Module PEARL_COOLDOWN = module("pearl_cooldown", Category.PVP_HUD).pvp().implemented();
	public static final HudPosition PEARL_COOLDOWN_POSITION = PEARL_COOLDOWN.hud(0.5, 0.6);
	public static final ChoiceSetting<CooldownStyle> PEARL_COOLDOWN_STYLE = PEARL_COOLDOWN.choice("style", CooldownStyle.NUMBER);

	// 24
	public static final Module SHIELD_COOLDOWN = module("shield_cooldown", Category.PVP_HUD).pvp().implemented();
	public static final HudPosition SHIELD_COOLDOWN_POSITION = SHIELD_COOLDOWN.hud(0.5, 0.68);
	public static final ChoiceSetting<CooldownStyle> SHIELD_COOLDOWN_STYLE = SHIELD_COOLDOWN.choice("style", CooldownStyle.NUMBER);

	// 25
	public static final Module ATTACK_COOLDOWN = module("attack_cooldown", Category.PVP_HUD).pvp().implemented();
	public static final HudPosition ATTACK_COOLDOWN_POSITION = ATTACK_COOLDOWN.hud(0.5, 0.54);
	public static final ChoiceSetting<CooldownStyle> ATTACK_COOLDOWN_STYLE = ATTACK_COOLDOWN.choice("style", CooldownStyle.BAR);
	public static final ColorSetting ATTACK_COOLDOWN_COLOR = ATTACK_COOLDOWN.color("color", 0xFFFFFFFF, false);

	// 26
	public static final Module CPS = module("cps", Category.PVP_HUD).pvp().implemented();
	public static final HudPosition CPS_POSITION = CPS.hud(0.0, 0.1);
	public static final BoolSetting CPS_RIGHT = CPS.toggle("right_click", true);

	// 27
	public static final Module KEYSTROKES = module("keystrokes", Category.PVP_HUD).implemented();
	public static final HudPosition KEYSTROKES_POSITION = KEYSTROKES.hud(0.0, 0.3);
	public static final BoolSetting KEYSTROKES_MOUSE = KEYSTROKES.toggle("mouse", true);
	public static final BoolSetting KEYSTROKES_SPACE = KEYSTROKES.toggle("space", true);
	public static final BoolSetting KEYSTROKES_CPS = KEYSTROKES.toggle("cps", false);

	// 28
	public static final Module COMBO_REACH = module("combo_reach", Category.PVP_HUD).pvp().implemented();
	public static final HudPosition COMBO_REACH_POSITION = COMBO_REACH.hud(1.0, 0.55);
	public static final BoolSetting COMBO_REACH_COMBO = COMBO_REACH.toggle("combo", true);
	public static final BoolSetting COMBO_REACH_REACH = COMBO_REACH.toggle("reach", true);
	public static final SliderSetting COMBO_REACH_RESET = COMBO_REACH.slider("reset_time", 3.0, 0.5, 10.0, 0.5, ValueFormat.SECONDS);

	// 29
	public static final Module TARGET_INFO = module("target_info", Category.PVP_HUD).pvp().implemented();
	public static final HudPosition TARGET_INFO_POSITION = TARGET_INFO.hud(0.5, 0.18);
	public static final BoolSetting TARGET_INFO_ARMOR = TARGET_INFO.toggle("armor", true);
	public static final SliderSetting TARGET_INFO_TIMEOUT = TARGET_INFO.slider("timeout", 5.0, 1.0, 30.0, 1.0, ValueFormat.SECONDS);

	// 30
	public static final Module HEALTH_INDICATORS = module("health_indicators", Category.PVP_HUD).implemented();
	public static final ChoiceSetting<HealthTargets> HEALTH_INDICATORS_TARGETS = HEALTH_INDICATORS.choice("targets", HealthTargets.PLAYERS);
	public static final ChoiceSetting<HealthStyle> HEALTH_INDICATORS_STYLE = HEALTH_INDICATORS.choice("style", HealthStyle.HEARTS);
	public static final BoolSetting HEALTH_INDICATORS_LOOKING = HEALTH_INDICATORS.toggle("only_when_looking", false);
	public static final SliderSetting HEALTH_INDICATORS_RANGE = HEALTH_INDICATORS.slider("range", 32.0, 4.0, 64.0, 1.0, ValueFormat.BLOCKS)
		.activeWhen(() -> Modules.HEALTH_INDICATORS_LOOKING.get());

	// 31
	public static final Module DURABILITY_WARNING = module("durability_warning", Category.PVP_HUD).pvp().implemented();
	public static final SliderSetting DURABILITY_WARNING_THRESHOLD = DURABILITY_WARNING.slider("threshold", 0.1, 0.01, 0.5, 0.01, ValueFormat.PERCENT);
	public static final BoolSetting DURABILITY_WARNING_SOUND = DURABILITY_WARNING.toggle("sound", true);
	public static final BoolSetting DURABILITY_WARNING_MESSAGE = DURABILITY_WARNING.toggle("message", true);

	// 32
	public static final Module PING_TPS = module("ping_tps", Category.PVP_HUD).implemented();
	public static final HudPosition PING_TPS_POSITION = PING_TPS.hud(0.0, 0.0);
	public static final BoolSetting PING_TPS_PING = PING_TPS.toggle("ping", true);
	public static final BoolSetting PING_TPS_TPS = PING_TPS.toggle("tps", true);

	// =====================================================================================================
	// General HUD (41, the HUD editor, is a screen rather than a module)
	// =====================================================================================================

	// 33
	public static final Module COORDINATES = module("coordinates", Category.HUD).implemented();
	public static final HudPosition COORDINATES_POSITION = COORDINATES.hud(0.0, 0.72);
	public static final BoolSetting COORDINATES_DIRECTION = COORDINATES.toggle("direction", true);
	public static final BoolSetting COORDINATES_BIOME = COORDINATES.toggle("biome", false);
	public static final BoolSetting COORDINATES_NETHER = COORDINATES.toggle("nether", true);

	// 34
	public static final Module FPS = module("fps", Category.HUD).implemented();
	public static final HudPosition FPS_POSITION = FPS.hud(0.22, 0.0);

	// 35
	public static final Module CLOCK = module("clock", Category.HUD).implemented();
	public static final HudPosition CLOCK_POSITION = CLOCK.hud(0.75, 0.0);
	public static final BoolSetting CLOCK_DAY = CLOCK.toggle("day", true);
	public static final ChoiceSetting<ClockFormat> CLOCK_FORMAT = CLOCK.choice("format", ClockFormat.TWENTY_FOUR_HOUR);

	// 36
	public static final Module SPEED = module("speed", Category.HUD).implemented();
	public static final HudPosition SPEED_POSITION = SPEED.hud(0.0, 0.85);
	public static final ChoiceSetting<SpeedUnit> SPEED_UNIT = SPEED.choice("unit", SpeedUnit.BLOCKS_PER_SECOND);
	public static final BoolSetting SPEED_VERTICAL = SPEED.toggle("vertical", false);

	// 37
	public static final Module FOOD_INFO = module("food_info", Category.HUD).implemented();
	public static final BoolSetting FOOD_INFO_SATURATION = FOOD_INFO.toggle("saturation", true);
	public static final BoolSetting FOOD_INFO_PREVIEW = FOOD_INFO.toggle("preview", true);

	// 38
	public static final Module LIGHT_OVERLAY = module("light_overlay", Category.HUD).implemented();
	public static final SliderSetting LIGHT_OVERLAY_RANGE = LIGHT_OVERLAY.slider("range", 16.0, 4.0, 32.0, 1.0, ValueFormat.BLOCKS);
	public static final ChoiceSetting<LightOverlayMode> LIGHT_OVERLAY_MODE = LIGHT_OVERLAY.choice("mode", LightOverlayMode.SPAWNABLE);

	// 39
	public static final Module CHUNK_BORDERS = module("chunk_borders", Category.HUD).implemented();
	public static final BoolSetting CHUNK_BORDERS_SLIME = CHUNK_BORDERS.toggle("slime_chunks", true);
	public static final TextSetting CHUNK_BORDERS_SEED = CHUNK_BORDERS.text("seed", "", 32);

	// 40
	public static final Module BOSS_BARS = module("boss_bars", Category.HUD).implemented();
	public static final SliderSetting BOSS_BARS_SCALE = BOSS_BARS.slider("scale", 0.75, 0.25, 1.0, 0.05, ValueFormat.PERCENT);
	public static final BoolSetting BOSS_BARS_COMPACT = BOSS_BARS.toggle("compact", true);

	// =====================================================================================================
	// Camera
	// =====================================================================================================

	// 42
	public static final Module ZOOM = module("zoom", Category.CAMERA).implemented();
	public static final SliderSetting ZOOM_LEVEL = ZOOM.slider("level", 4.0, 1.5, 10.0, 0.5, ValueFormat.MULTIPLIER);
	public static final BoolSetting ZOOM_SCROLL = ZOOM.toggle("scroll", true);
	public static final BoolSetting ZOOM_SMOOTH = ZOOM.toggle("smooth_camera", true);

	// 43
	public static final Module FREELOOK = module("freelook", Category.CAMERA).implemented();
	public static final ChoiceSetting<KeyMode> FREELOOK_MODE = FREELOOK.choice("mode", KeyMode.HOLD);

	// Extra
	public static final Module FREECAM = module("freecam", Category.CAMERA).implemented();
	public static final SliderSetting FREECAM_SPEED = FREECAM.slider("speed", 1.0, 0.1, 5.0, 0.1, ValueFormat.MULTIPLIER);

	// 44
	public static final Module FULLBRIGHT = module("fullbright", Category.CAMERA).implemented();
	public static final ChoiceSetting<FullbrightMode> FULLBRIGHT_MODE = FULLBRIGHT.choice("mode", FullbrightMode.GAMMA);

	// 45 (vanilla setting)
	public static final Module FOV_EFFECTS = module("fov_effects", Category.CAMERA).vanillaOnly();
	public static final VanillaOptionSetting FOV_EFFECTS_SCALE = FOV_EFFECTS.vanilla("scale", options -> options.fovEffectScale());

	// 46, 47
	public static final Module THIRD_PERSON = module("third_person", Category.CAMERA).implemented();
	public static final SliderSetting THIRD_PERSON_DISTANCE = THIRD_PERSON.slider("distance", 4.0, 1.0, 16.0, 0.5, ValueFormat.BLOCKS);
	public static final SliderSetting THIRD_PERSON_SHOULDER = THIRD_PERSON.slider("shoulder", 0.0, -2.0, 2.0, 0.1, ValueFormat.BLOCKS);
	public static final BoolSetting THIRD_PERSON_NO_CLIP = THIRD_PERSON.toggle("no_clip", true);
	public static final BoolSetting THIRD_PERSON_SKIP_FRONT = THIRD_PERSON.toggle("skip_front", true);

	// 48
	public static final Module SKY = module("sky", Category.CAMERA).implemented();
	public static final SliderSetting SKY_CLOUD_HEIGHT = SKY.slider("cloud_height", 192.0, 64.0, 384.0, 1.0, ValueFormat.INTEGER);
	public static final SliderSetting SKY_FOG = SKY.slider("fog", 0.0, 0.0, 1.0, 0.01, ValueFormat.PERCENT_OR_OFF);
	public static final VanillaOptionSetting SKY_CLOUDS = SKY.vanilla("clouds", options -> options.cloudStatus());

	// =====================================================================================================
	// Inventory & items
	// =====================================================================================================

	// 49
	public static final Module SHULKER_PREVIEW = module("shulker_preview", Category.INVENTORY).implemented();
	public static final BoolSetting SHULKER_PREVIEW_SHIFT = SHULKER_PREVIEW.toggle("require_shift", false);
	public static final BoolSetting SHULKER_PREVIEW_ENDER = SHULKER_PREVIEW.toggle("ender_chest", true);

	// 50
	public static final Module MAP_PREVIEW = module("map_preview", Category.INVENTORY).implemented();
	public static final SliderSetting MAP_PREVIEW_SCALE = MAP_PREVIEW.slider("scale", 1.0, 0.5, 2.0, 0.05, ValueFormat.PERCENT);

	// 51
	public static final Module INVENTORY_SORT = module("inventory_sort", Category.INVENTORY).implemented();
	public static final ChoiceSetting<SortOrder> INVENTORY_SORT_ORDER = INVENTORY_SORT.choice("order", SortOrder.CREATIVE_ORDER);
	public static final BoolSetting INVENTORY_SORT_BUTTON = INVENTORY_SORT.toggle("button", true);

	// 52 (the split-stack shift-click bug fix is always on and has no setting)
	public static final Module MOUSE_TWEAKS = module("mouse_tweaks", Category.INVENTORY).implemented();
	public static final BoolSetting MOUSE_TWEAKS_DRAG = MOUSE_TWEAKS.toggle("drag_move", true);
	public static final BoolSetting MOUSE_TWEAKS_SCROLL = MOUSE_TWEAKS.toggle("scroll_transfer", true);
	public static final BoolSetting MOUSE_TWEAKS_SHIFT_DRAG = MOUSE_TWEAKS.toggle("shift_drag", true);

	// 53
	public static final Module ITEM_LOCK = module("item_lock", Category.INVENTORY).implemented();
	public static final BoolSetting ITEM_LOCK_DROP = ITEM_LOCK.toggle("prevent_drop", true);
	public static final BoolSetting ITEM_LOCK_MOVE = ITEM_LOCK.toggle("prevent_move", false);

	// 54
	public static final Module DURABILITY_COLORS = module("durability_colors", Category.INVENTORY).implemented();
	public static final ColorSetting DURABILITY_COLORS_FULL = DURABILITY_COLORS.color("full", 0xFF00FF00, false);
	public static final ColorSetting DURABILITY_COLORS_EMPTY = DURABILITY_COLORS.color("empty", 0xFFFF0000, false);
	public static final BoolSetting DURABILITY_COLORS_ALWAYS = DURABILITY_COLORS.toggle("always_show", false);
	public static final BoolSetting DURABILITY_COLORS_SPECIAL = DURABILITY_COLORS.toggle("special_items", true);
	public static final TextSetting DURABILITY_COLORS_SPECIAL_LIST = DURABILITY_COLORS.text("special_list", "minecraft:elytra, minecraft:mace, minecraft:trident", 256);
	public static final ColorSetting DURABILITY_COLORS_SPECIAL_COLOR = DURABILITY_COLORS.color("special_color", 0xFFAA55FF, false);

	// 55
	public static final Module TOOLTIP_COSTS = module("tooltip_costs", Category.INVENTORY).implemented();
	public static final BoolSetting TOOLTIP_COSTS_REPAIR = TOOLTIP_COSTS.toggle("repair_cost", true);
	public static final BoolSetting TOOLTIP_COSTS_ENCHANT = TOOLTIP_COSTS.toggle("enchant_levels", true);

	// 56
	public static final Module TOOLTIP_INFO = module("tooltip_info", Category.INVENTORY).implemented();
	public static final BoolSetting TOOLTIP_INFO_FOOD = TOOLTIP_INFO.toggle("food", true);
	public static final BoolSetting TOOLTIP_INFO_POTION = TOOLTIP_INFO.toggle("potion", true);

	// 57
	public static final Module PICKUP_NOTIFICATIONS = module("pickup_notifications", Category.INVENTORY).implemented();
	public static final SliderSetting PICKUP_NOTIFICATIONS_DURATION = PICKUP_NOTIFICATIONS.slider("duration", 3.0, 1.0, 10.0, 0.5, ValueFormat.SECONDS);
	public static final SliderSetting PICKUP_NOTIFICATIONS_LINES = PICKUP_NOTIFICATIONS.slider("max_lines", 5.0, 1.0, 10.0, 1.0, ValueFormat.INTEGER);
	public static final HudPosition PICKUP_NOTIFICATIONS_POSITION = PICKUP_NOTIFICATIONS.hud(1.0, 0.62);

	// 58
	public static final Module HOTBAR_COUNT = module("hotbar_count", Category.INVENTORY).implemented();

	// 59
	public static final Module CONTAINER_SEARCH = module("container_search", Category.INVENTORY).implemented();

	// 60
	public static final Module HOTBAR_SWAP = module("hotbar_swap", Category.INVENTORY).implemented();
	public static final ChoiceSetting<HotbarRow> HOTBAR_SWAP_ROW = HOTBAR_SWAP.choice("row", HotbarRow.CYCLE);

	// =====================================================================================================
	// Survival
	// =====================================================================================================

	// 61 (vanilla settings)
	public static final Module TOGGLE_SPRINT = module("toggle_sprint", Category.SURVIVAL).vanillaOnly();
	public static final VanillaOptionSetting TOGGLE_SPRINT_SPRINT = TOGGLE_SPRINT.vanilla("sprint", options -> options.toggleSprint());
	public static final VanillaOptionSetting TOGGLE_SPRINT_SNEAK = TOGGLE_SPRINT.vanilla("sneak", options -> options.toggleCrouch());

	// 62
	public static final Module AUTO_RECONNECT = module("auto_reconnect", Category.SURVIVAL).implemented();
	public static final SliderSetting AUTO_RECONNECT_DELAY = AUTO_RECONNECT.slider("delay", 5.0, 3.0, 60.0, 1.0, ValueFormat.SECONDS);
	public static final SliderSetting AUTO_RECONNECT_ATTEMPTS = AUTO_RECONNECT.slider("attempts", 5.0, 1.0, 20.0, 1.0, ValueFormat.INTEGER);

	// 63
	public static final Module DEATH_COORDS = module("death_coords", Category.SURVIVAL).implemented();
	public static final BoolSetting DEATH_COORDS_CHAT = DEATH_COORDS.toggle("chat", true);
	public static final BoolSetting DEATH_COORDS_WAYPOINT = DEATH_COORDS.toggle("waypoint", true);

	// 64
	public static final Module WAYPOINTS = module("waypoints", Category.SURVIVAL).implemented();
	public static final BoolSetting WAYPOINTS_DISTANCE = WAYPOINTS.toggle("distance", true);
	public static final BoolSetting WAYPOINTS_BEAM = WAYPOINTS.toggle("beam", true);

	// 65
	public static final Module BLOCK_OUTLINE = module("block_outline", Category.SURVIVAL).implemented();
	public static final ColorSetting BLOCK_OUTLINE_COLOR = BLOCK_OUTLINE.color("color", 0x66000000, true);
	public static final SliderSetting BLOCK_OUTLINE_THICKNESS = BLOCK_OUTLINE.slider("thickness", 1.0, 0.5, 5.0, 0.25, ValueFormat.MULTIPLIER);

	// 66
	public static final Module ENTITY_OUTLINES = module("entity_outlines", Category.SURVIVAL).implemented();
	public static final BoolSetting ENTITY_OUTLINES_ITEMS = ENTITY_OUTLINES.toggle("items", true);
	public static final BoolSetting ENTITY_OUTLINES_PLAYERS = ENTITY_OUTLINES.toggle("players", false);
	public static final BoolSetting ENTITY_OUTLINES_HOSTILE = ENTITY_OUTLINES.toggle("hostile", false);
	public static final BoolSetting ENTITY_OUTLINES_PASSIVE = ENTITY_OUTLINES.toggle("passive", false);

	// 67
	public static final Module TOOL_PROTECTION = module("tool_protection", Category.SURVIVAL).implemented();
	public static final SliderSetting TOOL_PROTECTION_THRESHOLD = TOOL_PROTECTION.slider("threshold", 5.0, 1.0, 50.0, 1.0, ValueFormat.INTEGER);

	// 68
	public static final Module BOW_SWAP = module("bow_swap", Category.SURVIVAL).implemented();

	// 69
	public static final Module PLACEMENT_PREVIEW = module("placement_preview", Category.SURVIVAL).implemented();
	public static final SliderSetting PLACEMENT_PREVIEW_OPACITY = PLACEMENT_PREVIEW.slider("opacity", 0.4, 0.1, 1.0, 0.05, ValueFormat.PERCENT);

	// 70
	public static final Module BEACON_RANGE = module("beacon_range", Category.SURVIVAL).implemented();
	public static final ColorSetting BEACON_RANGE_COLOR = BEACON_RANGE.color("color", 0x5500FFFF, true);

	// 71
	public static final Module CONTAINER_HIGHLIGHT = module("container_highlight", Category.SURVIVAL).implemented();
	public static final SliderSetting CONTAINER_HIGHLIGHT_RANGE = CONTAINER_HIGHLIGHT.slider("range", 16.0, 4.0, 32.0, 1.0, ValueFormat.BLOCKS);
	public static final ColorSetting CONTAINER_HIGHLIGHT_COLOR = CONTAINER_HIGHLIGHT.color("color", 0x66FFAA00, true);

	// 72 (pause is the vanilla F3 + P option; the module toggle controls muting)
	public static final Module UNFOCUSED = module("unfocused", Category.SURVIVAL).implemented();
	public static final SliderSetting UNFOCUSED_VOLUME = UNFOCUSED.slider("volume", 0.0, 0.0, 1.0, 0.01, ValueFormat.PERCENT_OR_OFF);
	public static final VanillaToggleSetting UNFOCUSED_PAUSE = UNFOCUSED.vanillaToggle(
		"pause",
		() -> Minecraft.getInstance().options.pauseOnLostFocus,
		value -> Minecraft.getInstance().options.pauseOnLostFocus = value
	);

	// 73
	public static final Module CHAT_TWEAKS = module("chat_tweaks", Category.SURVIVAL).implemented();
	public static final BoolSetting CHAT_TWEAKS_TIMESTAMPS = CHAT_TWEAKS.toggle("timestamps", true);
	public static final SliderSetting CHAT_TWEAKS_HISTORY = CHAT_TWEAKS.slider("history", 500.0, 100.0, 2000.0, 100.0, ValueFormat.INTEGER);
	public static final BoolSetting CHAT_TWEAKS_STACK = CHAT_TWEAKS.toggle("stack_repeats", true);
	public static final BoolSetting CHAT_TWEAKS_COPY = CHAT_TWEAKS.toggle("copy_on_click", true);

	// 75
	public static final Module BETTER_F3 = module("better_f3", Category.SURVIVAL).implemented();

	// =====================================================================================================
	// Automation
	// =====================================================================================================

	// 77a
	public static final Module AUTO_REPLANT = module("auto_replant", Category.AUTOMATION).implemented();
	public static final BoolSetting AUTO_REPLANT_MATURE = AUTO_REPLANT.toggle("only_mature", true);

	// 77b
	public static final Module VILLAGER_REFRESH = module("villager_refresh", Category.AUTOMATION).implemented();
	public static final TextSetting VILLAGER_REFRESH_ENCHANTMENT = VILLAGER_REFRESH.text("enchantment", "", 64);
	public static final BoolSetting VILLAGER_REFRESH_MAX_LEVEL = VILLAGER_REFRESH.toggle("max_level", true);
	public static final SliderSetting VILLAGER_REFRESH_MAX_PRICE = VILLAGER_REFRESH.slider("max_price", 64.0, 5.0, 64.0, 1.0, ValueFormat.INTEGER);

	// Extra
	public static final Module AUTOCLICKER = module("autoclicker", Category.AUTOMATION).implemented();
	public static final ChoiceSetting<ClickerMode> AUTOCLICKER_MODE = AUTOCLICKER.choice("mode", ClickerMode.WHEN_READY);
	public static final ChoiceSetting<ClickerButton> AUTOCLICKER_BUTTON = AUTOCLICKER.choice("button", ClickerButton.LEFT);
	public static final SliderSetting AUTOCLICKER_CPS = AUTOCLICKER.slider("cps", 10.0, 1.0, 20.0, 1.0, ValueFormat.INTEGER)
		.activeWhen(() -> Modules.AUTOCLICKER_MODE.is(ClickerMode.FIXED_CPS));

	private Modules() {
	}

	/** Forces this class to load so every module is registered. */
	public static void init() {
	}

	public static List<Module> all() {
		return Collections.unmodifiableList(ALL);
	}

	public static List<Module> in(final Category category) {
		return ALL.stream().filter(module -> module.category() == category).toList();
	}
}
