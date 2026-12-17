package dev.yotgun.imtweakin.client.feature.inventory;

import dev.yotgun.imtweakin.client.config.Modules;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffectUtil;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.component.SuspiciousStewEffects;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;
import net.minecraft.world.item.consume_effects.ConsumeEffect;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import org.jspecify.annotations.Nullable;

/**
 * Extra tooltip lines: #54 durability, #55 anvil repair cost and max enchantment levels, #56 food values and the effects of
 * food (vanilla only lists the effects of potions). Also hides vanilla's "contains" lines when the container
 * preview (#49) shows the items instead.
 */
public final class TooltipExtras {
	/** The anvil refuses repairs that would cost 40 levels or more (in survival). */
	private static final int TOO_EXPENSIVE = 40;

	private TooltipExtras() {
	}

	public static void append(final ItemStack stack, final Item.TooltipContext context, final TooltipFlag flag, final List<Component> lines) {
		if (lines.isEmpty()) {
			return;
		}

		if (TooltipPreviews.containerShown(stack)) {
			lines.removeIf(TooltipExtras::isContainerLine);
		} else if (TooltipPreviews.waitingForShift(stack)) {
			lines.add(1, Component.translatable("imtweakin.tooltip.hold_shift").withStyle(ChatFormatting.GRAY));
		} else if (stack.is(net.minecraft.world.item.Items.ENDER_CHEST)
			&& Modules.SHULKER_PREVIEW.enabled()
			&& Modules.SHULKER_PREVIEW_ENDER.get()
			&& EnderChestCache.items(net.minecraft.client.Minecraft.getInstance()) == null) {
			lines.add(1, Component.translatable("imtweakin.tooltip.ender_chest_unknown").withStyle(ChatFormatting.GRAY));
		}

		// #54 Durability Info: advanced tooltips (F3 + H) already show durability on damaged items.
		if (Modules.DURABILITY_COLORS.enabled() && Modules.DURABILITY_COLORS_TOOLTIP.get() && stack.isDamageableItem()
			&& !(flag.isAdvanced() && stack.isDamaged())) {
			int max = stack.getMaxDamage();
			int left = max - stack.getDamageValue();
			Component value = Component.literal(left + " / " + max).withColor(ItemBars.barColor(stack, stack.getBarColor()));
			insertBeforeAdvanced(lines, flag, Component.translatable("imtweakin.tooltip.durability", value).withStyle(ChatFormatting.GRAY));
		}

		if (Modules.TOOLTIP_COSTS.enabled()) {
			if (Modules.TOOLTIP_COSTS_ENCHANT.get()) {
				maxLevels(stack.get(DataComponents.ENCHANTMENTS), lines);
				maxLevels(stack.get(DataComponents.STORED_ENCHANTMENTS), lines);
			}

			int cost = stack.getOrDefault(DataComponents.REPAIR_COST, 0);
			if (Modules.TOOLTIP_COSTS_REPAIR.get() && cost > 0) {
				// The base cost of the next anvil use. Renaming adds 1, each sacrificed item adds its own cost.
				ChatFormatting color = cost + 1 >= TOO_EXPENSIVE ? ChatFormatting.RED : ChatFormatting.GRAY;
				insertBeforeAdvanced(lines, flag, Component.translatable("imtweakin.tooltip.repair_cost", cost).withStyle(color));
			}
		}

		if (Modules.TOOLTIP_INFO.enabled()) {
			List<Component> extra = new ArrayList<>();
			FoodProperties food = stack.get(DataComponents.FOOD);
			if (Modules.TOOLTIP_INFO_FOOD.get() && food != null) {
				extra.add(Component.translatable(
					"imtweakin.tooltip.food",
					food.nutrition(),
					String.format(Locale.ROOT, "%.1f", food.saturation())
				).withStyle(ChatFormatting.GRAY));
			}

			if (Modules.TOOLTIP_INFO_POTION.get()) {
				effects(stack, context, flag, extra);
			}

			for (Component line : extra) {
				insertBeforeAdvanced(lines, flag, line);
			}
		}
	}

	/** Effects of eating: from the consumable component, and suspicious stew (vanilla only shows these in creative). */
	private static void effects(final ItemStack stack, final Item.TooltipContext context, final TooltipFlag flag, final List<Component> out) {
		if (stack.has(DataComponents.POTION_CONTENTS)) {
			return; // vanilla already lists potion effects
		}

		float tickRate = context.tickRate();
		Consumable consumable = stack.get(DataComponents.CONSUMABLE);
		if (consumable != null) {
			for (ConsumeEffect effect : consumable.onConsumeEffects()) {
				if (effect instanceof ApplyStatusEffectsConsumeEffect apply) {
					for (MobEffectInstance instance : apply.effects()) {
						out.add(effectLine(instance, apply.probability(), tickRate));
					}
				}
			}
		}

		SuspiciousStewEffects stew = stack.get(DataComponents.SUSPICIOUS_STEW_EFFECTS);
		if (stew != null && !flag.isCreative()) {
			for (SuspiciousStewEffects.Entry entry : stew.effects()) {
				out.add(effectLine(entry.createEffectInstance(), 1.0F, tickRate));
			}
		}
	}

	private static Component effectLine(final MobEffectInstance instance, final float chance, final float tickRate) {
		MutableComponent line = PotionContents.getPotionDescription(instance.getEffect(), instance.getAmplifier());
		if (!instance.endsWithin(20)) {
			line = Component.translatable("potion.withDuration", line, MobEffectUtil.formatDuration(instance, 1.0F, tickRate));
		}

		if (chance < 1.0F) {
			line = Component.translatable("imtweakin.tooltip.chance", line, Math.round(chance * 100.0F));
		}

		return line.withStyle(instance.getEffect().value().getCategory().getTooltipFormatting());
	}

	/** Adds " / V" (the highest level) after every enchantment line that is below it. */
	private static void maxLevels(final @Nullable ItemEnchantments enchantments, final List<Component> lines) {
		if (enchantments == null || enchantments.isEmpty()) {
			return;
		}

		for (Object2IntMap.Entry<Holder<Enchantment>> entry : enchantments.entrySet()) {
			Holder<Enchantment> enchantment = entry.getKey();
			int max = enchantment.value().getMaxLevel();
			if (max <= 1) {
				continue;
			}

			Component name = Enchantment.getFullname(enchantment, entry.getIntValue());
			int index = lines.indexOf(name);
			if (index >= 0) {
				lines.set(index, name.copy().append(Component.translatable("imtweakin.tooltip.max_level", Component.translatable("enchantment.level." + max)).withStyle(ChatFormatting.DARK_GRAY)));
			}
		}
	}

	/** Advanced tooltips (F3+H) end with the item ID and component count; keep our lines above those. */
	private static void insertBeforeAdvanced(final List<Component> lines, final TooltipFlag flag, final Component line) {
		int index = lines.size();
		if (flag.isAdvanced()) {
			while (index > 1 && lines.get(index - 1).getStyle().getColor() != null
				&& lines.get(index - 1).getStyle().getColor().equals(net.minecraft.network.chat.TextColor.fromLegacyFormat(ChatFormatting.DARK_GRAY))) {
				index--;
			}
		}

		lines.add(index, line);
	}

	private static boolean isContainerLine(final Component line) {
		return line.getContents() instanceof TranslatableContents contents
			&& (contents.getKey().equals("item.container.item_count") || contents.getKey().equals("item.container.more_items"));
	}
}
