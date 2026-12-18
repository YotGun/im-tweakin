package dev.yotgun.imtweakin.client.feature.survival;

import dev.yotgun.imtweakin.client.config.Modules;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BrushItem;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.FlintAndSteelItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.ShearsItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * #67 Tool break protection: mining, attacking and right-click tool uses (both hands) are blocked while the tool
 * has this much durability left or less, so it can't break by accident. The message above the hotbar says why.
 */
public final class ToolProtection {
	private static final long MESSAGE_COOLDOWN_MS = 1500L;
	private static long lastMessage;

	private ToolProtection() {
	}

	/** Returns true if {@code stack} is a damageable item at or below the protection threshold (no toast/message). */
	public static boolean isProtectedStack(final ItemStack stack) {
		if (!Modules.TOOL_PROTECTION.enabled() || !stack.isDamageableItem()) {
			return false;
		}

		int left = stack.getMaxDamage() - stack.getDamageValue();
		// Gold and wooden tools have less durability than the threshold can be set to; only ever protect a
		// tool's last quarter, so a new one stays usable.
		int threshold = Math.min(Modules.TOOL_PROTECTION_THRESHOLD.getInt(), Math.max(1, stack.getMaxDamage() / 4));
		return left <= threshold;
	}

	/** Whether to stop the player from mining or attacking with their main hand. */
	public static boolean blocks(final Minecraft minecraft, final Player player) {
		return blocks(minecraft, player, InteractionHand.MAIN_HAND);
	}

	/** Whether to stop using the item in {@code hand}. */
	public static boolean blocks(final Minecraft minecraft, final Player player, final InteractionHand hand) {
		if (!Modules.TOOL_PROTECTION.enabled() || player.hasInfiniteMaterials()) {
			return false;
		}

		ItemStack stack = player.getItemInHand(hand);
		if (!isProtectedStack(stack)) {
			return false;
		}

		notifyBlocked(minecraft, stack);
		return true;
	}

	/** Right-clicking a block: only protects tools that consume durability on block use, never blocking container/door opening. */
	public static boolean blocksBlockUse(final Minecraft minecraft, final Player player, final InteractionHand hand, final BlockHitResult hit) {
		if (!Modules.TOOL_PROTECTION.enabled() || player.hasInfiniteMaterials()) {
			return false;
		}

		ItemStack stack = player.getItemInHand(hand);
		if (!isBlockUseTool(stack) || !isProtectedStack(stack)) {
			return false;
		}

		// Don't block opening containers/doors/buttons while holding a low-durability tool unless sneaking.
		Level level = player.level();
		BlockState state = level.getBlockState(hit.getBlockPos());
		Block block = state.getBlock();
		if (!player.isShiftKeyDown() && (state.getMenuProvider(level, hit.getBlockPos()) != null
			|| block instanceof DoorBlock || block instanceof TrapDoorBlock || block instanceof FenceGateBlock
			|| block instanceof ButtonBlock || block instanceof LeverBlock)) {
			return false;
		}

		notifyBlocked(minecraft, stack);
		return true;
	}

	/** Right-clicking in air: protects bows, crossbows, tridents, fishing rods, brushes, shears, flint & steel. */
	public static boolean blocksItemUse(final Minecraft minecraft, final Player player, final InteractionHand hand) {
		if (!Modules.TOOL_PROTECTION.enabled() || player.hasInfiniteMaterials()) {
			return false;
		}

		ItemStack stack = player.getItemInHand(hand);
		if (!isAirUseTool(stack) || !isProtectedStack(stack)) {
			return false;
		}

		notifyBlocked(minecraft, stack);
		return true;
	}

	private static boolean isBlockUseTool(final ItemStack stack) {
		Item item = stack.getItem();
		return stack.has(DataComponents.BLOCK_TRANSFORMER)
			|| item instanceof FlintAndSteelItem
			|| item instanceof ShearsItem
			|| item instanceof BrushItem;
	}

	private static boolean isAirUseTool(final ItemStack stack) {
		Item item = stack.getItem();
		return item instanceof ProjectileWeaponItem
			|| item instanceof TridentItem
			|| item instanceof FishingRodItem
			|| item instanceof BrushItem
			|| item instanceof ShearsItem
			|| item instanceof FlintAndSteelItem;
	}

	private static void notifyBlocked(final Minecraft minecraft, final ItemStack stack) {
		int left = stack.getMaxDamage() - stack.getDamageValue();
		long now = Util.getMillis();
		if (now - lastMessage > MESSAGE_COOLDOWN_MS) {
			lastMessage = now;
			minecraft.gui.hud.setOverlayMessage(
				Component.translatable("imtweakin.tool_protection.blocked", stack.getHoverName(), left).withStyle(ChatFormatting.RED), false
			);
		}
	}
}
