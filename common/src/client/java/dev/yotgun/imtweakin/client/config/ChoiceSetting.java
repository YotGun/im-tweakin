package dev.yotgun.imtweakin.client.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import java.util.List;
import java.util.Locale;
import net.minecraft.network.chat.Component;

/**
 * One value out of an enum, shown as a segmented control or a cycle button. Value names come from
 * {@code imtweakin.choice.<value name in lower case>}.
 */
public final class ChoiceSetting<E extends Enum<E>> extends Setting {
	private final E defaultValue;
	private final List<E> values;
	private E value;

	ChoiceSetting(final Module module, final String id, final E defaultValue) {
		super(module, id);
		this.defaultValue = defaultValue;
		this.values = List.of(defaultValue.getDeclaringClass().getEnumConstants());
		this.value = defaultValue;
	}

	public E get() {
		return this.value;
	}

	public boolean is(final E value) {
		return this.value == value;
	}

	public void set(final E value) {
		this.value = value;
	}

	/** Every possible value, in declaration order. */
	public List<E> values() {
		return this.values;
	}

	public static Component valueName(final Enum<?> value) {
		return Component.translatable("imtweakin.choice." + value.name().toLowerCase(Locale.ROOT));
	}

	@Override
	public void reset() {
		this.value = this.defaultValue;
	}

	@Override
	public boolean isDefault() {
		return this.value == this.defaultValue;
	}

	@Override
	public JsonElement toJson() {
		return new JsonPrimitive(this.value.name().toLowerCase(Locale.ROOT));
	}

	@Override
	public void fromJson(final JsonElement json) {
		if (json.isJsonPrimitive()) {
			String name = json.getAsString().toUpperCase(Locale.ROOT);
			for (E candidate : this.values) {
				if (candidate.name().equals(name)) {
					this.value = candidate;
					return;
				}
			}
		}
	}
}
