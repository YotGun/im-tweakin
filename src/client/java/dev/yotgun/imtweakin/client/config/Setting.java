package dev.yotgun.imtweakin.client.config;

import com.google.gson.JsonElement;
import java.util.List;
import java.util.function.BooleanSupplier;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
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
		String key = this.translationKey() + ".desc";
		return Language.getInstance().has(key) ? Tooltip.create(Component.translatable(key)) : null;
	}

	/** Greys the widget out unless {@code condition} is true (e.g. "Player Name" only for "Player Skin"). */
	@SuppressWarnings("unchecked")
	public final <S extends Setting> S activeWhen(final BooleanSupplier condition) {
		this.activeWhen = condition;
		return (S) this;
	}

	public final boolean isActive() {
		return this.activeWhen.getAsBoolean();
	}

	/** Restores the default value. Settings that mirror vanilla options do nothing here. */
	public abstract void reset();

	/** The value to save, or {@code null} if this setting is not stored in our config file. */
	public abstract @Nullable JsonElement toJson();

	public abstract void fromJson(JsonElement json);

	/** Creates the widgets for one row of an options list: one widget (half a row) or two (a full row). */
	public abstract List<AbstractWidget> createWidgets(Screen parent);
}
