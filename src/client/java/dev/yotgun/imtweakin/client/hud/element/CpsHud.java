package dev.yotgun.imtweakin.client.hud.element;

import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.feature.CombatTracker;
import dev.yotgun.imtweakin.client.hud.HudModule;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/** #26: clicks per second over the last second. */
public final class CpsHud extends HudModule {
	private Component text = Component.empty();

	public CpsHud() {
		super(Modules.CPS);
	}

	@Override
	protected boolean prepare(final boolean preview) {
		this.text = Modules.CPS_RIGHT.get()
			? Component.translatable("imtweakin.hud.cps.both", CombatTracker.leftCps(), CombatTracker.rightCps())
			: Component.translatable("imtweakin.hud.cps", CombatTracker.leftCps());
		this.width = this.font().width(this.text);
		this.height = 9;
		return true;
	}

	@Override
	protected void draw(final GuiGraphicsExtractor graphics) {
		graphics.text(this.font(), this.text, 0, 0, WHITE, true);
	}
}
