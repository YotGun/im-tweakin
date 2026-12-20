package dev.yotgun.imtweakin.client.hud.element;

import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.feature.CombatTracker;
import dev.yotgun.imtweakin.client.gui.ui.Theme;
import dev.yotgun.imtweakin.client.hud.HudModule;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/** #28: hits in a row without being hit back, and the distance of the last hit. Auto-hides outside combat when Auto-Hide is on. */
public final class ComboReachHud extends HudModule {
	private @Nullable Component combo;
	private @Nullable Component reach;

	public ComboReachHud() {
		super(Modules.COMBO_REACH);
	}

	@Override
	protected boolean stabilizeWidth() {
		return true;
	}

	@Override
	protected boolean prepare(final boolean preview) {
		if (!preview && Theme.hudAutoHide() && !CombatTracker.hasRecentHit()) {
			return false;
		}

		int comboVal = preview && !CombatTracker.hasRecentHit() ? 3 : CombatTracker.combo();
		double reachVal = preview && !CombatTracker.hasRecentHit() ? 2.84 : CombatTracker.reach();
		this.combo = Modules.COMBO_REACH_COMBO.get() ? Component.translatable("imtweakin.hud.combo", value(comboVal)) : null;
		this.reach = null;
		if (Modules.COMBO_REACH_REACH.get()) {
			String value = reachVal < 0.0 ? "-" : String.format(Locale.ROOT, "%.2f", reachVal);
			this.reach = Component.translatable("imtweakin.hud.reach", value(value));
		}

		int lines = (this.combo == null ? 0 : 1) + (this.reach == null ? 0 : 1);
		if (lines == 0) {
			return false;
		}

		this.width = Math.max(this.combo == null ? 0 : this.font().width(this.combo), this.reach == null ? 0 : this.font().width(this.reach));
		this.height = textHeight(lines);
		return true;
	}

	@Override
	protected void draw(final GuiGraphicsExtractor graphics) {
		int y = 0;
		if (this.combo != null) {
			this.line(graphics, this.combo, y, LABEL);
			y += LINE;
		}

		if (this.reach != null) {
			this.line(graphics, this.reach, y, LABEL);
		}
	}
}
