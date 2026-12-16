package dev.yotgun.imtweakin.client.gui.widget;

import java.util.function.IntConsumer;
import net.minecraft.client.Options;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.network.chat.Component;

/** A 0–255 slider for one channel (red, green, blue or alpha) of the color picker. */
public final class ChannelSlider extends AbstractSliderButton {
	private final Component caption;
	private final boolean asPercent;
	private final IntConsumer onChange;

	public ChannelSlider(final Component caption, final int initial, final boolean asPercent, final IntConsumer onChange) {
		super(0, 0, 150, 20, Component.empty(), initial / 255.0);
		this.caption = caption;
		this.asPercent = asPercent;
		this.onChange = onChange;
		this.updateMessage();
	}

	public int channel() {
		return (int) Math.round(this.value * 255.0);
	}

	/** Moves the handle without firing the change callback (used when the color changes elsewhere). */
	public void setChannel(final int channel) {
		this.value = channel / 255.0;
		this.updateMessage();
	}

	@Override
	protected void updateMessage() {
		this.setMessage(
			this.asPercent
				? Component.translatable("options.percent_value", this.caption, (int) Math.round(this.value * 100.0))
				: Options.genericValueLabel(this.caption, this.channel())
		);
	}

	@Override
	protected void applyValue() {
		this.onChange.accept(this.channel());
	}
}
