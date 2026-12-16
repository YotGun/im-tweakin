package dev.yotgun.imtweakin.client.gui;

import dev.yotgun.imtweakin.client.config.ColorSetting;
import dev.yotgun.imtweakin.client.gui.widget.ChannelSlider;
import dev.yotgun.imtweakin.client.gui.widget.ColorPreview;
import dev.yotgun.imtweakin.client.gui.widget.PaletteRow;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/**
 * Picks a color for a {@link ColorSetting}: a live preview, a hex box, the 16 dye colors as presets and
 * red/green/blue (and opacity) sliders. Changes only apply when pressing Done; Cancel or Esc discards them.
 */
public final class ColorPickerScreen extends TweakScreen {
	/** Minecraft's dye colors, in the same order as the creative inventory. Names come from vanilla's lang file. */
	private static final List<PaletteRow.Preset> PRESETS = List.of(
		preset(0xF9FFFE, "white"), preset(0x9D9D97, "light_gray"), preset(0x474F52, "gray"), preset(0x1D1D21, "black"),
		preset(0x835432, "brown"), preset(0xB02E26, "red"), preset(0xF9801D, "orange"), preset(0xFED83D, "yellow"),
		preset(0x80C71F, "lime"), preset(0x5E7C16, "green"), preset(0x169C9C, "cyan"), preset(0x3AB3DA, "light_blue"),
		preset(0x3C44AA, "blue"), preset(0x8932B8, "purple"), preset(0xC74EBD, "magenta"), preset(0xF38BAA, "pink")
	);

	private final ColorSetting setting;
	private int color;
	private boolean syncing;
	private @Nullable EditBox hexBox;
	private final List<ChannelSlider> sliders = new ArrayList<>();

	public ColorPickerScreen(final Screen lastScreen, final ColorSetting setting) {
		super(lastScreen, setting.displayName());
		this.setting = setting;
		this.color = setting.get();
	}

	private static PaletteRow.Preset preset(final int rgb, final String dye) {
		return new PaletteRow.Preset(rgb, Component.translatable("color.minecraft." + dye));
	}

	@Override
	protected void addOptions() {
		this.sliders.clear();
		this.hexBox = new EditBox(this.font, 0, 0, 150, 20, Component.translatable("imtweakin.gui.color.hex"));
		this.hexBox.setMaxLength(9);
		this.hexBox.setValue(ColorSetting.toHex(this.color, this.setting.hasAlpha()));
		this.hexBox.setResponder(this::onHexTyped);
		this.list.addSmall(this.track(new ColorPreview(() -> this.color)), this.track(this.hexBox));

		this.list.addHeader(Component.translatable("imtweakin.gui.color.presets"));
		this.list.addBig(this.track(new PaletteRow(PRESETS.subList(0, 8), this::onPresetPicked)));
		this.list.addBig(this.track(new PaletteRow(PRESETS.subList(8, 16), this::onPresetPicked)));

		this.list.addHeader(Component.translatable("imtweakin.gui.color.custom"));
		ChannelSlider red = this.channelSlider("red", 16, false);
		ChannelSlider green = this.channelSlider("green", 8, false);
		ChannelSlider blue = this.channelSlider("blue", 0, false);
		ChannelSlider alpha = this.setting.hasAlpha() ? this.channelSlider("opacity", 24, true) : null;
		this.list.addSmall(red, green);
		this.list.addSmall(blue, alpha);
	}

	private ChannelSlider channelSlider(final String name, final int shift, final boolean asPercent) {
		ChannelSlider slider = new ChannelSlider(Component.translatable("imtweakin.gui.color." + name), (this.color >>> shift) & 0xFF, asPercent, value -> {
			this.color = (this.color & ~(0xFF << shift)) | (value << shift);
			this.syncWidgets(true);
		});
		this.sliders.add(slider);
		return this.track(slider);
	}

	private void onPresetPicked(final int rgb) {
		this.color = (this.color & 0xFF000000) | rgb;
		this.syncWidgets(true);
	}

	private void onHexTyped(final String text) {
		if (this.syncing) {
			return;
		}

		Integer parsed = ColorSetting.parseHex(text, this.setting.hasAlpha() ? this.color >>> 24 : 0xFF);
		if (parsed != null) {
			this.color = this.setting.hasAlpha() ? parsed : parsed | 0xFF000000;
			this.syncWidgets(false);
		}
	}

	/** Updates the sliders (and optionally the hex box) to show {@link #color}, without feedback loops. */
	private void syncWidgets(final boolean updateHex) {
		this.syncing = true;
		int[] shifts = {16, 8, 0, 24};
		for (int i = 0; i < this.sliders.size(); i++) {
			this.sliders.get(i).setChannel((this.color >>> shifts[i]) & 0xFF);
		}

		if (updateHex && this.hexBox != null) {
			this.hexBox.setValue(ColorSetting.toHex(this.color, this.setting.hasAlpha()));
		}

		this.syncing = false;
	}

	@Override
	protected void addFooter() {
		LinearLayout footer = this.layout.addToFooter(LinearLayout.horizontal().spacing(8));
		footer.addChild(Button.builder(Component.translatable("imtweakin.gui.color.default"), button -> {
			this.color = this.setting.defaultValue();
			this.syncWidgets(true);
		}).width(98).build());
		footer.addChild(Button.builder(CommonComponents.GUI_CANCEL, button -> this.onClose()).width(98).build());
		footer.addChild(Button.builder(CommonComponents.GUI_DONE, button -> {
			this.setting.set(this.color);
			this.onClose();
		}).width(98).build());
	}
}
