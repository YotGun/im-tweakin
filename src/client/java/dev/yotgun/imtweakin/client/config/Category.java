package dev.yotgun.imtweakin.client.config;

import java.util.List;
import java.util.Locale;
import net.minecraft.network.chat.Component;

/** The groups shown in the menu's sidebar, in display order. */
public enum Category {
	PVP_VISUALS,
	PVP_HUD,
	HUD,
	CAMERA,
	INVENTORY,
	SURVIVAL,
	AUTOMATION,
	/** Settings of the mod itself (menu and HUD style). Shown on the General page, not as a feature category. */
	GENERAL;

	/** The feature categories, in sidebar order. */
	public static final List<Category> FEATURES = List.of(PVP_VISUALS, PVP_HUD, HUD, CAMERA, INVENTORY, SURVIVAL, AUTOMATION);

	public String id() {
		return this.name().toLowerCase(Locale.ROOT);
	}

	public Component displayName() {
		return Component.translatable("imtweakin.category." + this.id());
	}
}
