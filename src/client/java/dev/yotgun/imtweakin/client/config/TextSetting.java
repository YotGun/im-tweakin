package dev.yotgun.imtweakin.client.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;

/** Free text such as a player name or a world seed. Takes a full row: label on the left, text box on the right. */
public final class TextSetting extends Setting {
	private final String defaultValue;
	private final int maxLength;
	private String value;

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

	@Override
	public void reset() {
		this.value = this.defaultValue;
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

	@Override
	public List<AbstractWidget> createWidgets(final Screen parent) {
		Font font = Minecraft.getInstance().font;
		StringWidget label = new StringWidget(150, 20, this.displayName(), font);
		label.setTooltip(this.tooltip());
		EditBox box = new EditBox(font, 0, 0, 150, 20, this.displayName());
		box.setMaxLength(this.maxLength);
		box.setValue(this.value);
		String hintKey = this.translationKey() + ".hint";
		if (Language.getInstance().has(hintKey)) {
			box.setHint(Component.translatable(hintKey));
		}

		box.setTooltip(this.tooltip());
		box.setResponder(this::set);
		return List.of(label, box);
	}
}
