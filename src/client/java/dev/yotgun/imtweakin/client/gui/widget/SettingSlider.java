package dev.yotgun.imtweakin.client.gui.widget;

import dev.yotgun.imtweakin.client.config.SliderSetting;
import net.minecraft.client.gui.components.AbstractSliderButton;

/** Vanilla slider bound to a {@link SliderSetting}. Looks and sounds exactly like the game's own sliders. */
public final class SettingSlider extends AbstractSliderButton {
	private final SliderSetting setting;

	public SettingSlider(final SliderSetting setting, final int width) {
		super(0, 0, width, 20, setting.label(), setting.toSlider());
		this.setting = setting;
		this.setTooltip(setting.tooltip());
	}

	@Override
	protected void updateMessage() {
		this.setMessage(this.setting.label());
	}

	@Override
	protected void applyValue() {
		this.setting.setFromSlider(this.value);
	}
}
