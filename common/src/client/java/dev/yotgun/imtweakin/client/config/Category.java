package dev.yotgun.imtweakin.client.config;

import java.util.List;
import java.util.Locale;
import net.minecraft.network.chat.Component;

/** The groups shown in the menu's sidebar, in display order. */
public enum Category {
	/** Combat visuals and HUD cards (merged from the old PvP Visuals and PvP HUD categories). */
	PVP,
	HUD,
	CAMERA,
	INVENTORY,
	SURVIVAL,
	AUTOMATION,
	/** Movement and building helpers that give an advantage (Flight, Xray, Scaffold, ...). */
	CHEATS,
	/** Waypoints. Like the other tools it has its own sidebar entry above Settings instead of a feature list. */
	WAYPOINTS,
	/** The Screenshots tool (module id {@code screenshot_manager}). */
	SCREENSHOTS,
	/** The Seed Map tool. */
	SEED_MAP,
	/** Settings of the mod itself (menu and HUD style). Shown on the Settings page, not as a feature category. */
	GENERAL;

	/** The feature categories, in sidebar order. */
	public static final List<Category> FEATURES = List.of(PVP, HUD, CAMERA, INVENTORY, SURVIVAL, AUTOMATION, CHEATS);

	/** The tools with their own sidebar entry, in sidebar order (top to bottom, above Settings). */
	public static final List<Category> TOOLS = List.of(WAYPOINTS, SCREENSHOTS, SEED_MAP);

	/** Whether this category is a single tool opened straight from the sidebar rather than a list of features. */
	public boolean isTool() {
		return TOOLS.contains(this);
	}

	public String id() {
		return this.name().toLowerCase(Locale.ROOT);
	}

	public Component displayName() {
		return Component.translatable("imtweakin.category." + this.id());
	}
}
