package dev.yotgun.imtweakin.client.hud.element;

import dev.yotgun.imtweakin.client.config.Choices.CooldownStyle;
import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.gui.ui.Anim;
import dev.yotgun.imtweakin.client.gui.ui.Draw;
import dev.yotgun.imtweakin.client.gui.ui.Theme;
import dev.yotgun.imtweakin.client.hud.HudModule;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

/**
 * #25: how charged the next attack is. In Bar mode renders as a clean borderless slim bar beneath the crosshair
 * (no obstructing grey box), fading smoothly out once fully charged.
 */
public final class AttackCooldownHud extends HudModule {
	private static final int BAR_WIDTH = 36;
	private static final int BAR_HEIGHT = 3;

	private final Anim fade = new Anim(18.0F, 0.0F);
	private float strength;
	private float alpha = 1.0F;
	private Component text = Component.empty();

	public AttackCooldownHud() {
		super(Modules.ATTACK_COOLDOWN);
	}

	@Override
	protected boolean wantsBackground() {
		return !Modules.ATTACK_COOLDOWN_STYLE.is(CooldownStyle.BAR);
	}

	@Override
	protected boolean endsWithText() {
		return !Modules.ATTACK_COOLDOWN_STYLE.is(CooldownStyle.BAR);
	}

	@Override
	protected boolean prepare(final boolean preview) {
		Player player = this.minecraft.player;
		float raw = player == null ? 1.0F : player.getAttackStrengthScale(this.partialTick());
		boolean charging = raw < 1.0F;
		if (preview) {
			this.strength = 0.65F;
			this.alpha = 1.0F;
		} else {
			this.fade.target(charging ? 1.0F : 0.0F);
			this.alpha = this.fade.get();
			if (!charging && this.alpha <= 0.02F) {
				return false;
			}
			this.strength = charging ? raw : 1.0F;
		}

		if (Modules.ATTACK_COOLDOWN_STYLE.is(CooldownStyle.BAR)) {
			this.width = BAR_WIDTH;
			this.height = BAR_HEIGHT;
		} else {
			this.text = Component.literal(Math.round(this.strength * 100.0F) + "%");
			this.width = this.font().width(this.text);
			this.height = textHeight(1);
		}

		return true;
	}

	@Override
	protected float chipAlpha() {
		return this.alpha;
	}

	@Override
	protected void draw(final GuiGraphicsExtractor graphics) {
		int color = Theme.fade(Modules.ATTACK_COOLDOWN_COLOR.get() | 0xFF000000, this.alpha);
		if (Modules.ATTACK_COOLDOWN_STYLE.is(CooldownStyle.BAR)) {
			Draw.round(graphics, 0, 0, BAR_WIDTH, BAR_HEIGHT, Theme.fade(0xAA0A0C0F, this.alpha), 1);
			int filled = Math.round(BAR_WIDTH * Math.clamp(this.strength, 0.0F, 1.0F));
			if (filled > 0) {
				Draw.round(graphics, 0, 0, Math.max(filled, 2), BAR_HEIGHT, color, 1);
			}
		} else {
			this.text(graphics, this.text, 0, 0, color);
		}
	}
}
