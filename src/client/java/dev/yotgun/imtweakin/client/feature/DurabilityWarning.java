package dev.yotgun.imtweakin.client.feature;

import dev.yotgun.imtweakin.client.config.Modules;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** #31: warns once when worn armour or a held item drops below the durability threshold. */
public final class DurabilityWarning {
	private static final EquipmentSlot[] SLOTS = {
		EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND, EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
	};
	private static final boolean[] LOW = new boolean[SLOTS.length];

	private DurabilityWarning() {
	}

	public static void tick(final Minecraft minecraft) {
		Player player = minecraft.player;
		if (player == null || !Modules.DURABILITY_WARNING.enabled()) {
			java.util.Arrays.fill(LOW, false);
			return;
		}

		double threshold = Modules.DURABILITY_WARNING_THRESHOLD.get();
		for (int i = 0; i < SLOTS.length; i++) {
			ItemStack stack = player.getItemBySlot(SLOTS[i]);
			boolean low = stack.isDamageableItem() && remaining(stack) <= stack.getMaxDamage() * threshold;
			if (low && !LOW[i]) {
				warn(minecraft, stack);
			}

			LOW[i] = low;
		}
	}

	private static int remaining(final ItemStack stack) {
		return stack.getMaxDamage() - stack.getDamageValue();
	}

	private static void warn(final Minecraft minecraft, final ItemStack stack) {
		if (Modules.DURABILITY_WARNING_MESSAGE.get()) {
			Component message = Component.translatable("imtweakin.hud.durability_warning", stack.getHoverName(), remaining(stack))
				.withStyle(ChatFormatting.RED);
			minecraft.gui.hud.setOverlayMessage(message, false);
		}

		if (Modules.DURABILITY_WARNING_SOUND.get()) {
			minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BELL, 0.5F, 1.0F));
		}
	}
}
