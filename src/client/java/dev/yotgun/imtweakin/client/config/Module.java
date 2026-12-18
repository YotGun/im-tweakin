package dev.yotgun.imtweakin.client.config;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import net.minecraft.ChatFormatting;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.jspecify.annotations.Nullable;

/**
 * One feature of the mod, e.g. "Low Fire". Every module has an on/off toggle (off = vanilla behaviour) and
 * any number of settings. Modules are declared in {@link Modules}.
 *
 * <p>A "vanilla-only" module has no toggle of its own: it just shows options that already exist in
 * Minecraft (e.g. Toggle Sprint), so the vanilla preset never touches it.
 */
public final class Module {
	private final String id;
	private final Category category;
	private final List<Setting> settings = new ArrayList<>();
	private boolean enabled;
	private boolean pvp;
	private boolean implemented;
	private boolean vanillaOnly;
	private @Nullable HudPosition hudPosition;
	private List<String> keyNames = List.of();

	Module(final String id, final Category category) {
		this.id = id;
		this.category = category;
	}

	// ---- Declaration helpers (used by Modules) ----

	/** Marks this module as part of the PvP preset. */
	Module pvp() {
		this.pvp = true;
		return this;
	}

	/** Marks the feature as working. Until then the menu shows "Not implemented yet". */
	Module implemented() {
		this.implemented = true;
		return this;
	}

	/** This module only shows vanilla options and has no toggle of its own. */
	Module vanillaOnly() {
		this.vanillaOnly = true;
		this.implemented = true;
		return this;
	}

	/** This module only holds settings (e.g. the menu and HUD style) and has no toggle of its own. */
	Module settingsOnly() {
		return this.vanillaOnly();
	}

	/**
	 * The key binds shown on this module's page. A description can name them with {@code %s} (in this order) and
	 * always shows whatever key they are bound to right now.
	 */
	Module keys(final String... names) {
		this.keyNames = List.of(names);
		return this;
	}

	BoolSetting toggle(final String id, final boolean defaultValue) {
		return this.add(new BoolSetting(this, id, defaultValue));
	}

	SliderSetting slider(final String id, final double defaultValue, final double min, final double max, final double step, final ValueFormat format) {
		return this.add(new SliderSetting(this, id, defaultValue, min, max, step, format));
	}

	/** A 0–100% slider. */
	SliderSetting percent(final String id, final double defaultValue) {
		return this.slider(id, defaultValue, 0.0, 1.0, 0.01, ValueFormat.PERCENT);
	}

	<E extends Enum<E>> ChoiceSetting<E> choice(final String id, final E defaultValue) {
		return this.add(new ChoiceSetting<>(this, id, defaultValue));
	}

	ColorSetting color(final String id, final int defaultArgb, final boolean hasAlpha) {
		return this.add(new ColorSetting(this, id, defaultArgb, hasAlpha));
	}

	TextSetting text(final String id, final String defaultValue, final int maxLength) {
		return this.add(new TextSetting(this, id, defaultValue, maxLength));
	}

	VanillaOptionSetting vanilla(final String id, final Function<Options, OptionInstance<?>> option) {
		return this.add(new VanillaOptionSetting(this, id, option));
	}

	VanillaToggleSetting vanillaToggle(final String id, final BooleanSupplier getter, final VanillaToggleSetting.BooleanConsumer setter) {
		return this.add(new VanillaToggleSetting(this, id, getter, setter));
	}

	/** Makes this a HUD module with a 9-point anchor and pixel offset (see {@link HudPosition}). */
	HudPosition hud(final HudPosition.Anchor anchor, final int offsetX, final int offsetY) {
		return this.hud(anchor, offsetX, offsetY, 1.0);
	}

	HudPosition hud(final HudPosition.Anchor anchor, final int offsetX, final int offsetY, final double defaultScale) {
		HudPosition position = this.add(new HudPosition(this, anchor, offsetX, offsetY, defaultScale));
		this.hudPosition = position;
		return position;
	}

	private <S extends Setting> S add(final S setting) {
		this.settings.add(setting);
		return setting;
	}

	// ---- Runtime API ----

	public String id() {
		return this.id;
	}

	public Category category() {
		return this.category;
	}

	/** Whether the feature is turned on. Cheap enough to call every frame. */
	public boolean enabled() {
		return this.enabled;
	}

	public void setEnabled(final boolean enabled) {
		this.enabled = enabled;
	}

	public boolean isPvp() {
		return this.pvp;
	}

	public boolean isImplemented() {
		return this.implemented;
	}

	/** The on-screen position if this is a HUD module, otherwise {@code null}. */
	public @Nullable HudPosition hudPosition() {
		return this.hudPosition;
	}

	public boolean hasToggle() {
		return !this.vanillaOnly;
	}

	public List<String> keyNames() {
		return this.keyNames;
	}

	public List<Setting> settings() {
		return Collections.unmodifiableList(this.settings);
	}

	/** Turns the module off and puts every setting back to its default. */
	public void reset() {
		this.enabled = false;
		this.settings.forEach(Setting::reset);
	}

	public String translationKey() {
		return "imtweakin.module." + this.id;
	}

	public Component displayName() {
		return Component.translatable(this.translationKey());
	}

	/** The one-sentence explanation from {@code ...desc}, or {@code null}. */
	public @Nullable Component description() {
		String key = this.translationKey() + ".desc";
		return Language.getInstance().has(key) ? Component.translatable(key, this.keyArgs()) : null;
	}

	/** The bound keys as text that follows the player's binds, for the {@code %s} in descriptions. */
	private Object[] keyArgs() {
		return this.keyNames.stream().map(Component::keybind).toArray();
	}

	public @Nullable Tooltip tooltip() {
		String key = this.translationKey() + ".desc";
		MutableComponent text = Component.empty();
		if (Language.getInstance().has(key)) {
			text.append(Component.translatable(key, this.keyArgs()));
		}

		if (!this.implemented) {
			if (!text.getSiblings().isEmpty()) {
				text.append("\n\n");
			}

			text.append(Component.translatable("imtweakin.gui.not_implemented").withStyle(ChatFormatting.GRAY));
		}

		return text.getSiblings().isEmpty() ? null : Tooltip.create(text);
	}
}
