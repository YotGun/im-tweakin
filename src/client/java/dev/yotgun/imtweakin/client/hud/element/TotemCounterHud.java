package dev.yotgun.imtweakin.client.hud.element;

import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.hud.HudModule;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** #22: how many totems of undying you carry, drawn like a stack in the hotbar. Part of Better Totem. */
public final class TotemCounterHud extends HudModule {
	/** Created on first use: item stacks can't be made while mods initialise. */
	private ItemStack totem = ItemStack.EMPTY;
	private int count;

	public TotemCounterHud() {
		super(Modules.BETTER_TOTEM);
	}

	@Override
	public boolean shown() {
		return Modules.BETTER_TOTEM.enabled() && Modules.TOTEM_COUNTER.get();
	}

	@Override
	public void setShown(final boolean shown) {
		if (shown) {
			Modules.BETTER_TOTEM.setEnabled(true);
		}

		Modules.TOTEM_COUNTER.set(shown);
	}

	@Override
	public Component name() {
		return Component.translatable("imtweakin.hud.totem_counter");
	}

	@Override
	protected boolean usesItems() {
		return true;
	}

	@Override
	protected boolean prepare(final boolean preview) {
		if (this.totem.isEmpty()) {
			this.totem = new ItemStack(Items.TOTEM_OF_UNDYING);
		}

		Player player = this.minecraft.player;
		this.count = player == null ? 0 : player.getInventory().countItem(Items.TOTEM_OF_UNDYING);
		if (this.count == 0 && !preview && !Modules.TOTEM_COUNTER_SHOW_EMPTY.get()) {
			return false;
		}

		if (this.count == 0 && preview && player == null) {
			this.count = 2;
		}

		this.width = 16;
		this.height = 16;
		return true;
	}

	@Override
	protected void draw(final GuiGraphicsExtractor graphics) {
		graphics.item(this.totem, 0, 0);
		String text = this.count == 0 ? ChatFormatting.RED + "0" : Integer.toString(this.count);
		graphics.itemDecorations(this.font(), this.totem, 0, 0, text);
	}
}
