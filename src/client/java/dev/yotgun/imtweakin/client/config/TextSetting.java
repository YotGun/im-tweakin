package dev.yotgun.imtweakin.client.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/** Free text such as a player name or a world seed. */
public final class TextSetting extends Setting {
	private final String defaultValue;
	private final int maxLength;
	private String value;
	private @Nullable Supplier<List<String>> options;
	private Function<String, Component> optionName = Component::literal;
	private boolean multi;

	TextSetting(final Module module, final String id, final String defaultValue, final int maxLength) {
		super(module, id);
		this.defaultValue = defaultValue;
		this.maxLength = maxLength;
		this.value = defaultValue;
	}

	public String get() {
		return this.value;
	}

	public void set(final String value) {
		this.value = value.length() > this.maxLength ? value.substring(0, this.maxLength) : value;
	}

	/** Makes this a pick-from-a-list setting instead of free typing, so nothing can be misspelled. */
	TextSetting options(final Supplier<List<String>> values, final Function<String, Component> names) {
		this.options = values;
		this.optionName = names;
		return this;
	}

	/**
	 * Makes this a pick-several-from-a-list setting. The picked values are saved as one comma separated string,
	 * read back with {@link #picked()}.
	 */
	TextSetting multiOptions(final Supplier<List<String>> values, final Function<String, Component> names) {
		this.multi = true;
		return this.options(values, names);
	}

	/** Whether several values can be picked (see {@link #multiOptions}). */
	public boolean multi() {
		return this.multi;
	}

	/** The picked values of a {@link #multi()} setting, in the order they were picked. */
	public List<String> picked() {
		List<String> picked = new ArrayList<>();
		for (String part : this.value.split(",")) {
			String trimmed = part.trim();
			if (!trimmed.isEmpty() && !picked.contains(trimmed)) {
				picked.add(trimmed);
			}
		}

		return picked;
	}

	/** Picks {@code option} if it isn't picked yet, otherwise unpicks it. */
	public void toggle(final String option) {
		List<String> picked = this.picked();
		if (!picked.remove(option)) {
			picked.add(option);
		}

		this.set(String.join(", ", picked));
	}

	/** The values to pick from, or {@code null} for a free text box. */
	public @Nullable List<String> options() {
		return this.options == null ? null : this.options.get();
	}

	public Component optionName(final String value) {
		return this.optionName.apply(value);
	}

	public int maxLength() {
		return this.maxLength;
	}

	/** Grey example text shown while the box is empty ({@code ...hint} in the lang file), or {@code null}. */
	public @Nullable Component hint() {
		String key = this.translationKey() + ".hint";
		return Language.getInstance().has(key) ? Component.translatable(key) : null;
	}

	@Override
	public void reset() {
		this.value = this.defaultValue;
	}

	@Override
	public boolean isDefault() {
		return this.value.equals(this.defaultValue);
	}

	@Override
	public JsonElement toJson() {
		return new JsonPrimitive(this.value);
	}

	@Override
	public void fromJson(final JsonElement json) {
		if (json.isJsonPrimitive()) {
			this.set(json.getAsString());
		}
	}
}
