package dev.yotgun.imtweakin.client.config;

import java.util.Locale;
import net.minecraft.network.chat.Component;

/** The groups shown on the main settings screen, in display order. */
public enum Category {
	PVP_VISUALS,
	PVP_HUD,
	HUD,
	CAMERA,
	INVENTORY,
	SURVIVAL,
	AUTOMATION;

	public String id() {
		return this.name().toLowerCase(Locale.ROOT);
	}

	public Component displayName() {
		return Component.translatable("imtweakin.category." + this.id());
	}
}
