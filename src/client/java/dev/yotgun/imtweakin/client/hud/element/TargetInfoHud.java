package dev.yotgun.imtweakin.client.hud.element;

import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.feature.CombatTracker;
import dev.yotgun.imtweakin.client.feature.HealthIndicators;
import dev.yotgun.imtweakin.client.hud.HudModule;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.TooltipRenderUtil;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * #29: the entity you last hit: face (for players), name, health and gear. Drawn on a vanilla tooltip
 * background so resource packs that restyle tooltips restyle this too.
 */
public final class TargetInfoHud extends HudModule {
	private static final Identifier HEART_CONTAINER = Identifier.withDefaultNamespace("hud/heart/container");
	private static final Identifier HEART_FULL = Identifier.withDefaultNamespace("hud/heart/full");
	private static final Identifier HEART_HALF = Identifier.withDefaultNamespace("hud/heart/half");
	private static final EquipmentSlot[] GEAR = {
		EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND
	};
	private static final int PAD = 4;
	private static final int HEARTS_WIDTH = 10 * 8 + 1;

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
		if (this.target != null) {
			this.name = this.target.getDisplayName();
			float health = this.target.getHealth();
			this.healthFraction = health / Math.max(1.0F, this.target.getMaxHealth());
			this.healthText = Component.literal(HealthIndicators.number(health) + "/" + HealthIndicators.number(this.target.getMaxHealth()));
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
			this.healthFraction = 0.7F;
			this.healthText = Component.literal("14/20");
		} else {
			return false;
		}

		this.textX = PAD + (this.target instanceof AbstractClientPlayer ? 20 : 0);
		int content = Math.max(this.font().width(this.name), HEARTS_WIDTH + 3 + this.font().width(this.healthText));
		content = Math.max(content, this.gear.size() * 17 - 1);
		this.width = this.textX + content + PAD;
		this.height = PAD + 9 + 2 + 9 + (this.gear.isEmpty() ? 0 : 2 + 16) + PAD;
		return true;
	}

	@Override
	protected void draw(final GuiGraphicsExtractor graphics) {
		TooltipRenderUtil.extractTooltipBackground(graphics, 3, 3, this.width - 6, this.height - 6, null);
		if (this.target instanceof AbstractClientPlayer player) {
			PlayerFaceExtractor.extractRenderState(graphics, player.getSkin(), PAD, PAD, 16);
		}

		graphics.text(this.font(), this.name, this.textX, PAD, WHITE, true);
		int heartsY = PAD + 11;
		int halves = Mth.ceil(this.healthFraction * 20.0F);
		for (int i = 0; i < 10; i++) {
			int x = this.textX + i * 8;
			graphics.blitSprite(GuiPipeline.TEXTURED, HEART_CONTAINER, x, heartsY, 9, 9);
			if (halves >= i * 2 + 2) {
				graphics.blitSprite(GuiPipeline.TEXTURED, HEART_FULL, x, heartsY, 9, 9);
			} else if (halves == i * 2 + 1) {
				graphics.blitSprite(GuiPipeline.TEXTURED, HEART_HALF, x, heartsY, 9, 9);
			}
		}

		graphics.text(this.font(), this.healthText, this.textX + HEARTS_WIDTH + 3, heartsY + 1, RED, true);
		int x = this.textX;
		for (ItemStack stack : this.gear) {
			graphics.item(stack, x, heartsY + 11);
			graphics.itemDecorations(this.font(), stack, x, heartsY + 11);
			x += 17;
		}
	}
}
