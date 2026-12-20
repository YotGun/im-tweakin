package dev.yotgun.imtweakin.client.hud.element;

import dev.yotgun.imtweakin.client.config.Choices.ClickerMode;
import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.feature.Autoclicker;
import dev.yotgun.imtweakin.client.hud.HudModule;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/** Autoclicker: a small reminder on screen while it is clicking for you. */
public final class AutoclickerHud extends HudModule {
	private Component text = Component.empty();

	public AutoclickerHud() {
		super(Modules.AUTOCLICKER);
	}

	@Override
	public boolean shown() {
		return Modules.AUTOCLICKER_STATUS.get();
	}

	@Override
	public void setShown(boolean shown) {
		Modules.AUTOCLICKER_STATUS.set(shown);
	}

	@Override
	protected boolean prepare(final boolean preview) {
		if (!preview && (!Modules.AUTOCLICKER.enabled() || !Autoclicker.active())) {
			return false;
		}

		Component mode = Modules.AUTOCLICKER_MODE.is(ClickerMode.FIXED_CPS)
			? Component.translatable("imtweakin.hud.autoclicker.cps", (int) Math.round(Modules.AUTOCLICKER_CPS.get()))
			: Component.translatable("imtweakin.choice.when_ready");
		this.text = Component.translatable("imtweakin.hud.autoclicker", value(mode));
		this.width = this.font().width(this.text);
		this.height = textHeight(1);
		return true;
	}

	@Override
	protected void draw(final GuiGraphicsExtractor graphics) {
		this.line(graphics, this.text, 0, LABEL);
	}
}
