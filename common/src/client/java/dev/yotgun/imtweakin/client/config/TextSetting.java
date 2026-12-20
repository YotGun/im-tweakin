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
	private List<String> selection;
	private java.util.Set<String> membership;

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
		if (this.multi && value.length() > this.maxLength) {
			return;
		}
		int end = Math.min(value.length(), this.maxLength);
		if (end < value.length() && end > 0 && Character.isHighSurrogate(value.charAt(end - 1))) {
			end--;
		}
		this.value = value.substring(0, end);
		this.selection = null;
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
		if (selection == null) {
			var unique = new java.util.LinkedHashSet<String>();
			for (String part : value.split(",")) {
				if (!part.isBlank()) {
					unique.add(part.trim());
				}
			}
			selection = List.copyOf(unique);
			membership = java.util.Set.copyOf(unique);
		}
		return selection;
	}

	public boolean contains(String option) {
		picked();
		return membership.contains(option);
	}

	public void toggle(final String option) {
		List<String> picked = new ArrayList<>(this.picked());
		if (!picked.remove(option)) {
			picked.add(option);
		}
		String next = String.join(", ", picked);
		if (next.length() > maxLength) {
			Component message = Component.translatable("imtweakin.selection.full", maxLength);
			dev.yotgun.imtweakin.client.gui.ui.TweakinToast.show(this, message, null, 3000L);
			net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
			if (mc.player != null) {
				mc.gui.hud.setOverlayMessage(message, false);
			}
			return;
		}
		this.set(next);
	}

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
		this.set(this.defaultValue);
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
