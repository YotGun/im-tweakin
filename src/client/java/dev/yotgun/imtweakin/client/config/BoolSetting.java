package dev.yotgun.imtweakin.client.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

public final class BoolSetting extends Setting {
	private final boolean defaultValue;
	private boolean value;

	BoolSetting(final Module module, final String id, final boolean defaultValue) {
		super(module, id);
		this.defaultValue = defaultValue;
		this.value = defaultValue;
	}

	public boolean get() {
		return this.value;
	}

	public void set(final boolean value) {
		this.value = value;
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
		return new JsonPrimitive(this.value);
	}

	@Override
	public void fromJson(final JsonElement json) {
		if (json.isJsonPrimitive() && json.getAsJsonPrimitive().isBoolean()) {
			this.value = json.getAsBoolean();
		}
	}
}
