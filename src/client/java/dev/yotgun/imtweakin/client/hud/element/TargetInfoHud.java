package dev.yotgun.imtweakin.client.hud.element;

import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.feature.CombatTracker;
import dev.yotgun.imtweakin.client.feature.HealthIndicators;
import dev.yotgun.imtweakin.client.hud.HudModule;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * #29: the entity you last hit: face (for players), name, health and gear, on the same chip as every other
 * HUD element. Health is a bar that turns from green to yellow to red, with the exact number next to the name.
 */
public final class TargetInfoHud extends HudModule {
	private static final EquipmentSlot[] GEAR = {
		EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND
	};
	private static final int FACE = 16;
	private static final int MIN_BAR = 80;
	private static final int BAR_Y = 12;
	private static final int BAR_HEIGHT = 4;

	private @Nullable LivingEntity target;
	private Component name = Component.empty();
	private Component healthText = Component.empty();
	private float healthFraction;
	private final List<ItemStack> gear = new ArrayList<>();
	private int textX;

	public TargetInfoHud() {
		super(Modules.TARGET_INFO);
	}

	@Override
	protected boolean prepare(final boolean preview) {
		this.target = CombatTracker.target((int) (Modules.TARGET_INFO_TIMEOUT.get() * 20.0));
		if (this.target != null && this.target.isDeadOrDying()) {
			this.target = null;
		}

		if (this.target == null && preview) {
			this.target = this.minecraft.player;
		}

		this.gear.clear();
		float health;
		float maxHealth;
		if (this.target != null) {
			this.name = this.target.getDisplayName();
			health = this.target.getHealth();
			maxHealth = Math.max(1.0F, this.target.getMaxHealth());
			if (Modules.TARGET_INFO_ARMOR.get()) {
				for (EquipmentSlot slot : GEAR) {
					ItemStack stack = this.target.getItemBySlot(slot);
					if (!stack.isEmpty()) {
						this.gear.add(stack);
					}
				}
			}
		} else if (preview) {
			// The editor was opened from the title screen, so there is no world to take a sample from.
			this.name = Component.literal("Steve");
			health = 14.0F;
			maxHealth = 20.0F;
		} else {
			return false;
		}

		this.healthFraction = Math.clamp(health / maxHealth, 0.0F, 1.0F);
		this.healthText = Component.translatable("imtweakin.hud.target.health",
			value(HealthIndicators.number(health), healthColor(this.healthFraction)), HealthIndicators.number(maxHealth));
		this.textX = this.target instanceof AbstractClientPlayer ? FACE + 5 : 0;
		int top = Math.max(this.font().width(this.name) + 8 + this.font().width(this.healthText), MIN_BAR);
		this.width = Math.max(this.textX + top, this.gear.size() * 17 - 1);
		this.height = FACE + (this.gear.isEmpty() ? 0 : 3 + 16);
		return true;
	}

	/** Green while healthy, yellow when hurt, red when nearly dead: the colours the rest of the HUD uses. */
	private static int healthColor(final float fraction) {
		return fraction > 0.5F ? GOOD : fraction > 0.25F ? WARNING : DANGER;
	}

	@Override
	protected void draw(final GuiGraphicsExtractor graphics) {
		if (this.target instanceof AbstractClientPlayer player) {
			PlayerFaceExtractor.extractRenderState(graphics, player.getSkin(), 0, 0, FACE);
		}

		this.text(graphics, this.name, this.textX, 1, VALUE);
		this.text(graphics, this.healthText, this.width - this.font().width(this.healthText), 1, LABEL);
		bar(graphics, this.textX, BAR_Y, this.width - this.textX, BAR_HEIGHT, this.healthFraction, healthColor(this.healthFraction));
		int x = 0;
		for (ItemStack stack : this.gear) {
			graphics.item(stack, x, FACE + 3);
			graphics.itemDecorations(this.font(), stack, x, FACE + 3);
			x += 17;
		}
	}
}
