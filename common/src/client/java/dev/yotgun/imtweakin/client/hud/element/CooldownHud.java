package dev.yotgun.imtweakin.client.hud.element;

import dev.yotgun.imtweakin.client.config.ChoiceSetting;
import dev.yotgun.imtweakin.client.config.Choices.CooldownStyle;
import dev.yotgun.imtweakin.client.config.Module;
import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.feature.CooldownDurations;
import dev.yotgun.imtweakin.client.hud.HudModule;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import dev.yotgun.imtweakin.client.gui.ui.Theme;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemCooldowns;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** #23 and #24: time left on the ender pearl or shield cooldown, as seconds or a bar. */
public final class CooldownHud extends HudModule {
	private static final int BAR_WIDTH = 32;

	private final Item item;
	/** Created on first use: item stacks can't be made while mods initialise. */
	private ItemStack icon = ItemStack.EMPTY;
	private final ChoiceSetting<CooldownStyle> style;
	private float progress;
	private Component text = Component.empty();

	private CooldownHud(final Module module, final Item item, final ChoiceSetting<CooldownStyle> style) {
		super(module);
		this.item = item;
		this.style = style;
	}

	public static CooldownHud pearl() {
		return new CooldownHud(Modules.PEARL_COOLDOWN, Items.ENDER_PEARL, Modules.PEARL_COOLDOWN_STYLE);
	}

	public static CooldownHud shield() {
		return new CooldownHud(Modules.SHIELD_COOLDOWN, Items.SHIELD, Modules.SHIELD_COOLDOWN_STYLE);
	}

	@Override
	protected boolean usesItems() {
		return true;
	}

	@Override
	protected boolean endsWithText() {
		return !this.style.is(CooldownStyle.BAR);
	}

	@Override
	protected boolean prepare(final boolean preview) {
		if (this.icon.isEmpty()) {
			this.icon = new ItemStack(this.item);
		}

		Player player = this.minecraft.player;
		ItemCooldowns cooldowns = player == null ? null : player.getCooldowns();
		this.progress = cooldowns == null ? 0.0F : cooldowns.getCooldownPercent(this.icon, this.partialTick());
		int duration = cooldowns == null ? 0 : CooldownDurations.of(cooldowns, cooldowns.getCooldownGroup(this.icon));
		if (this.progress <= 0.0F) {
			if (!preview) {
				return false;
			}

			this.progress = 0.6F;
			duration = 20;
		}

		this.text = duration > 0
			? Component.translatable("imtweakin.hud.seconds", value(String.format(Locale.ROOT, "%.1f", this.progress * duration / (this.minecraft.level == null ? 20F : this.minecraft.level.tickRateManager().tickrate()))))
			: value(Math.round(this.progress * 100.0F) + "%");
		this.width = 18 + (this.style.is(CooldownStyle.BAR) ? BAR_WIDTH : this.font().width(this.text));
		this.height = 16;
		return true;
	}

	@Override
	protected void draw(final GuiGraphicsExtractor graphics) {
		boolean right = this.align() == Align.RIGHT;
		// Right-aligned text comes first, so its trailing spacing column is dropped instead of the last one.
		int iconX = right ? this.width - (this.endsWithText() ? 17 : 16) : 0;
		int contentX = right ? 0 : 18;
		graphics.item(this.icon, iconX, 0);
		if (this.style.is(CooldownStyle.BAR)) {
			bar(graphics, contentX, 6, BAR_WIDTH, 4, this.progress, Theme.accent());
		} else {
			this.text(graphics, this.text, contentX, 4, LABEL);
		}
	}
}
