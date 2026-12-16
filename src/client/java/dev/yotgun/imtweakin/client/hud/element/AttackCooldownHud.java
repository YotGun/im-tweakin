package dev.yotgun.imtweakin.client.hud.element;

import dev.yotgun.imtweakin.client.config.Choices.CooldownStyle;
import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.hud.HudModule;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

/** #25: how charged the next attack is. Only shown while charging, like vanilla's attack indicator. */
public final class AttackCooldownHud extends HudModule {
	private static final int BAR_WIDTH = 40;

	private float strength;
	private Component text = Component.empty();

	public AttackCooldownHud() {
		super(Modules.ATTACK_COOLDOWN);
	}

	@Override
	protected boolean prepare(final boolean preview) {
		Player player = this.minecraft.player;
		this.strength = player == null ? 1.0F : player.getAttackStrengthScale(0.0F);
		if (this.strength >= 1.0F) {
			if (!preview) {
				return false;
			}

			this.strength = 0.6F;
		}

		if (Modules.ATTACK_COOLDOWN_STYLE.is(CooldownStyle.BAR)) {
			this.width = BAR_WIDTH;
			this.height = 4;
		} else {
			this.text = Component.literal(Math.round(this.strength * 100.0F) + "%");
			this.width = this.font().width(this.text);
			this.height = 9;
		}

		return true;
	}

	@Override
	protected void draw(final GuiGraphicsExtractor graphics) {
		int color = Modules.ATTACK_COOLDOWN_COLOR.get() | 0xFF000000;
		if (Modules.ATTACK_COOLDOWN_STYLE.is(CooldownStyle.BAR)) {
			bar(graphics, 0, 0, BAR_WIDTH, 4, this.strength, color);
		} else {
			graphics.text(this.font(), this.text, 0, 0, color, true);
		}
	}
}
