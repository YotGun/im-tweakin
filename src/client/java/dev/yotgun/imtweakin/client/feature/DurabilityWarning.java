package dev.yotgun.imtweakin.client.feature;

import dev.yotgun.imtweakin.client.config.Modules;
import java.util.Arrays;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * #31: warns once when worn armour or a hotbar/offhand item drops below the durability threshold.
 * Tracks per inventory slot (0–8 hotbar, 36–39 armour, 40 offhand) rather than MAINHAND so scrolling away from
 * and back to a damaged hotbar tool never spams repeated warnings.
 */
public final class DurabilityWarning {
	private static final int[] TRACKED_SLOTS = {0, 1, 2, 3, 4, 5, 6, 7, 8, 36, 37, 38, 39, 40};
	private static final boolean[] LOW = new boolean[TRACKED_SLOTS.length];
	private static final @Nullable Item[] LAST_ITEM = new Item[TRACKED_SLOTS.length];
	private static final int[] LAST_DAMAGE = new int[TRACKED_SLOTS.length];
	private static @Nullable Player lastPlayer;

	private DurabilityWarning() {
	}

	public static void tick(final Minecraft minecraft) {
		Player player = minecraft.player;
		if (player == null || !Modules.DURABILITY_WARNING.enabled()) {
			Arrays.fill(LOW, false);
			Arrays.fill(LAST_ITEM, null);
			Arrays.fill(LAST_DAMAGE, -1);
			lastPlayer = null;
			return;
		}

		boolean firstTick = player != lastPlayer;
		lastPlayer = player;
		Inventory inventory = player.getInventory();
		double threshold = Modules.DURABILITY_WARNING_THRESHOLD.get();

		for (int i = 0; i < TRACKED_SLOTS.length; i++) {
			int invSlot = TRACKED_SLOTS[i];
			ItemStack stack = inventory.getItem(invSlot);
			boolean damageable = stack.isDamageableItem();
			int damage = damageable ? stack.getDamageValue() : -1;
			boolean low = damageable && remaining(stack) <= stack.getMaxDamage() * threshold;
			boolean tookDamage = damageable && stack.getItem() == LAST_ITEM[i] && LAST_DAMAGE[i] >= 0 && damage > LAST_DAMAGE[i];

			// Only fire when a tool actively crosses into low durability (not merely on hotbar scroll or world join).
			if (!firstTick && low && !LOW[i] && (tookDamage || invSlot >= 36)) {
				warn(minecraft, stack);
			}

			LOW[i] = low;
			LAST_ITEM[i] = damageable ? stack.getItem() : null;
			LAST_DAMAGE[i] = damage;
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
