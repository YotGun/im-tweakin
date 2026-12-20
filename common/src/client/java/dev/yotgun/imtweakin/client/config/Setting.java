package dev.yotgun.imtweakin.client.config;

import com.google.gson.JsonElement;
import java.util.function.BooleanSupplier;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/**
 * One configurable value that belongs to a {@link Module}.
 *
 * <p>Names and tooltips come from the lang file ({@code imtweakin.setting.<module>.<setting>} and
 * {@code ...desc}), so resource packs can rename or translate everything.
 */
public abstract class Setting {
	private final Module module;
	private final String id;
	private BooleanSupplier activeWhen = () -> true;
	private boolean hidden;
	private @Nullable String section;

	protected Setting(final Module module, final String id) {
		this.module = module;
		this.id = id;
	}

	public final Module module() {
		return this.module;
	}

	public final String id() {
		return this.id;
	}

	public String translationKey() {
		return "imtweakin.setting." + this.module.id() + "." + this.id;
	}

	public Component displayName() {
		return Component.translatable(this.translationKey());
	}

	public @Nullable Tooltip tooltip() {
		Component description = this.description();
		return description == null ? null : Tooltip.create(description);
	}

	/** The longer explanation from {@code ...desc}, shown when hovering the setting, or {@code null}. */
	public @Nullable Component description() {
		String key = this.translationKey() + ".desc";
		return Language.getInstance().has(key) ? Component.translatable(key) : null;
	}

	/** Stored in the config but never shown in the menu (e.g. whether the menu has been opened before). */
	@SuppressWarnings("unchecked")
	final <S extends Setting> S hidden() {
		this.hidden = true;
		return (S) this;
	}

	public final boolean isHidden() {
		return this.hidden;
	}

	/** Greys the widget out unless {@code condition} is true (e.g. "Player Name" only for "Player Skin"). */
	@SuppressWarnings("unchecked")
	public final <S extends Setting> S activeWhen(final BooleanSupplier condition) {
		this.activeWhen = condition;
		return (S) this;
	}

	/** Starts a new titled group of settings on the module's page, e.g. "Main Hand" and "Offhand". */
	@SuppressWarnings("unchecked")
	final <S extends Setting> S section(final String key) {
		this.section = key;
		return (S) this;
	}

	/** The translation key of the group this setting starts, or {@code null} if it continues the previous one. */
	public final @Nullable String section() {
		return this.section;
	}

	public final boolean isActive() {
		return this.activeWhen.getAsBoolean();
	}

	/** Restores the default value. Settings that mirror vanilla options do nothing here. */
	public abstract void reset();

	/** Whether the value is the default, so the menu only offers "reset" for changed settings. */
	public boolean isDefault() {
		return true;
	}

	/** The value to save, or {@code null} if this setting is not stored in our config file. */
	public abstract @Nullable JsonElement toJson();

	public abstract void fromJson(JsonElement json);
}
