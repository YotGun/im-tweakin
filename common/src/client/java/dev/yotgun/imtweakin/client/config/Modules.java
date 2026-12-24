package dev.yotgun.imtweakin.client.config;

import dev.yotgun.imtweakin.client.config.Choices.*;
import dev.yotgun.imtweakin.client.config.Choices.ClickerButton;
import dev.yotgun.imtweakin.client.config.Choices.ClickerMode;
import dev.yotgun.imtweakin.client.config.Choices.ClockFormat;
import dev.yotgun.imtweakin.client.config.Choices.CooldownStyle;
import dev.yotgun.imtweakin.client.config.Choices.DurabilityDisplay;
import dev.yotgun.imtweakin.client.config.Choices.F3Layout;
import dev.yotgun.imtweakin.client.feature.VillagerRefresh;
import dev.yotgun.imtweakin.client.feature.cheat.BlockHighlights;
import dev.yotgun.imtweakin.client.feature.cheat.Xray;
import dev.yotgun.imtweakin.client.feature.misc.SoundBlocker;
import dev.yotgun.imtweakin.client.feature.world.Continuity;
import dev.yotgun.imtweakin.client.config.Choices.F3Style;
import dev.yotgun.imtweakin.client.config.Choices.FullbrightMode;
import dev.yotgun.imtweakin.client.config.Choices.HealthTargets;
import dev.yotgun.imtweakin.client.config.Choices.HotbarRow;
import dev.yotgun.imtweakin.client.config.Choices.HudLayout;
import dev.yotgun.imtweakin.client.config.Choices.HudStyle;
import dev.yotgun.imtweakin.client.config.HudPosition.Anchor;
import dev.yotgun.imtweakin.client.config.Choices.KeyMode;
import dev.yotgun.imtweakin.client.config.Choices.LightOverlayMode;
import dev.yotgun.imtweakin.client.config.Choices.SortOrder;
import dev.yotgun.imtweakin.client.config.Choices.SpeedUnit;
import dev.yotgun.imtweakin.client.config.Choices.TiltDirection;
import dev.yotgun.imtweakin.client.config.Choices.TotemModel;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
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
	/** The default accent colour of the menu and HUD: a Minecraft emerald green. */
	public static final int DEFAULT_ACCENT = 0xFF45D483;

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
	public static final Module LOW_FIRE = module("low_fire", Category.PVP).pvp().implemented();
	public static final SliderSetting LOW_FIRE_LOWER_BY = LOW_FIRE.percent("lower_by", 0.35);
	public static final BoolSetting LOW_FIRE_HIDE = LOW_FIRE.toggle("hide", false);

	// 2, 3, 22 and Auto Totem: Totem Animation and Totem Counter were merged into Better Totem.
	public static final Module BETTER_TOTEM = module("better_totem", Category.PVP).on().pvp().implemented();
	public static final BoolSetting TOTEM_ANIMATION = BETTER_TOTEM.toggle("animation", true).section("imtweakin.gui.section.animation");
	public static final SliderSetting TOTEM_SCALE = BETTER_TOTEM.slider("scale", 0.6, 0.1, 2.0, 0.05, ValueFormat.PERCENT)
		.activeWhen(() -> Modules.TOTEM_ANIMATION.get());
	public static final BoolSetting TOTEM_HIDE = BETTER_TOTEM.toggle("hide", false).activeWhen(() -> Modules.TOTEM_ANIMATION.get());
	public static final SliderSetting TOTEM_OFFSET_X = BETTER_TOTEM.slider("offset_x", 0.0, -1.0, 1.0, 0.01, ValueFormat.PERCENT)
		.activeWhen(() -> Modules.TOTEM_ANIMATION.get());
	public static final SliderSetting TOTEM_OFFSET_Y = BETTER_TOTEM.slider("offset_y", 0.0, -1.0, 1.0, 0.01, ValueFormat.PERCENT)
		.activeWhen(() -> Modules.TOTEM_ANIMATION.get());
	public static final SliderSetting TOTEM_DURATION = BETTER_TOTEM.slider("duration", 1.0, 0.25, 2.0, 0.05, ValueFormat.PERCENT)
		.activeWhen(() -> Modules.TOTEM_ANIMATION.get());
	public static final ChoiceSetting<TotemModel> TOTEM_MODEL = BETTER_TOTEM.choice("model", TotemModel.OWN_SKIN)
		.activeWhen(() -> Modules.TOTEM_ANIMATION.get());
	public static final TextSetting TOTEM_PLAYER_NAME = BETTER_TOTEM.text("player_name", "", 16)
		.activeWhen(() -> Modules.TOTEM_ANIMATION.get() && Modules.TOTEM_MODEL.is(TotemModel.PLAYER_SKIN));
	public static final BoolSetting TOTEM_ITEM = BETTER_TOTEM.toggle("item", true)
		.activeWhen(() -> Modules.TOTEM_ANIMATION.get() && !Modules.TOTEM_MODEL.is(TotemModel.TOTEM));
	public static final BoolSetting COUNTER_ONLY = BETTER_TOTEM.toggle("counter_only", false).hidden();
	public static final BoolSetting TOTEM_COUNTER = BETTER_TOTEM.toggle("counter", false).section("imtweakin.gui.section.counter");
	public static final HudPosition TOTEM_COUNTER_POSITION = BETTER_TOTEM.hud(Anchor.BOTTOM_CENTER, -138, 0);
	public static final BoolSetting TOTEM_COUNTER_SHOW_EMPTY = BETTER_TOTEM.toggle("show_when_empty", false)
		.activeWhen(() -> Modules.TOTEM_COUNTER.get());
	public static final BoolSetting AUTO_TOTEM = BETTER_TOTEM.toggle("auto_totem", false).section("imtweakin.gui.section.auto_totem");
	public static final ChoiceSetting<AutoTotemMode> AUTO_TOTEM_MODE = BETTER_TOTEM.choice("auto_totem_mode", AutoTotemMode.SMART)
		.activeWhen(() -> Modules.AUTO_TOTEM.get());
	public static final SliderSetting AUTO_TOTEM_HEALTH = BETTER_TOTEM.slider("auto_totem_health", 5.0, 0.5, 18.0, 0.5, ValueFormat.HEARTS)
		.activeWhen(Modules::smartAutoTotem);
	public static final BoolSetting AUTO_TOTEM_ELYTRA = BETTER_TOTEM.toggle("auto_totem_elytra", true).activeWhen(Modules::smartAutoTotem);
	public static final BoolSetting AUTO_TOTEM_FALL = BETTER_TOTEM.toggle("auto_totem_fall", true).activeWhen(Modules::smartAutoTotem);
	public static final BoolSetting AUTO_TOTEM_CRYSTALS = BETTER_TOTEM.toggle("auto_totem_crystals", true).activeWhen(Modules::smartAutoTotem);
	public static final SliderSetting AUTO_TOTEM_DELAY = BETTER_TOTEM.slider("auto_totem_delay", 0.0, 0.0, 10.0, 1.0, ValueFormat.TICKS)
		.activeWhen(() -> Modules.AUTO_TOTEM.get());

	// Extra: Short Sword, the half-height first-person sword from PvP resource packs
	public static final Module SHORT_SWORD = module("short_sword", Category.PVP).pvp().implemented();
	public static final SliderSetting SHORT_SWORD_HEIGHT = SHORT_SWORD.slider("height", 0.5, 0.25, 1.0, 0.05, ValueFormat.PERCENT);

	// 4
	public static final Module LOW_SHIELD = module("low_shield", Category.PVP).pvp().implemented();
	public static final SliderSetting LOW_SHIELD_LOWER_BY = LOW_SHIELD.percent("lower_by", 0.45);

	// 5
	public static final Module HIT_COLOR = module("hit_color", Category.PVP).pvp().implemented();
	public static final ColorSetting HIT_COLOR_COLOR = HIT_COLOR.color("color", 0x4DFF0000, true);

	// 6
	public static final Module HELD_ITEMS = module("held_items", Category.HUD).implemented();
	public static final SliderSetting HELD_MAIN_X = HELD_ITEMS.slider("main_x", 0.0, -1.0, 1.0, 0.01, ValueFormat.DECIMAL)
		.section("imtweakin.gui.section.main_hand");
	public static final SliderSetting HELD_MAIN_Y = HELD_ITEMS.slider("main_y", 0.0, -1.0, 1.0, 0.01, ValueFormat.DECIMAL);
	public static final SliderSetting HELD_MAIN_Z = HELD_ITEMS.slider("main_z", 0.0, -1.0, 1.0, 0.01, ValueFormat.DECIMAL);
	public static final SliderSetting HELD_MAIN_SCALE = HELD_ITEMS.slider("main_scale", 1.0, 0.1, 2.0, 0.05, ValueFormat.PERCENT);
	public static final SliderSetting HELD_MAIN_PITCH = HELD_ITEMS.slider("main_pitch", 0.0, -180.0, 180.0, 1.0, ValueFormat.DEGREES);
	public static final SliderSetting HELD_MAIN_YAW = HELD_ITEMS.slider("main_yaw", 0.0, -180.0, 180.0, 1.0, ValueFormat.DEGREES);
	public static final SliderSetting HELD_MAIN_ROLL = HELD_ITEMS.slider("main_roll", 0.0, -180.0, 180.0, 1.0, ValueFormat.DEGREES);
	public static final SliderSetting HELD_OFF_X = HELD_ITEMS.slider("off_x", 0.0, -1.0, 1.0, 0.01, ValueFormat.DECIMAL)
		.section("imtweakin.gui.section.offhand");
	public static final SliderSetting HELD_OFF_Y = HELD_ITEMS.slider("off_y", 0.0, -1.0, 1.0, 0.01, ValueFormat.DECIMAL);
	public static final SliderSetting HELD_OFF_Z = HELD_ITEMS.slider("off_z", 0.0, -1.0, 1.0, 0.01, ValueFormat.DECIMAL);
	public static final SliderSetting HELD_OFF_SCALE = HELD_ITEMS.slider("off_scale", 1.0, 0.1, 2.0, 0.05, ValueFormat.PERCENT);
	public static final SliderSetting HELD_OFF_PITCH = HELD_ITEMS.slider("off_pitch", 0.0, -180.0, 180.0, 1.0, ValueFormat.DEGREES);
	public static final SliderSetting HELD_OFF_YAW = HELD_ITEMS.slider("off_yaw", 0.0, -180.0, 180.0, 1.0, ValueFormat.DEGREES);
	public static final SliderSetting HELD_OFF_ROLL = HELD_ITEMS.slider("off_roll", 0.0, -180.0, 180.0, 1.0, ValueFormat.DEGREES);
	public static final SliderSetting HELD_SWING_SPEED = HELD_ITEMS.slider("swing_speed", 1.0, 0.25, 3.0, 0.05, ValueFormat.MULTIPLIER)
		.section("imtweakin.gui.section.animations");
	public static final BoolSetting HELD_NO_EQUIP = HELD_ITEMS.toggle("no_equip_animation", false);

	// 12, 18 (strength is the vanilla Accessibility option; the module toggle controls the direction)
	public static final Module DAMAGE_TILT = module("damage_tilt", Category.PVP).implemented();
	public static final VanillaOptionSetting DAMAGE_TILT_STRENGTH = DAMAGE_TILT.vanilla("strength", options -> options.damageTiltStrength());
	public static final ChoiceSetting<TiltDirection> DAMAGE_TILT_DIRECTION = DAMAGE_TILT.choice("direction", TiltDirection.CLASSIC);

	// 13
	public static final Module VIEW_BOBBING = module("view_bobbing", Category.CAMERA).implemented();
	public static final SliderSetting VIEW_BOBBING_STRENGTH = VIEW_BOBBING.slider("strength", 0.5, 0.0, 1.0, 0.01, ValueFormat.PERCENT_OR_OFF);
	public static final BoolSetting VIEW_BOBBING_HAND_ONLY = VIEW_BOBBING.toggle("hand_only", false);

	// 14
	public static final Module PARTICLES = module("particles", Category.PVP).pvp().implemented();
	public static final SliderSetting PARTICLES_CRIT = PARTICLES.slider("crit", 0.5, 0.0, 1.0, 0.05, ValueFormat.PERCENT_OR_OFF);
	public static final SliderSetting PARTICLES_ENCHANTED_HIT = PARTICLES.slider("enchanted_hit", 0.5, 0.0, 1.0, 0.05, ValueFormat.PERCENT_OR_OFF);
	public static final SliderSetting PARTICLES_TOTEM = PARTICLES.slider("totem", 0.5, 0.0, 1.0, 0.05, ValueFormat.PERCENT_OR_OFF);
	public static final SliderSetting PARTICLES_EXPLOSION = PARTICLES.slider("explosion", 0.5, 0.0, 1.0, 0.05, ValueFormat.PERCENT_OR_OFF);
	public static final SliderSetting PARTICLES_POTION = PARTICLES.slider("potion", 0.5, 0.0, 1.0, 0.05, ValueFormat.PERCENT_OR_OFF);
	public static final SliderSetting PARTICLES_BLOCK_BREAK = PARTICLES.slider("block_break", 1.0, 0.0, 1.0, 0.05, ValueFormat.PERCENT_OR_OFF);

	// 15
	public static final Module CLEAR_LIQUIDS = module("clear_liquids", Category.PVP).pvp().implemented();
	public static final SliderSetting CLEAR_LIQUIDS_WATER_FOG = CLEAR_LIQUIDS.slider("water_fog", 0.0, 0.0, 1.0, 0.01, ValueFormat.PERCENT_OR_OFF);
	public static final SliderSetting CLEAR_LIQUIDS_LAVA_FOG = CLEAR_LIQUIDS.slider("lava_fog", 0.25, 0.0, 1.0, 0.01, ValueFormat.PERCENT_OR_OFF);
	public static final BoolSetting CLEAR_LIQUIDS_HIDE_OVERLAY = CLEAR_LIQUIDS.toggle("hide_overlay", true);

	// 16
	public static final Module POTION_VISUALS = module("potion_visuals", Category.PVP).pvp().implemented();
	public static final BoolSetting POTION_VISUALS_HIDE_ALL = POTION_VISUALS.toggle("hide_all_negative", false);
	public static final SliderSetting POTION_VISUALS_BLINDNESS = POTION_VISUALS.slider("blindness", 0.5, 0.0, 1.0, 0.01, ValueFormat.PERCENT_OR_OFF)
		.activeWhen(() -> !Modules.POTION_VISUALS_HIDE_ALL.get());
	public static final VanillaOptionSetting POTION_VISUALS_DISTORTION = POTION_VISUALS.vanilla("distortion", options -> options.screenEffectScale());
	public static final VanillaOptionSetting POTION_VISUALS_DARKNESS = POTION_VISUALS.vanilla("darkness", options -> options.darknessEffectScale())
		.activeWhen(() -> !Modules.POTION_VISUALS_HIDE_ALL.get());

	// Extra: restyles the vanilla F3 + B entity hitboxes, like Block Outline does for blocks.
	public static final Module BETTER_HITBOXES = module("better_hitboxes", Category.PVP).implemented();
	public static final ColorSetting BETTER_HITBOXES_COLOR = BETTER_HITBOXES.color("color", 0xFFFFFFFF, true)
		.activeWhen(() -> !Modules.BETTER_HITBOXES_RGB.get());
	public static final SliderSetting BETTER_HITBOXES_THICKNESS = BETTER_HITBOXES.slider("thickness", 1.0, 0.25, 5.0, 0.25, ValueFormat.MULTIPLIER);
	public static final BoolSetting BETTER_HITBOXES_RGB = BETTER_HITBOXES.toggle("rgb", false);
	public static final SliderSetting BETTER_HITBOXES_RGB_SPEED = BETTER_HITBOXES.slider("rgb_speed", 1.0, 0.1, 5.0, 0.1, ValueFormat.MULTIPLIER)
		.activeWhen(() -> Modules.BETTER_HITBOXES_RGB.get());
	public static final BoolSetting BETTER_HITBOXES_LOOK = BETTER_HITBOXES.toggle("look_direction", true);
	public static final ColorSetting BETTER_HITBOXES_LOOK_COLOR = BETTER_HITBOXES.color("look_direction_color", 0xFF0000FF, true)
		.activeWhen(() -> Modules.BETTER_HITBOXES_LOOK.get());
	public static final BoolSetting BETTER_HITBOXES_EYE_LINE = BETTER_HITBOXES.toggle("eye_line", true);
	public static final ColorSetting BETTER_HITBOXES_EYE_LINE_COLOR = BETTER_HITBOXES.color("eye_line_color", 0xFFFF0000, true)
		.activeWhen(() -> Modules.BETTER_HITBOXES_EYE_LINE.get());

	// 10, 11, 17 and more: No Render (from Meteor). Pumpkin Blur, Powder Snow and End Crystals were merged into it.
	public static final Module NO_RENDER = module("no_render", Category.CAMERA).pvp().implemented();
	public static final SliderSetting PUMPKIN_BLUR_OPACITY = NO_RENDER.slider("pumpkin", 0.0, 0.0, 1.0, 0.01, ValueFormat.PERCENT_OR_OFF)
		.section("imtweakin.gui.section.overlays");
	public static final SliderSetting POWDER_SNOW_OPACITY = NO_RENDER.slider("powder_snow", 0.0, 0.0, 1.0, 0.01, ValueFormat.PERCENT_OR_OFF);
	public static final BoolSetting NO_RENDER_PORTAL = NO_RENDER.toggle("portal_overlay", false);
	public static final BoolSetting NO_RENDER_VIGNETTE = NO_RENDER.toggle("vignette", false);
	public static final BoolSetting NO_RENDER_SCOREBOARD = NO_RENDER.toggle("scoreboard", false).section("imtweakin.gui.section.hud");
	public static final BoolSetting NO_RENDER_ITEM_NAME = NO_RENDER.toggle("held_item_name", false);
	public static final BoolSetting NO_RENDER_BEACON_BEAMS = NO_RENDER.toggle("beacon_beams", false).section("imtweakin.gui.section.world");
	public static final BoolSetting NO_RENDER_ENCHANTING_BOOK = NO_RENDER.toggle("enchanting_book", false);
	public static final BoolSetting NO_RENDER_SIGN_TEXT = NO_RENDER.toggle("sign_text", false);
	public static final BoolSetting NO_RENDER_SPAWNER_MOB = NO_RENDER.toggle("spawner_mob", false);
	public static final BoolSetting NO_RENDER_FALLING_BLOCKS = NO_RENDER.toggle("falling_blocks", false);
	public static final BoolSetting NO_RENDER_FIREWORKS = NO_RENDER.toggle("fireworks", false);
	public static final BoolSetting NO_RENDER_XP_ORBS = NO_RENDER.toggle("xp_orbs", false);
	public static final BoolSetting NO_RENDER_ARMOR_STANDS = NO_RENDER.toggle("armor_stands", false);
	public static final BoolSetting NO_RENDER_DEAD_MOBS = NO_RENDER.toggle("dead_mobs", false);
	public static final SliderSetting END_CRYSTALS_SCALE = NO_RENDER.slider("crystal_scale", 0.8, 0.25, 1.5, 0.05, ValueFormat.PERCENT)
		.section("imtweakin.gui.section.end_crystals");
	public static final BoolSetting END_CRYSTALS_NO_BOUNCE = NO_RENDER.toggle("crystal_no_bounce", true);
	public static final BoolSetting END_CRYSTALS_NO_SPIN = NO_RENDER.toggle("crystal_no_spin", false);

	// =====================================================================================================
	// PvP HUD
	// =====================================================================================================

	// 19
	public static final Module ARMOR_HUD = module("armor_hud", Category.SURVIVAL).pvp().implemented();
	public static final HudPosition ARMOR_HUD_POSITION = ARMOR_HUD.hud(Anchor.BOTTOM_RIGHT, 0, 0);
	public static final ChoiceSetting<DurabilityDisplay> ARMOR_HUD_DISPLAY = ARMOR_HUD.choice("display", DurabilityDisplay.PERCENT);
	public static final ChoiceSetting<HudLayout> ARMOR_HUD_LAYOUT = ARMOR_HUD.choice("layout", HudLayout.VERTICAL);

	// 20
	public static final Module HELD_ITEM_INFO = module("held_item_info", Category.HUD).pvp().implemented();
	public static final HudPosition HELD_ITEM_INFO_POSITION = HELD_ITEM_INFO.hud(Anchor.BOTTOM_CENTER, 128, 0);
	public static final BoolSetting HELD_ITEM_INFO_DURABILITY = HELD_ITEM_INFO.toggle("durability", true);
	public static final BoolSetting HELD_ITEM_INFO_COUNT = HELD_ITEM_INFO.toggle("count", true);

	// 21
	public static final Module POTION_HUD = module("potion_hud", Category.HUD).pvp().implemented();
	public static final HudPosition POTION_HUD_POSITION = POTION_HUD.hud(Anchor.TOP_RIGHT, 0, 0);
	public static final SliderSetting POTION_HUD_WARNING_TIME = POTION_HUD.slider("warning_time", 5.0, 0.0, 30.0, 1.0, ValueFormat.SECONDS);
	public static final BoolSetting POTION_HUD_WARNING_SOUND = POTION_HUD.toggle("warning_sound", true);
	public static final BoolSetting POTION_HUD_HIDE_VANILLA = POTION_HUD.toggle("hide_vanilla", true);
	public static final BoolSetting POTION_HUD_COMPACT = POTION_HUD.toggle("compact", false);

	// 22 is part of Better Totem, under PvP visuals

	// 23
	public static final Module PEARL_COOLDOWN = module("pearl_cooldown", Category.PVP).pvp().implemented();
	public static final HudPosition PEARL_COOLDOWN_POSITION = PEARL_COOLDOWN.hud(Anchor.CENTER, -40, 28);
	public static final ChoiceSetting<CooldownStyle> PEARL_COOLDOWN_STYLE = PEARL_COOLDOWN.choice("style", CooldownStyle.NUMBER);

	// 24
	public static final Module SHIELD_COOLDOWN = module("shield_cooldown", Category.PVP).pvp().implemented();
	public static final HudPosition SHIELD_COOLDOWN_POSITION = SHIELD_COOLDOWN.hud(Anchor.CENTER, 40, 28);
	public static final ChoiceSetting<CooldownStyle> SHIELD_COOLDOWN_STYLE = SHIELD_COOLDOWN.choice("style", CooldownStyle.NUMBER);

	// 25
	public static final Module ATTACK_COOLDOWN = module("attack_cooldown", Category.PVP).pvp().implemented();
	public static final HudPosition ATTACK_COOLDOWN_POSITION = ATTACK_COOLDOWN.hud(Anchor.CENTER, 0, 14);
	public static final ChoiceSetting<CooldownStyle> ATTACK_COOLDOWN_STYLE = ATTACK_COOLDOWN.choice("style", CooldownStyle.BAR);
	public static final ColorSetting ATTACK_COOLDOWN_COLOR = ATTACK_COOLDOWN.color("color", Modules.DEFAULT_ACCENT, false);

	// 26, 27 (the CPS counter is part of Keystrokes)
	public static final Module KEYSTROKES = module("keystrokes", Category.HUD).implemented();
	public static final HudPosition KEYSTROKES_POSITION = KEYSTROKES.hud(Anchor.MIDDLE_LEFT, 0, 48, 0.85);
	public static final BoolSetting KEYSTROKES_MOUSE = KEYSTROKES.toggle("mouse", true);
	public static final BoolSetting KEYSTROKES_SPACE = KEYSTROKES.toggle("space", true);
	public static final BoolSetting KEYSTROKES_CPS = KEYSTROKES.toggle("cps", false);

	// 28
	public static final Module COMBO_REACH = module("combo_reach", Category.HUD).pvp().implemented();
	public static final HudPosition COMBO_REACH_POSITION = COMBO_REACH.hud(Anchor.MIDDLE_RIGHT, 0, -48);
	public static final BoolSetting COMBO_REACH_COMBO = COMBO_REACH.toggle("combo", true);
	public static final BoolSetting COMBO_REACH_REACH = COMBO_REACH.toggle("reach", true);
	public static final SliderSetting COMBO_REACH_RESET = COMBO_REACH.slider("reset_time", 3.0, 0.5, 10.0, 0.5, ValueFormat.SECONDS);

	// 29
	public static final Module TARGET_INFO = module("target_info", Category.PVP).pvp().implemented();
	public static final HudPosition TARGET_INFO_POSITION = TARGET_INFO.hud(Anchor.TOP_CENTER, 0, 0);
	public static final BoolSetting TARGET_INFO_ARMOR = TARGET_INFO.toggle("armor", true);
	public static final SliderSetting TARGET_INFO_TIMEOUT = TARGET_INFO.slider("timeout", 5.0, 1.0, 30.0, 1.0, ValueFormat.SECONDS);
	public static final BoolSetting TARGET_INFO_LOOKING = TARGET_INFO.toggle("show_when_looking", false);
	public static final ChoiceSetting<HealthTargets> TARGET_INFO_TARGETS = TARGET_INFO.choice("targets", HealthTargets.PLAYERS)
		.activeWhen(TARGET_INFO_LOOKING::get);
	public static final SliderSetting TARGET_INFO_RANGE = TARGET_INFO.slider("range", 32.0, 4.0, 64.0, 1.0, ValueFormat.BLOCKS)
		.activeWhen(TARGET_INFO_LOOKING::get);

	// 31
	public static final Module DURABILITY_WARNING = module("durability_warning", Category.SURVIVAL).pvp().implemented();
	public static final SliderSetting DURABILITY_WARNING_THRESHOLD = DURABILITY_WARNING.slider("threshold", 0.1, 0.01, 0.5, 0.01, ValueFormat.PERCENT);
	public static final BoolSetting DURABILITY_WARNING_SOUND = DURABILITY_WARNING.toggle("sound", true);
	public static final BoolSetting DURABILITY_WARNING_MESSAGE = DURABILITY_WARNING.toggle("message", true);

	// 32
	public static final Module PING_TPS = module("ping_tps", Category.HUD).implemented();
	public static final HudPosition PING_TPS_POSITION = PING_TPS.hud(Anchor.TOP_LEFT, 0, 20);
	public static final BoolSetting PING_TPS_PING = PING_TPS.toggle("ping", true);
	public static final BoolSetting PING_TPS_TPS = PING_TPS.toggle("tps", true);

	// =====================================================================================================
	// General HUD (41, the HUD editor, is a screen rather than a module)
	// =====================================================================================================

	// 33
	public static final Module COORDINATES = module("coordinates", Category.HUD).implemented();
	public static final HudPosition COORDINATES_POSITION = COORDINATES.hud(Anchor.TOP_LEFT, 0, 100);
	public static final BoolSetting COORDINATES_DIRECTION = COORDINATES.toggle("direction", true);
	public static final BoolSetting COORDINATES_BIOME = COORDINATES.toggle("biome", false);
	public static final BoolSetting COORDINATES_NETHER = COORDINATES.toggle("nether", true);

	// 34
	public static final Module FPS = module("fps", Category.HUD).implemented();
	public static final HudPosition FPS_POSITION = FPS.hud(Anchor.TOP_LEFT, 0, 0);

	// 35
	public static final Module CLOCK = module("clock", Category.HUD).implemented();
	public static final HudPosition CLOCK_POSITION = CLOCK.hud(Anchor.TOP_LEFT, 0, 40);
	public static final BoolSetting CLOCK_DAY = CLOCK.toggle("day", true);
	public static final ChoiceSetting<ClockFormat> CLOCK_FORMAT = CLOCK.choice("format", ClockFormat.TWENTY_FOUR_HOUR);

	// 36
	public static final Module SPEED = module("speed", Category.HUD).implemented();
	public static final HudPosition SPEED_POSITION = SPEED.hud(Anchor.TOP_LEFT, 0, 60);
	public static final ChoiceSetting<SpeedUnit> SPEED_UNIT = SPEED.choice("unit", SpeedUnit.BLOCKS_PER_SECOND);
	public static final BoolSetting SPEED_VERTICAL = SPEED.toggle("vertical", false);

	// Extra: Entity & Chunk Info HUD (local mob counts, chunk and region coordinates)
	public static final Module CHUNK_ENTITY_HUD = module("chunk_entity_hud", Category.HUD).implemented();
	public static final HudPosition CHUNK_ENTITY_HUD_POSITION = CHUNK_ENTITY_HUD.hud(Anchor.TOP_LEFT, 0, 80);
	public static final BoolSetting CHUNK_ENTITY_SHOW_MOBS = CHUNK_ENTITY_HUD.toggle("show_mobs", true);
	public static final BoolSetting CHUNK_ENTITY_SHOW_CHUNK = CHUNK_ENTITY_HUD.toggle("show_chunk", true);
	public static final BoolSetting CHUNK_ENTITY_SHOW_REGION = CHUNK_ENTITY_HUD.toggle("show_region", false);

	// Extra: Music & Jukebox HUD + quick mute/skip controls
	public static final Module MUSIC_HUD = module("music_hud", Category.HUD)
		.keys("key.imtweakin.music_mute", "key.imtweakin.music_skip").implemented();
	public static final HudPosition MUSIC_HUD_POSITION = MUSIC_HUD.hud(Anchor.BOTTOM_LEFT, 0, 0);
	public static final BoolSetting MUSIC_HUD_FADE_AFTER = MUSIC_HUD.toggle("fade_after", true);
	public static final SliderSetting MUSIC_HUD_DISPLAY_TIME = MUSIC_HUD.slider("display_time", 6.0, 2.0, 15.0, 0.5, ValueFormat.SECONDS)
		.activeWhen(() -> Modules.MUSIC_HUD_FADE_AFTER.get());
	/** The music volume before it was muted, so unmuting still restores it after a restart. */
	public static final SliderSetting MUSIC_HUD_UNMUTED_VOLUME = MUSIC_HUD.slider("unmuted_volume", 1.0, 0.0, 1.0, 0.0, ValueFormat.PERCENT).hidden();
	public static final BoolSetting MUSIC_HUD_SHOW_DISC = MUSIC_HUD.toggle("show_disc", true);

	// 37
	public static final Module FOOD_INFO = module("food_info", Category.HUD).on().implemented();
	public static final BoolSetting FOOD_INFO_SATURATION = FOOD_INFO.toggle("saturation", true);
	public static final BoolSetting FOOD_INFO_PREVIEW = FOOD_INFO.toggle("preview", true);

	// 38
	public static final Module LIGHT_OVERLAY = module("light_overlay", Category.SURVIVAL).implemented();
	public static final SliderSetting LIGHT_OVERLAY_RANGE = LIGHT_OVERLAY.slider("range", 16.0, 4.0, 32.0, 1.0, ValueFormat.BLOCKS);
	public static final ChoiceSetting<LightOverlayMode> LIGHT_OVERLAY_MODE = LIGHT_OVERLAY.choice("mode", LightOverlayMode.SPAWNABLE);

	// 39 is the Seed Map, under Survival

	// 40
	// Client side only: changes how names look on your screen, which is handy for recording and streaming.
	public static final Module NAME_PROTECT = module("name_protect", Category.HUD).implemented();
	public static final BoolSetting NAME_PROTECT_OWN = NAME_PROTECT.toggle("own", true);
	public static final TextSetting NAME_PROTECT_OWN_NAME = NAME_PROTECT.text("own_name", "Me", 16).activeWhen(() -> Modules.NAME_PROTECT_OWN.get());
	public static final BoolSetting NAME_PROTECT_OTHERS = NAME_PROTECT.toggle("others", false);
	public static final TextSetting NAME_PROTECT_OTHERS_NAME = NAME_PROTECT.text("others_name", "Player", 12).activeWhen(() -> Modules.NAME_PROTECT_OTHERS.get());

	public static final Module BETTER_TAB = module("better_tab", Category.HUD).on().implemented();
	public static final SliderSetting BETTER_TAB_MAX_PLAYERS = BETTER_TAB.slider("max_players", 200.0, 20.0, 500.0, 10.0, ValueFormat.INTEGER);
	public static final SliderSetting BETTER_TAB_ROWS = BETTER_TAB.slider("rows", 20.0, 10.0, 40.0, 1.0, ValueFormat.INTEGER);
	public static final BoolSetting BETTER_TAB_PING_NUMBER = BETTER_TAB.toggle("ping_number", true);
	public static final BoolSetting BETTER_TAB_GAMEMODE = BETTER_TAB.toggle("gamemode", false);
	public static final BoolSetting BETTER_TAB_HIGHLIGHT_SELF = BETTER_TAB.toggle("highlight_self", false);
	public static final ColorSetting BETTER_TAB_SELF_COLOUR = BETTER_TAB.color("self_colour", 0xFF55FFFF, false)
		.activeWhen(() -> Modules.BETTER_TAB_HIGHLIGHT_SELF.get());

	public static final Module BOSS_BARS = module("boss_bars", Category.HUD).implemented();
	public static final SliderSetting BOSS_BARS_SCALE = BOSS_BARS.slider("scale", 0.75, 0.25, 1.0, 0.05, ValueFormat.PERCENT);
	public static final BoolSetting BOSS_BARS_COMPACT = BOSS_BARS.toggle("compact", true);
	public static final BoolSetting BOSS_BARS_STACK = BOSS_BARS.toggle("stack", true);
	public static final ChoiceSetting<BossBarColour> BOSS_BARS_COLOUR = BOSS_BARS.choice("colour", BossBarColour.DEFAULT);

	// Extra: tints the vanilla armor bar by what each piece is made of
	public static final Module ARMOR_BAR_COLORS = module("armor_bar_colors", Category.HUD).on().implemented();
	public static final BoolSetting ARMOR_BAR_COLORS_LEATHER_DYE = ARMOR_BAR_COLORS.toggle("leather_dye", false);

	// Extra: Better Locator Bar, player heads on the locator bar and keeping the XP bar visible beside it
	public static final Module BETTER_LOCATOR_BAR = module("better_locator_bar", Category.HUD).on().implemented();
	public static final BoolSetting LOCATOR_BAR_HEADS = BETTER_LOCATOR_BAR.toggle("player_heads", true);
	public static final BoolSetting LOCATOR_BAR_ON_XP = BETTER_LOCATOR_BAR.toggle("dots_on_xp_bar", true);
	public static final BoolSetting LOCATOR_BAR_ABOVE_XP = BETTER_LOCATOR_BAR.toggle("above_xp_bar", false)
		.activeWhen(() -> !Modules.LOCATOR_BAR_ON_XP.get());

	// Extra: WAILA ("What Am I Looking At"), a panel naming the block or entity under the crosshair
	public static final Module WAILA = module("waila", Category.HUD).implemented();
	public static final HudPosition WAILA_POSITION = WAILA.hud(Anchor.TOP_CENTER, 0, 0);
	public static final BoolSetting WAILA_ENTITIES = WAILA.toggle("entities", true);
	public static final BoolSetting WAILA_FLUIDS = WAILA.toggle("fluids", false);
	public static final BoolSetting WAILA_MOD_NAME = WAILA.toggle("mod_name", true);
	public static final BoolSetting WAILA_HARVEST = WAILA.toggle("harvest_info", true);
	public static final BoolSetting WAILA_PROGRESS = WAILA.toggle("break_progress", true);

	// Extra: Better Crosshair, set up like the crosshair editors of CS2 and Valorant but with fewer knobs
	public static final Module BETTER_CROSSHAIR = module("better_crosshair", Category.HUD).implemented();
	public static final ChoiceSetting<CrosshairShape> CROSSHAIR_SHAPE = BETTER_CROSSHAIR.choice("shape", CrosshairShape.CROSS);
	public static final SliderSetting CROSSHAIR_SIZE = BETTER_CROSSHAIR.slider("size", 5.0, 1.0, 20.0, 0.5, ValueFormat.PIXELS);
	public static final SliderSetting CROSSHAIR_THICKNESS = BETTER_CROSSHAIR.slider("thickness", 1.0, 0.5, 5.0, 0.5, ValueFormat.PIXELS)
		.activeWhen(() -> !Modules.CROSSHAIR_SHAPE.is(CrosshairShape.DOT));
	public static final SliderSetting CROSSHAIR_GAP = BETTER_CROSSHAIR.slider("gap", 1.0, 0.0, 10.0, 0.5, ValueFormat.PIXELS)
		.activeWhen(() -> !Modules.CROSSHAIR_SHAPE.is(CrosshairShape.DOT));
	public static final BoolSetting CROSSHAIR_DOT = BETTER_CROSSHAIR.toggle("center_dot", false)
		.activeWhen(() -> !Modules.CROSSHAIR_SHAPE.is(CrosshairShape.DOT));
	public static final ChoiceSetting<CrosshairColorMode> CROSSHAIR_COLOR_MODE = BETTER_CROSSHAIR.choice("color_mode", CrosshairColorMode.INVERT)
		.section("imtweakin.gui.section.colors");
	public static final ColorSetting CROSSHAIR_COLOR = BETTER_CROSSHAIR.color("color", 0xFFFFFFFF, true)
		.activeWhen(() -> Modules.crosshairSolid() && !Modules.CROSSHAIR_RGB.get());
	public static final BoolSetting CROSSHAIR_RGB = BETTER_CROSSHAIR.toggle("rgb", false).activeWhen(Modules::crosshairSolid);
	public static final BoolSetting CROSSHAIR_OUTLINE = BETTER_CROSSHAIR.toggle("outline", false)
		.section("imtweakin.gui.section.outline").activeWhen(Modules::crosshairSolid);
	public static final SliderSetting CROSSHAIR_OUTLINE_THICKNESS = BETTER_CROSSHAIR.slider("outline_thickness", 1.0, 0.5, 3.0, 0.5, ValueFormat.PIXELS)
		.activeWhen(Modules::crosshairOutline);
	public static final ColorSetting CROSSHAIR_OUTLINE_COLOR = BETTER_CROSSHAIR.color("outline_color", 0xFF000000, true)
		.activeWhen(() -> Modules.crosshairOutline() && !Modules.CROSSHAIR_OUTLINE_RGB.get());
	public static final BoolSetting CROSSHAIR_OUTLINE_RGB = BETTER_CROSSHAIR.toggle("outline_rgb", false).activeWhen(Modules::crosshairOutline);
	public static final SliderSetting CROSSHAIR_RGB_SPEED = BETTER_CROSSHAIR.slider("rgb_speed", 1.0, 0.1, 5.0, 0.1, ValueFormat.MULTIPLIER)
		.activeWhen(() -> Modules.crosshairSolid() && Modules.CROSSHAIR_RGB.get() || Modules.crosshairOutline() && Modules.CROSSHAIR_OUTLINE_RGB.get());

	// =====================================================================================================
	// Camera
	// =====================================================================================================

	// 42, 9 (Hide Hand When Zoomed is part of Zoom)
	public static final Module ZOOM = module("zoom", Category.CAMERA).keys("key.imtweakin.zoom").ownKey().implemented();
	public static final SliderSetting ZOOM_LEVEL = ZOOM.slider("level", 4.0, 1.5, 10.0, 0.5, ValueFormat.MULTIPLIER);
	public static final BoolSetting ZOOM_SCROLL = ZOOM.toggle("scroll", true);
	public static final BoolSetting ZOOM_KEEP_SENSITIVITY = ZOOM.toggle("keep_sensitivity", false);
	public static final SliderSetting ZOOM_SENSITIVITY = ZOOM.slider("sensitivity", 1.0, 0.25, 3.0, 0.05, ValueFormat.PERCENT)
		.activeWhen(() -> !Modules.ZOOM_KEEP_SENSITIVITY.get());
	public static final BoolSetting ZOOM_HIDE_HAND = ZOOM.toggle("hide_hand", true);
	public static final BoolSetting ZOOM_SMOOTH = ZOOM.toggle("smooth_camera", false);

	// 43
	public static final Module FREELOOK = module("freelook", Category.CAMERA).keys("key.imtweakin.freelook").ownKey().implemented();
	public static final ChoiceSetting<KeyMode> FREELOOK_MODE = FREELOOK.choice("mode", KeyMode.HOLD);

	// Extra
	public static final Module FREECAM = module("freecam", Category.CAMERA).keys("key.imtweakin.freecam").ownKey().session().implemented();
	public static final SliderSetting FREECAM_SPEED = FREECAM.slider("speed", 1.0, 0.1, 5.0, 0.1, ValueFormat.MULTIPLIER);

	// 44
	public static final Module FULLBRIGHT = module("fullbright", Category.CAMERA).implemented();
	public static final ChoiceSetting<FullbrightMode> FULLBRIGHT_MODE = FULLBRIGHT.choice("mode", FullbrightMode.GAMMA);

	// 45 (vanilla setting)
	public static final Module FOV_EFFECTS = module("fov_effects", Category.CAMERA).vanillaOnly();
	public static final VanillaOptionSetting FOV_EFFECTS_SCALE = FOV_EFFECTS.vanilla("scale", options -> options.fovEffectScale());


	// 46, 47
	public static final Module THIRD_PERSON = module("third_person", Category.CAMERA).keys("key.togglePerspective").implemented();
	public static final SliderSetting THIRD_PERSON_DISTANCE = THIRD_PERSON.slider("distance", 4.0, 1.0, 16.0, 0.5, ValueFormat.BLOCKS);
	public static final SliderSetting THIRD_PERSON_SHOULDER = THIRD_PERSON.slider("shoulder", 0.0, -2.0, 2.0, 0.1, ValueFormat.BLOCKS);
	public static final BoolSetting THIRD_PERSON_NO_CLIP = THIRD_PERSON.toggle("no_clip", true);
	public static final BoolSetting THIRD_PERSON_SKIP_FRONT = THIRD_PERSON.toggle("skip_front", true);
	public static final BoolSetting THIRD_PERSON_CROSSHAIR = THIRD_PERSON.toggle("crosshair", true);

	// 48
	public static final Module SKY = module("sky", Category.CAMERA).implemented();
	public static final SliderSetting SKY_CLOUD_HEIGHT = SKY.slider("cloud_height", 192.0, 64.0, 384.0, 1.0, ValueFormat.INTEGER);
	public static final SliderSetting SKY_FOG = SKY.slider("fog", 0.0, 0.0, 1.0, 0.01, ValueFormat.PERCENT_OR_OFF);
	public static final VanillaOptionSetting SKY_CLOUDS = SKY.vanilla("clouds", options -> options.cloudStatus());
	public static final BoolSetting SKY_CUSTOM_SKY = SKY.toggle("custom_sky", false).section("imtweakin.gui.section.colors");
	public static final ColorSetting SKY_SKY_COLOUR = SKY.color("sky_colour", 0xFF78A7FF, false).activeWhen(() -> Modules.SKY_CUSTOM_SKY.get());
	public static final BoolSetting SKY_CUSTOM_FOG = SKY.toggle("custom_fog", false);
	public static final ColorSetting SKY_FOG_COLOUR = SKY.color("fog_colour", 0xFFC0D8FF, false).activeWhen(() -> Modules.SKY_CUSTOM_FOG.get());
	public static final BoolSetting SKY_CUSTOM_CLOUDS = SKY.toggle("custom_clouds", false);
	public static final ColorSetting SKY_CLOUD_COLOUR = SKY.color("cloud_colour", 0xFFFFFFFF, false).activeWhen(() -> Modules.SKY_CUSTOM_CLOUDS.get());

	// Client side only: the server, other players and the game itself still use the real time and weather.
	public static final Module TIME_CHANGER = module("time_changer", Category.CAMERA).implemented();
	public static final SliderSetting TIME_CHANGER_TIME = TIME_CHANGER.slider("time", 6000.0, 0.0, 23900.0, 100.0, ValueFormat.INTEGER);

	public static final Module WEATHER_CHANGER = module("weather_changer", Category.CAMERA).implemented();
	public static final ChoiceSetting<WeatherMode> WEATHER_CHANGER_WEATHER = WEATHER_CHANGER.choice("weather", WeatherMode.CLEAR);

	public static final Module ITEM_PHYSICS = module("item_physics", Category.CAMERA).implemented();
	public static final SliderSetting ITEM_PHYSICS_SPIN = ITEM_PHYSICS.slider("spin", 1.0, 0.0, 2.0, 0.05, ValueFormat.PERCENT_OR_OFF);

	// Ores glow in the dark; the vein outline only shows with Connected Textures on
	public static final Module GLOWING_ORES = module("glowing_ores", Category.CAMERA).on().implemented();
	public static final BoolSetting GLOWING_ORES_OUTLINE = GLOWING_ORES.toggle("vein_outline", true)
		.activeWhen(() -> Modules.CONNECTED_TEXTURES.enabled());
	public static final BoolSetting GLOWING_ORES_DEEPSLATE = GLOWING_ORES.toggle("deepslate", true);
	public static final BoolSetting GLOWING_ORES_NETHER = GLOWING_ORES.toggle("nether", true);
	public static final BoolSetting GLOWING_ORES_COAL = GLOWING_ORES.toggle("coal", true);
	public static final BoolSetting GLOWING_ORES_SHEEN = GLOWING_ORES.toggle("sheen", true);
	/** Seconds between sheens. Applied when the menu closes, as it needs a resource reload. */
	public static final SliderSetting GLOWING_ORES_SHEEN_FREQUENCY = GLOWING_ORES.slider("sheen_frequency", 4.0, 1.0, 20.0, 0.5, ValueFormat.SECONDS)
		.activeWhen(() -> Modules.GLOWING_ORES_SHEEN.get());
	public static final SliderSetting GLOWING_ORES_LIGHT = GLOWING_ORES.slider("light", 10.0, 0.0, 15.0, 1.0, ValueFormat.INTEGER_OR_OFF);

	public static final Module CONNECTED_TEXTURES = module("connected_textures", Category.CAMERA).on().implemented();
	public static final BoolSetting CONNECTED_TEXTURES_GLASS = CONNECTED_TEXTURES.toggle("glass", true)
		.activeWhen(() -> !Continuity.loaded());
	public static final BoolSetting CONNECTED_TEXTURES_STAINED = CONNECTED_TEXTURES.toggle("stained_glass", true)
		.activeWhen(() -> !Continuity.loaded());
	public static final BoolSetting CONNECTED_TEXTURES_TINTED = CONNECTED_TEXTURES.toggle("tinted_glass", true)
		.activeWhen(() -> !Continuity.loaded());
	public static final BoolSetting CONNECTED_TEXTURES_PANES = CONNECTED_TEXTURES.toggle("panes", true)
		.activeWhen(() -> !Continuity.loaded());

	// Client-side Dynamic Lighting: held torches, dropped glowing items and burning entities illuminate nearby blocks
	public static final Module DYNAMIC_LIGHTING = module("dynamic_lighting", Category.CAMERA).on().implemented();
	public static final BoolSetting DYNAMIC_LIGHTING_HELD = DYNAMIC_LIGHTING.toggle("held_items", true);
	public static final BoolSetting DYNAMIC_LIGHTING_DROPPED = DYNAMIC_LIGHTING.toggle("dropped_items", true);
	public static final BoolSetting DYNAMIC_LIGHTING_ENTITIES = DYNAMIC_LIGHTING.toggle("entities", true);
	public static final BoolSetting DYNAMIC_LIGHTING_WATER = DYNAMIC_LIGHTING.toggle("water_sensitive", false);
	public static final SliderSetting DYNAMIC_LIGHTING_INTENSITY = DYNAMIC_LIGHTING.slider("intensity", 1.0, 0.5, 1.0, 0.05, ValueFormat.PERCENT);

	// GPU Motion Blur post-effect (world only, HUD stays crisp)
	public static final Module MOTION_BLUR = module("motion_blur", Category.CAMERA).implemented();
	public static final SliderSetting MOTION_BLUR_STRENGTH = MOTION_BLUR.slider("strength", 0.45, 0.0, 1.0, 0.05, ValueFormat.PERCENT);
	public static final ChoiceSetting<MotionBlurMode> MOTION_BLUR_MODE = MOTION_BLUR.choice("mode", MotionBlurMode.CAMERA);
	public static final SliderSetting MOTION_BLUR_SAMPLES = MOTION_BLUR.slider("samples", 8.0, 4.0, 16.0, 2.0, ValueFormat.INTEGER)
		.activeWhen(() -> !Modules.MOTION_BLUR_MODE.is(MotionBlurMode.ACCUMULATION));

	// =====================================================================================================
	// Inventory & items
	// =====================================================================================================

	// 49
	public static final Module SHULKER_PREVIEW = module("shulker_preview", Category.INVENTORY).on().implemented();
	public static final BoolSetting SHULKER_PREVIEW_SHIFT = SHULKER_PREVIEW.toggle("require_shift", false);
	public static final BoolSetting SHULKER_PREVIEW_ENDER = SHULKER_PREVIEW.toggle("ender_chest", false);

	// 50
	public static final Module MAP_PREVIEW = module("map_preview", Category.INVENTORY).on().implemented();
	public static final SliderSetting MAP_PREVIEW_SCALE = MAP_PREVIEW.slider("scale", 1.0, 0.5, 2.0, 0.05, ValueFormat.PERCENT);
	public static final BoolSetting MAP_PREVIEW_SHIFT = MAP_PREVIEW.toggle("require_shift", false);

	// Extra: shows every item of a bundle instead of the first 12
	public static final Module BUNDLE_PREVIEW = module("bundle_preview", Category.INVENTORY).on().implemented();
	public static final SliderSetting BUNDLE_PREVIEW_COLUMNS = BUNDLE_PREVIEW.slider("columns", 8.0, 4.0, 12.0, 1.0, ValueFormat.INTEGER);

	// 51
	public static final Module INVENTORY_SORT = module("inventory_sort", Category.INVENTORY).keys("key.imtweakin.sort").ownKey().implemented();
	public static final ChoiceSetting<SortOrder> INVENTORY_SORT_ORDER = INVENTORY_SORT.choice("order", SortOrder.CREATIVE_ORDER);
	public static final BoolSetting INVENTORY_SORT_BUTTON = INVENTORY_SORT.toggle("button", true);
	public static final BoolSetting INVENTORY_SORT_CONTAINERS = INVENTORY_SORT.toggle("sort_containers", false);

	// 52 (the split-stack shift-click bug fix is always on and has no setting)
	public static final Module MOUSE_TWEAKS = module("mouse_tweaks", Category.INVENTORY).implemented();
	public static final BoolSetting MOUSE_TWEAKS_DRAG = MOUSE_TWEAKS.toggle("drag_move", true);
	public static final BoolSetting MOUSE_TWEAKS_SCROLL = MOUSE_TWEAKS.toggle("scroll_transfer", true);
	public static final BoolSetting MOUSE_TWEAKS_SHIFT_DRAG = MOUSE_TWEAKS.toggle("shift_drag", true);

	// 53
	public static final Module ITEM_LOCK = module("item_lock", Category.INVENTORY).keys("key.imtweakin.lock_slot").implemented();
	public static final BoolSetting ITEM_LOCK_DROP = ITEM_LOCK.toggle("prevent_drop", true);
	public static final BoolSetting ITEM_LOCK_MOVE = ITEM_LOCK.toggle("prevent_move", false);

	// 54 (the id is still "durability_colors", from before it showed durability numbers too)
	public static final Module DURABILITY_COLORS = module("durability_colors", Category.INVENTORY).implemented();
	public static final BoolSetting DURABILITY_COLORS_TOOLTIP = DURABILITY_COLORS.toggle("tooltip", true)
		.section("imtweakin.gui.section.durability_info");
	public static final BoolSetting DURABILITY_COLORS_ALWAYS = DURABILITY_COLORS.toggle("always_show", false);
	public static final ColorSetting DURABILITY_COLORS_FULL = DURABILITY_COLORS.color("full", 0xFF00FF00, false)
		.section("imtweakin.gui.section.colors");
	public static final ColorSetting DURABILITY_COLORS_EMPTY = DURABILITY_COLORS.color("empty", 0xFFFF0000, false);
	public static final BoolSetting DURABILITY_COLORS_SPECIAL = DURABILITY_COLORS.toggle("special_items", true);
	public static final TextSetting DURABILITY_COLORS_SPECIAL_LIST = DURABILITY_COLORS.text("special_list", "minecraft:elytra, minecraft:mace, minecraft:trident", 256);
	public static final ColorSetting DURABILITY_COLORS_SPECIAL_COLOR = DURABILITY_COLORS.color("special_color", 0xFFAA55FF, false);

	// 55

	// 56
	public static final Module TOOLTIP_INFO = module("tooltip_info", Category.INVENTORY).implemented();
	public static final BoolSetting TOOLTIP_INFO_FOOD = TOOLTIP_INFO.toggle("food", true);
	public static final BoolSetting TOOLTIP_INFO_POTION = TOOLTIP_INFO.toggle("potion", true);

	// 57
	public static final Module PICKUP_NOTIFICATIONS = module("pickup_notifications", Category.INVENTORY).implemented();
	public static final SliderSetting PICKUP_NOTIFICATIONS_DURATION = PICKUP_NOTIFICATIONS.slider("duration", 3.0, 1.0, 10.0, 0.5, ValueFormat.SECONDS);
	public static final SliderSetting PICKUP_NOTIFICATIONS_LINES = PICKUP_NOTIFICATIONS.slider("max_lines", 5.0, 1.0, 10.0, 1.0, ValueFormat.INTEGER);
	public static final HudPosition PICKUP_NOTIFICATIONS_POSITION = PICKUP_NOTIFICATIONS.hud(Anchor.MIDDLE_RIGHT, 0, 16);

	// 59
	public static final Module CONTAINER_SEARCH = module("container_search", Category.INVENTORY).implemented();

	// 60
	public static final Module HOTBAR_SWAP = module("hotbar_swap", Category.INVENTORY).keys("key.imtweakin.hotbar_swap").ownKey().implemented();
	public static final ChoiceSetting<HotbarRow> HOTBAR_SWAP_ROW = HOTBAR_SWAP.choice("row", HotbarRow.CYCLE);

	// JEI/NEI-style lookup: a search bar beside containers, recipes and other sources in a vanilla-style screen
	public static final Module RECIPE_LOOKUP = module("recipe_lookup", Category.INVENTORY).on().keys("key.imtweakin.recipes").implemented();

	// Dark GUI textures, made from the vanilla ones at reload (see DarkMode)
	public static final Module DARK_MODE = module("dark_mode", Category.INVENTORY).implemented();
	public static final BoolSetting DARK_MODE_TEXT = DARK_MODE.toggle("light_text", true);
	public static final BoolSetting DARK_MODE_RECIPE_BOOK = DARK_MODE.toggle("recipe_book", true);
	public static final BoolSetting DARK_MODE_ADVANCEMENTS = DARK_MODE.toggle("advancements", true);
	public static final BoolSetting DARK_MODE_TOASTS = DARK_MODE.toggle("toasts", true);

	// Container Quick Actions: Deposit Matching, Loot All and Restock buttons routed through ClickPacer
	public static final Module CONTAINER_ACTIONS = module("container_actions", Category.INVENTORY).implemented();
	public static final BoolSetting CONTAINER_ACTIONS_DEPOSIT = CONTAINER_ACTIONS.toggle("deposit", true);
	public static final BoolSetting CONTAINER_ACTIONS_LOOT = CONTAINER_ACTIONS.toggle("loot", true);
	public static final BoolSetting CONTAINER_ACTIONS_RESTOCK = CONTAINER_ACTIONS.toggle("restock", true);
	// Opt-out under a new id, so the old "include_hotbar" (off) choice can no longer leave the hotbar behind.
	public static final BoolSetting CONTAINER_ACTIONS_SKIP_HOTBAR = CONTAINER_ACTIONS.toggle("skip_hotbar", false);

	// =====================================================================================================
	// Survival
	// =====================================================================================================

	// 61 (vanilla settings + optional instant-stop toggle disabled by Vanilla preset)
	public static final Module TOGGLE_SPRINT = module("toggle_sprint", Category.SURVIVAL).keys("key.sprint", "key.sneak").vanillaOnly();
	public static final VanillaOptionSetting TOGGLE_SPRINT_SPRINT = TOGGLE_SPRINT.vanilla("sprint", options -> options.toggleSprint());
	public static final VanillaOptionSetting TOGGLE_SPRINT_SNEAK = TOGGLE_SPRINT.vanilla("sneak", options -> options.toggleCrouch());
	public static final BoolSetting TOGGLE_SPRINT_INSTANT_STOP = TOGGLE_SPRINT.toggle("instant_stop", false);

	// 62
	public static final Module AUTO_RECONNECT = module("auto_reconnect", Category.SURVIVAL).implemented();
	public static final SliderSetting AUTO_RECONNECT_DELAY = AUTO_RECONNECT.slider("delay", 5.0, 3.0, 60.0, 1.0, ValueFormat.SECONDS);
	public static final SliderSetting AUTO_RECONNECT_ATTEMPTS = AUTO_RECONNECT.slider("attempts", 5.0, 1.0, 20.0, 1.0, ValueFormat.INTEGER);

	// 63
	public static final Module DEATH_COORDS = module("death_coords", Category.SURVIVAL).on().implemented();
	public static final BoolSetting DEATH_COORDS_CHAT = DEATH_COORDS.toggle("chat", true);
	public static final BoolSetting DEATH_COORDS_WAYPOINT = DEATH_COORDS.toggle("waypoint", true);

	// 64
	public static final Module WAYPOINTS = module("waypoints", Category.WAYPOINTS).on().keys("key.imtweakin.waypoint_add", "key.imtweakin.waypoints").implemented();
	public static final BoolSetting WAYPOINTS_DISTANCE = WAYPOINTS.toggle("distance", true);
	public static final BoolSetting WAYPOINTS_BEAM = WAYPOINTS.toggle("beam", true);
	public static final SliderSetting WAYPOINTS_TEXT_SIZE = WAYPOINTS.slider("text_size", 1.0, 0.5, 4.0, 0.05, ValueFormat.PERCENT);

	// 39 (replaced Chunk Borders): a map of any seed's biomes and structures, like Chunkbase. A tool, so no switch.
	public static final Module SEED_MAP = module("seed_map", Category.SEED_MAP).keys("key.imtweakin.seed_map").ownKey().settingsOnly();
	public static final TextSetting SEED_MAP_SEED = SEED_MAP.text("seed", "", 32);
	/** Outlines slime chunks on the ground in the world; turned off by the Vanilla preset like a module would be. */
	public static final BoolSetting SEED_MAP_SLIME = SEED_MAP.toggle("slime_chunks", false);
	/** What the map shows, remembered between uses. */
	public static final TextSetting SEED_MAP_HIDDEN = SEED_MAP.text("hidden", "mineshaft", 512).hidden();
	public static final BoolSetting SEED_MAP_BIOMES = SEED_MAP.toggle("biomes", true).hidden();
	public static final BoolSetting SEED_MAP_SLIME_LAYER = SEED_MAP.toggle("slime_layer", false).hidden();
	public static final BoolSetting SEED_MAP_GRID = SEED_MAP.toggle("grid", true).hidden();
	public static final BoolSetting SEED_MAP_WAYPOINTS = SEED_MAP.toggle("waypoints", true).hidden();

	// 65
	public static final Module BLOCK_OUTLINE = module("block_outline", Category.SURVIVAL).implemented();
	public static final ColorSetting BLOCK_OUTLINE_COLOR = BLOCK_OUTLINE.color("color", 0x66000000, true)
		.activeWhen(() -> !Modules.BLOCK_OUTLINE_RGB.get());
	public static final SliderSetting BLOCK_OUTLINE_THICKNESS = BLOCK_OUTLINE.slider("thickness", 1.0, 0.5, 5.0, 0.25, ValueFormat.MULTIPLIER);
	public static final BoolSetting BLOCK_OUTLINE_RGB = BLOCK_OUTLINE.toggle("rgb", false);
	public static final SliderSetting BLOCK_OUTLINE_RGB_SPEED = BLOCK_OUTLINE.slider("rgb_speed", 1.0, 0.1, 5.0, 0.1, ValueFormat.MULTIPLIER)
		.activeWhen(() -> Modules.BLOCK_OUTLINE_RGB.get());

	// 66
	public static final Module ENTITY_OUTLINES = module("entity_outlines", Category.CHEATS).cheat().implemented();
	public static final BoolSetting ENTITY_OUTLINES_ITEMS = ENTITY_OUTLINES.toggle("items", true);
	public static final ColorSetting ENTITY_OUTLINES_ITEMS_COLOR = ENTITY_OUTLINES.color("items_color", 0xFFFFFFFF, false)
		.activeWhen(() -> Modules.ENTITY_OUTLINES_ITEMS.get());
	public static final BoolSetting ENTITY_OUTLINES_PLAYERS = ENTITY_OUTLINES.toggle("players", false);
	public static final BoolSetting ENTITY_OUTLINES_TEAM_COLOR = ENTITY_OUTLINES.toggle("team_color", true)
		.activeWhen(() -> Modules.ENTITY_OUTLINES_PLAYERS.get());
	public static final ColorSetting ENTITY_OUTLINES_PLAYERS_COLOR = ENTITY_OUTLINES.color("players_color", 0xFFFFFFFF, false)
		.activeWhen(() -> Modules.ENTITY_OUTLINES_PLAYERS.get() && !Modules.ENTITY_OUTLINES_TEAM_COLOR.get());
	public static final BoolSetting ENTITY_OUTLINES_HOSTILE = ENTITY_OUTLINES.toggle("hostile", false);
	public static final ColorSetting ENTITY_OUTLINES_HOSTILE_COLOR = ENTITY_OUTLINES.color("hostile_color", 0xFFFF5555, false)
		.activeWhen(() -> Modules.ENTITY_OUTLINES_HOSTILE.get());
	public static final BoolSetting ENTITY_OUTLINES_PASSIVE = ENTITY_OUTLINES.toggle("passive", false);
	public static final ColorSetting ENTITY_OUTLINES_PASSIVE_COLOR = ENTITY_OUTLINES.color("passive_color", 0xFF55FF55, false)
		.activeWhen(() -> Modules.ENTITY_OUTLINES_PASSIVE.get());

	// 67
	public static final Module TOOL_PROTECTION = module("tool_protection", Category.SURVIVAL).implemented();
	public static final SliderSetting TOOL_PROTECTION_THRESHOLD = TOOL_PROTECTION.slider("threshold", 5.0, 1.0, 50.0, 1.0, ValueFormat.INTEGER);

	// 69
	public static final Module PLACEMENT_PREVIEW = module("placement_preview", Category.SURVIVAL).implemented();
	public static final SliderSetting PLACEMENT_PREVIEW_OPACITY = PLACEMENT_PREVIEW.slider("opacity", 0.4, 0.1, 1.0, 0.05, ValueFormat.PERCENT);

	// 70
	public static final Module BEACON_RANGE = module("beacon_range", Category.SURVIVAL).implemented();
	public static final ColorSetting BEACON_RANGE_COLOR = BEACON_RANGE.color("color", 0x5500FFFF, true);

	// 72 (pause is the vanilla F3 + P option; the module toggle controls muting)
	public static final Module UNFOCUSED = module("unfocused", Category.SURVIVAL).implemented();
	public static final SliderSetting UNFOCUSED_VOLUME = UNFOCUSED.slider("volume", 0.0, 0.0, 1.0, 0.01, ValueFormat.PERCENT_OR_OFF);
	public static final VanillaToggleSetting UNFOCUSED_PAUSE = UNFOCUSED.vanillaToggle(
		"pause",
		() -> Minecraft.getInstance().options.pauseOnLostFocus,
		value -> Minecraft.getInstance().options.pauseOnLostFocus = value
	);

	// 73 Better Chat (the id is still "chat_tweaks", its old name, so saved settings carry over)
	public static final Module CHAT_TWEAKS = module("chat_tweaks", Category.SURVIVAL).implemented();
	public static final BoolSetting CHAT_TWEAKS_TIMESTAMPS = CHAT_TWEAKS.toggle("timestamps", true);
	public static final SliderSetting CHAT_TWEAKS_HISTORY = CHAT_TWEAKS.slider("history", 500.0, 100.0, 2000.0, 100.0, ValueFormat.INTEGER);
	public static final BoolSetting CHAT_TWEAKS_STACK = CHAT_TWEAKS.toggle("stack_repeats", true);
	public static final BoolSetting CHAT_TWEAKS_MASK_COPY = CHAT_TWEAKS.toggle("mask_copy", false);
	public static final BoolSetting CHAT_TWEAKS_COPY = CHAT_TWEAKS.toggle("copy_on_click", true);
	public static final BoolSetting CHAT_TWEAKS_HEADS = CHAT_TWEAKS.toggle("player_heads", true);
	public static final BoolSetting CHAT_TWEAKS_COORDINATES = CHAT_TWEAKS.toggle("tab_coordinates", true);
	public static final VanillaOptionSetting CHAT_TWEAKS_PERSISTENT = CHAT_TWEAKS.vanilla("persistent", options -> options.saveChatDrafts());
	public static final ColorSetting CHAT_TWEAKS_BACKGROUND = CHAT_TWEAKS.color("background", 0xFF000000, false)
		.section("imtweakin.gui.section.background");
	public static final VanillaOptionSetting CHAT_TWEAKS_BACKGROUND_OPACITY = CHAT_TWEAKS.vanilla("background_opacity", options -> options.textBackgroundOpacity());

	// 75: off means the F3 screen is plain vanilla
	public static final Module BETTER_F3 = module("better_f3", Category.SURVIVAL).implemented();
	public static final ChoiceSetting<F3Layout> BETTER_F3_LAYOUT = BETTER_F3.choice("layout", F3Layout.BOTH_SIDES);
	public static final ChoiceSetting<F3Style> BETTER_F3_STYLE = BETTER_F3.choice("style", F3Style.MODERN);
	public static final BoolSetting BETTER_F3_TOP = BETTER_F3.toggle("top_lines", true).section("imtweakin.gui.section.show");
	public static final BoolSetting BETTER_F3_POSITION = BETTER_F3.toggle("position", true);
	public static final BoolSetting BETTER_F3_LOOKING_AT = BETTER_F3.toggle("looking_at", true);
	public static final BoolSetting BETTER_F3_LIGHT = BETTER_F3.toggle("light", true);
	public static final BoolSetting BETTER_F3_PERFORMANCE = BETTER_F3.toggle("performance", true);
	public static final BoolSetting BETTER_F3_WORLD = BETTER_F3.toggle("world_generation", false);
	public static final BoolSetting BETTER_F3_OTHER = BETTER_F3.toggle("other", true);
	public static final BoolSetting BETTER_F3_HELP = BETTER_F3.toggle("help", false);
	public static final BoolSetting BETTER_F3_SLIME = BETTER_F3.toggle("slime_chunk", true).section("imtweakin.gui.section.extra_info");
	public static final BoolSetting BETTER_F3_FOOD = BETTER_F3.toggle("food", true);
	public static final BoolSetting BETTER_F3_CURSOR = BETTER_F3.toggle("always_cursor", false);

	public static final Module SAFE_WALK = module("safe_walk", Category.SURVIVAL).implemented();
	public static final ChoiceSetting<SafeWalkMode> SAFE_WALK_MODE = SAFE_WALK.choice("mode", SafeWalkMode.STOP);

	public static final Module NO_AXE_STRIP = module("no_axe_strip", Category.SURVIVAL).implemented();
	public static final BoolSetting NO_AXE_STRIP_SNEAK = NO_AXE_STRIP.toggle("allow_sneaking", true);

	public static final Module SIGN_COPY = module("sign_copy", Category.SURVIVAL).implemented();
	public static final BoolSetting SIGN_COPY_LAST = SIGN_COPY.toggle("copy_last", false);
	public static final TextSetting SIGN_COPY_LINE_1 = SIGN_COPY.text("line_1", "", 90).section("imtweakin.gui.section.template")
		.activeWhen(() -> !Modules.SIGN_COPY_LAST.get());
	public static final TextSetting SIGN_COPY_LINE_2 = SIGN_COPY.text("line_2", "", 90).activeWhen(() -> !Modules.SIGN_COPY_LAST.get());
	public static final TextSetting SIGN_COPY_LINE_3 = SIGN_COPY.text("line_3", "", 90).activeWhen(() -> !Modules.SIGN_COPY_LAST.get());
	public static final TextSetting SIGN_COPY_LINE_4 = SIGN_COPY.text("line_4", "", 90).activeWhen(() -> !Modules.SIGN_COPY_LAST.get());
	/** The text of the last sign written by hand, one line per row; what Copy Last Sign places. */
	public static final TextSetting SIGN_COPY_LAST_TEXT = SIGN_COPY.text("last_text", "", 4 * 400).hidden();

	public static final Module SOCD = module("socd", Category.PVP).implemented();

	public static final Module SOUND_BLOCKER = module("sound_blocker", Category.SURVIVAL).implemented();
	public static final TextSetting SOUND_BLOCKER_SOUNDS = SOUND_BLOCKER.text("sounds", "", 8192)
		.multiOptions(SoundBlocker::soundChoices, SoundBlocker::soundName);

	public static final Module BREADCRUMBS = module("breadcrumbs", Category.SURVIVAL).keys("key.imtweakin.clear_breadcrumbs").implemented();
	public static final SliderSetting BREADCRUMBS_SPACING = BREADCRUMBS.slider("spacing", 1.0, 0.25, 5.0, 0.25, ValueFormat.BLOCKS);
	public static final ColorSetting BREADCRUMBS_COLOUR = BREADCRUMBS.color("colour", 0xFFFF5555, false);
	public static final BoolSetting BREADCRUMBS_CLEAR_DEATH = BREADCRUMBS.toggle("clear_on_death", true).section("imtweakin.gui.section.clear_crumbs");
	public static final BoolSetting BREADCRUMBS_CLEAR_DIMENSION = BREADCRUMBS.toggle("clear_on_dimension", true);
	public static final BoolSetting BREADCRUMBS_CLEAR_LEAVE = BREADCRUMBS.toggle("clear_on_leave", true);

	public static final Module TRAJECTORIES = module("trajectories", Category.SURVIVAL).implemented();
	public static final ColorSetting TRAJECTORIES_COLOUR = TRAJECTORIES.color("colour", 0xFFFFFFFF, false);
	public static final ColorSetting TRAJECTORIES_HIT_COLOUR = TRAJECTORIES.color("hit_colour", 0xFFFF5555, false);

	// Technical radius visualizations: mob despawn spheres, villager iron golem boxes, spawners, conduits, sculk, lightning rods & wardens
	public static final Module RADIUS_OVERLAYS = module("radius_overlays", Category.SURVIVAL)
		.keys("key.imtweakin.radius_anchor").implemented();
	public static final ChoiceSetting<RadiusAnchorMode> RADIUS_ANCHOR_MODE = RADIUS_OVERLAYS.choice("anchor_mode", RadiusAnchorMode.FOLLOW_PLAYER);
	public static final ChoiceSetting<RadiusStyle> RADIUS_STYLE = RADIUS_OVERLAYS.choice("style", RadiusStyle.THREE_RINGS);
	public static final SliderSetting RADIUS_OPACITY = RADIUS_OVERLAYS.slider("opacity", 0.75, 0.15, 1.0, 0.05, ValueFormat.PERCENT);
	public static final BoolSetting RADIUS_DESPAWN_24 = RADIUS_OVERLAYS.toggle("despawn_24", true).section("imtweakin.gui.section.despawn_spheres");
	public static final BoolSetting RADIUS_DESPAWN_32 = RADIUS_OVERLAYS.toggle("despawn_32", false);
	public static final BoolSetting RADIUS_DESPAWN_128 = RADIUS_OVERLAYS.toggle("despawn_128", true);
	public static final BoolSetting RADIUS_GOLEM_SPAWN = RADIUS_OVERLAYS.toggle("golem_spawn", true).section("imtweakin.gui.section.village_radii");
	public static final BoolSetting RADIUS_GOLEM_DETECT = RADIUS_OVERLAYS.toggle("golem_detect", false);
	public static final BoolSetting RADIUS_VILLAGER_GOSSIP = RADIUS_OVERLAYS.toggle("villager_gossip", false);
	public static final BoolSetting RADIUS_SPAWNER = RADIUS_OVERLAYS.toggle("spawner", true).section("imtweakin.gui.section.world_radii");
	public static final BoolSetting RADIUS_CONDUIT = RADIUS_OVERLAYS.toggle("conduit", false);
	public static final BoolSetting RADIUS_SCULK = RADIUS_OVERLAYS.toggle("sculk", false);
	public static final BoolSetting RADIUS_LIGHTNING_ROD = RADIUS_OVERLAYS.toggle("lightning_rod", false);
	public static final BoolSetting RADIUS_WARDEN = RADIUS_OVERLAYS.toggle("warden", false);

	// Horse & Mount Stats: exact health, speed (b/s), jump height (blocks) and chest slots in inventory and in-world
	public static final Module HORSE_STATS = module("horse_stats", Category.SURVIVAL).implemented();
	public static final BoolSetting HORSE_STATS_INVENTORY = HORSE_STATS.toggle("in_inventory", true);
	public static final BoolSetting HORSE_STATS_WORLD = HORSE_STATS.toggle("in_world", true);
	public static final HudPosition HORSE_STATS_POSITION = HORSE_STATS.hud(Anchor.TOP_CENTER, 0, 0);

	// Screenshots: auto-copy to clipboard, gallery, drawing tools and cropping editor. Always on, like Seed Map.
	public static final Module SCREENSHOT_MANAGER = module("screenshot_manager", Category.SCREENSHOTS)
		.keys("key.imtweakin.screenshots").ownKey().settingsOnly();
	public static final BoolSetting SCREENSHOT_COPY_CLIPBOARD = SCREENSHOT_MANAGER.toggle("copy_clipboard", true);
	public static final BoolSetting SCREENSHOT_SHOW_TOAST = SCREENSHOT_MANAGER.toggle("show_toast", true);
	public static final BoolSetting SCREENSHOT_OPEN_EDITOR = SCREENSHOT_MANAGER.toggle("open_editor", false);

	// Mouse Tuning: 2D sensor rotation angle correction and smooth axis angle snapping
	public static final Module MOUSE_TUNING = module("mouse_tuning", Category.CAMERA).implemented();
	public static final SliderSetting MOUSE_SENSOR_ROTATION = MOUSE_TUNING.slider("sensor_rotation", 0.0, -45.0, 45.0, 0.5, ValueFormat.DEGREES)
		.section("imtweakin.gui.section.sensor_rotation");
	public static final BoolSetting MOUSE_ANGLE_SNAP = MOUSE_TUNING.toggle("angle_snap", true)
		.section("imtweakin.gui.section.angle_snapping");
	public static final ChoiceSetting<SnapAxes> MOUSE_SNAP_AXES = MOUSE_TUNING.choice("snap_axes", SnapAxes.HORIZONTAL_ONLY)
		.activeWhen(() -> Modules.MOUSE_ANGLE_SNAP.get());
	public static final SliderSetting MOUSE_SNAP_THRESHOLD = MOUSE_TUNING.slider("snap_threshold", 8.0, 1.0, 30.0, 0.5, ValueFormat.DEGREES)
		.activeWhen(() -> Modules.MOUSE_ANGLE_SNAP.get());
	public static final SliderSetting MOUSE_SNAP_STRENGTH = MOUSE_TUNING.slider("snap_strength", 0.85, 0.1, 1.0, 0.05, ValueFormat.PERCENT)
		.activeWhen(() -> Modules.MOUSE_ANGLE_SNAP.get());
	public static final SliderSetting MOUSE_SNAP_MIN_SPEED = MOUSE_TUNING.slider("snap_min_speed", 1.5, 0.0, 20.0, 0.5, ValueFormat.DECIMAL)
		.activeWhen(() -> Modules.MOUSE_ANGLE_SNAP.get());

	// =====================================================================================================
	// Automation
	// =====================================================================================================

	// 77a
	public static final Module AUTO_REPLANT = module("auto_replant", Category.AUTOMATION).implemented();
	public static final BoolSetting AUTO_REPLANT_MATURE = AUTO_REPLANT.toggle("only_mature", true);

	// 77b
	public static final Module VILLAGER_REFRESH = module("villager_refresh", Category.AUTOMATION).keys("key.imtweakin.villager_refresh").ownKey().implemented();
	public static final TextSetting VILLAGER_REFRESH_ENCHANTMENT = VILLAGER_REFRESH.text("enchantment", "", 64)
		.options(VillagerRefresh::enchantmentChoices, VillagerRefresh::enchantmentName);
	public static final BoolSetting VILLAGER_REFRESH_MAX_LEVEL = VILLAGER_REFRESH.toggle("max_level", true);
	public static final SliderSetting VILLAGER_REFRESH_MAX_PRICE = VILLAGER_REFRESH.slider("max_price", 64.0, 5.0, 64.0, 1.0, ValueFormat.INTEGER);

	// Extra
	public static final Module AUTOCLICKER = module("autoclicker", Category.AUTOMATION).keys("key.imtweakin.autoclicker").ownKey().session().implemented();
	public static final ChoiceSetting<ClickerMode> AUTOCLICKER_MODE = AUTOCLICKER.choice("mode", ClickerMode.WHEN_READY);
	public static final ChoiceSetting<ClickerButton> AUTOCLICKER_BUTTON = AUTOCLICKER.choice("button", ClickerButton.LEFT);
	public static final SliderSetting AUTOCLICKER_CPS = AUTOCLICKER.slider("cps", 10.0, 1.0, 20.0, 1.0, ValueFormat.INTEGER)
		.activeWhen(() -> Modules.AUTOCLICKER_MODE.is(ClickerMode.FIXED_CPS));
	public static final BoolSetting AUTOCLICKER_STATUS = AUTOCLICKER.toggle("status", true);
	public static final HudPosition AUTOCLICKER_POSITION = AUTOCLICKER.hud(Anchor.BOTTOM_LEFT, 0, -24);

	public static final Module AUTO_REPLENISH = module("auto_replenish", Category.AUTOMATION).implemented();
	public static final SliderSetting AUTO_REPLENISH_THRESHOLD = AUTO_REPLENISH.slider("threshold", 8.0, 1.0, 63.0, 1.0, ValueFormat.INTEGER);
	public static final BoolSetting AUTO_REPLENISH_OFFHAND = AUTO_REPLENISH.toggle("offhand", true);
	public static final BoolSetting AUTO_REPLENISH_UNSTACKABLE = AUTO_REPLENISH.toggle("unstackable", false);

	public static final Module AUTO_TOOL = module("auto_tool", Category.AUTOMATION).implemented();
	public static final BoolSetting AUTO_TOOL_SWITCH_BACK = AUTO_TOOL.toggle("switch_back", true);
	public static final BoolSetting AUTO_TOOL_SNEAK = AUTO_TOOL.toggle("not_while_sneaking", false);

	public static final Module AUTO_ELYTRA = module("auto_elytra", Category.AUTOMATION).implemented();
	public static final BoolSetting AUTO_ELYTRA_SWAP_BACK = AUTO_ELYTRA.toggle("swap_back", true);

	public static final Module AUTO_RESPAWN = module("auto_respawn", Category.AUTOMATION).implemented();
	public static final SliderSetting AUTO_RESPAWN_DELAY = AUTO_RESPAWN.slider("delay", 1.0, 0.0, 5.0, 0.5, ValueFormat.SECONDS);

	public static final Module ANTI_AFK = module("anti_afk", Category.AUTOMATION).implemented();
	public static final SliderSetting ANTI_AFK_INTERVAL = ANTI_AFK.slider("interval", 30.0, 5.0, 300.0, 5.0, ValueFormat.SECONDS);
	public static final BoolSetting ANTI_AFK_JUMP = ANTI_AFK.toggle("jump", true);
	public static final BoolSetting ANTI_AFK_ROTATE = ANTI_AFK.toggle("rotate", false);
	public static final BoolSetting ANTI_AFK_SNEAK = ANTI_AFK.toggle("sneak", false);

	public static final Module AUTO_FISH = module("auto_fish", Category.AUTOMATION).implemented();
	public static final BoolSetting AUTO_FISH_RECAST = AUTO_FISH.toggle("recast", true);
	public static final SliderSetting AUTO_FISH_DELAY = AUTO_FISH.slider("recast_delay", 1.0, 0.25, 5.0, 0.25, ValueFormat.SECONDS)
		.activeWhen(() -> Modules.AUTO_FISH_RECAST.get());

	// =====================================================================================================
	// Cheats (several adapted from Meteor Client)
	// =====================================================================================================

	// Creative-style flight in survival: double-tap jump to fly, landing stops flying but leaves the module on
	public static final Module FLIGHT = module("flight", Category.CHEATS).cheat().implemented();
	public static final SliderSetting FLIGHT_SPEED = FLIGHT.slider("speed", 1.0, 0.25, 5.0, 0.05, ValueFormat.MULTIPLIER);

	public static final Module BOAT_FLY = module("boat_fly", Category.CHEATS).cheat().implemented();
	public static final SliderSetting BOAT_FLY_SPEED = BOAT_FLY.slider("speed", 10.0, 1.0, 50.0, 0.5, ValueFormat.unit("blocks_per_second"));
	public static final SliderSetting BOAT_FLY_VERTICAL = BOAT_FLY.slider("vertical_speed", 6.0, 1.0, 20.0, 0.5, ValueFormat.unit("blocks_per_second"));

	public static final Module XRAY = module("xray", Category.CHEATS).keys("key.imtweakin.xray").ownKey().cheat().implemented();
	public static final TextSetting XRAY_BLOCKS = XRAY.text("blocks", Xray.DEFAULT_BLOCKS, 8192)
		.multiOptions(Xray::blockChoices, Xray::blockName);
	public static final BoolSetting XRAY_FLUIDS = XRAY.toggle("show_fluids", false);

	// Block ESP: boxes around the picked blocks, through walls. Highlight Containers was the Container Highlight module (#71).
	public static final Module BLOCK_HIGHLIGHTS = module("block_highlights", Category.CHEATS).cheat().implemented();
	public static final TextSetting BLOCK_HIGHLIGHTS_BLOCKS = BLOCK_HIGHLIGHTS.text("blocks", BlockHighlights.DEFAULT_BLOCKS, 8192)
		.multiOptions(BlockHighlights::blockChoices, Xray::blockName);
	public static final ColorSetting BLOCK_HIGHLIGHTS_COLOR = BLOCK_HIGHLIGHTS.color("color", 0x5533CCFF, true);
	public static final BoolSetting BLOCK_HIGHLIGHTS_CONTAINERS = BLOCK_HIGHLIGHTS.toggle("highlight_containers", true);
	public static final ColorSetting BLOCK_HIGHLIGHTS_CONTAINER_COLOR = BLOCK_HIGHLIGHTS.color("container_color", 0x66FFAA00, true)
		.activeWhen(BLOCK_HIGHLIGHTS_CONTAINERS::get);
	public static final BoolSetting BLOCK_HIGHLIGHTS_FILL = BLOCK_HIGHLIGHTS.toggle("fill", true);
	public static final BoolSetting BLOCK_HIGHLIGHTS_TRACERS = BLOCK_HIGHLIGHTS.toggle("tracers", false);

	public static final Module AIR_PLACE = module("air_place", Category.CHEATS).cheat().implemented();
	public static final SliderSetting AIR_PLACE_RANGE = AIR_PLACE.slider("range", 4.5, 1.0, 6.0, 0.5, ValueFormat.BLOCKS);
	public static final BoolSetting AIR_PLACE_OUTLINE = AIR_PLACE.toggle("outline", true);

	public static final Module NO_CLICK_COOLDOWN = module("no_click_cooldown", Category.CHEATS).cheat().implemented();
	public static final BoolSetting NO_CLICK_COOLDOWN_ATTACK = NO_CLICK_COOLDOWN.toggle("missed_attack", true);
	public static final BoolSetting NO_CLICK_COOLDOWN_USE = NO_CLICK_COOLDOWN.toggle("use", true);
	public static final BoolSetting NO_CLICK_COOLDOWN_BREAK = NO_CLICK_COOLDOWN.toggle("block_break", true);

	public static final Module SCAFFOLD = module("scaffold", Category.CHEATS).cheat().implemented();
	public static final BoolSetting SCAFFOLD_TOWER = SCAFFOLD.toggle("tower", true);
	public static final BoolSetting SCAFFOLD_SWITCH_BACK = SCAFFOLD.toggle("switch_back", true);
	public static final BoolSetting SCAFFOLD_SAFE_WALK = SCAFFOLD.toggle("safe_walk", true);

	public static final Module NO_FALL = module("no_fall", Category.CHEATS).cheat().implemented();
	public static final BoolSetting NO_FALL_MACE = NO_FALL.toggle("mace", true);

	// =====================================================================================================
	// General: the look of the menu and HUD, and how to reach the menu
	// =====================================================================================================

	public static final Module INTERFACE = module("interface", Category.GENERAL).settingsOnly();
	public static final HudPosition UNIFIED_POSITION = INTERFACE.hud(Anchor.TOP_LEFT, 0, 0);
	public static final ColorSetting INTERFACE_ACCENT = INTERFACE.color("accent", DEFAULT_ACCENT, false);
	public static final ChoiceSetting<HudStyle> INTERFACE_HUD_STYLE = INTERFACE.choice("hud_style", HudStyle.GLASS);
	public static final BoolSetting INTERFACE_HUD_BACKGROUND = INTERFACE.toggle("hud_background", true).hidden();
	public static final SliderSetting INTERFACE_HUD_OPACITY = INTERFACE.slider("hud_opacity", 0.60, 0.15, 1.0, 0.05, ValueFormat.PERCENT)
		.activeWhen(() -> !INTERFACE_HUD_STYLE.is(HudStyle.PLAIN));
	public static final SliderSetting INTERFACE_HUD_SCALE = INTERFACE.slider("hud_scale", 1.0, 0.5, 1.5, 0.05, ValueFormat.PERCENT);
	public static final SliderSetting INTERFACE_HUD_MARGIN = INTERFACE.slider("hud_margin", 6.0, 0.0, 24.0, 1.0, ValueFormat.INTEGER);
	public static final BoolSetting INTERFACE_HUD_SHADOW = INTERFACE.toggle("hud_shadow", true);
	public static final BoolSetting INTERFACE_HUD_AUTO_HIDE = INTERFACE.toggle("hud_auto_hide", true);
	public static final BoolSetting INTERFACE_TITLE_BUTTON = INTERFACE.toggle("title_button", true);
	public static final BoolSetting INTERFACE_PAUSE_BUTTON = INTERFACE.toggle("pause_button", true);
	public static final BoolSetting INTERFACE_ANIMATIONS = INTERFACE.toggle("animations", true);
	/** Hides cheat modules the player can't use here (no cheats, no server approval) instead of greying them out. */
	public static final BoolSetting INTERFACE_HIDE_LOCKED = INTERFACE.toggle("hide_locked", true);
	public static final BoolSetting INTERFACE_SERVER_COMPAT = INTERFACE.toggle("server_compat", false)
		.section("imtweakin.gui.section.server_compat");
	public static final SliderSetting INTERFACE_CLICK_DELAY = INTERFACE.slider("click_delay", 2.0, 1.0, 5.0, 1.0, ValueFormat.TICKS)
		.activeWhen(INTERFACE_SERVER_COMPAT::get);
	/** Set once the menu has been opened, so the first-run menu hint stops showing. */
	public static final BoolSetting INTERFACE_MENU_OPENED = INTERFACE.toggle("menu_opened", false).hidden();

	private Modules() {
	}

	private static boolean crosshairSolid() {
		return CROSSHAIR_COLOR_MODE.is(CrosshairColorMode.SOLID);
	}

	private static boolean crosshairOutline() {
		return crosshairSolid() && CROSSHAIR_OUTLINE.get();
	}

	private static boolean smartAutoTotem() {
		return AUTO_TOTEM.get() && AUTO_TOTEM_MODE.is(AutoTotemMode.SMART);
	}

	/** Forces this class to load so every module is registered. */
	public static void init() {
	}

	public static List<Module> all() {
		return Collections.unmodifiableList(ALL);
	}

	/** The modules of a category, sorted by name in the current language (not in the order they're declared here). */
	public static List<Module> in(final Category category) {
		return ALL.stream()
			.filter(module -> module.category() == category)
			.sorted(Comparator.comparing(module -> module.displayName().getString(), String.CASE_INSENSITIVE_ORDER))
			.toList();
	}
}
