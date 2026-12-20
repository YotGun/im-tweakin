package dev.yotgun.imtweakin.client.feature;

import dev.yotgun.imtweakin.client.config.Choices.AutoTotemMode;
import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.feature.inventory.ClickPacer;
import dev.yotgun.imtweakin.client.feature.inventory.SlotLocks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Auto Totem (part of Better Totem), after Meteor Client's AutoTotem: keeps a totem of undying in your offhand.
 * Always mode does it all the time; Smart mode only when you could die soon: low health (absorption counted),
 * gliding with an elytra, a fall that would hurt more than the health you have left, or nearby explosives
 * (end crystals, primed TNT, swelling creepers, charged respawn anchors outside the Nether).
 */
public final class AutoTotem {
	private static final int OFFHAND_SLOT = 45;
	/** The button number that means "swap with the offhand" in a swap click. */
	private static final int OFFHAND_BUTTON = 40;
	/** How far end crystals count as dangerous, in blocks. */
	private static final double CRYSTAL_RANGE = 12.0;
	/** How far down to look for the ground when working out fall damage. */
	private static final int FALL_SCAN = 64;

	private static int cooldown;

	private AutoTotem() {
	}

	public static void tick(final Minecraft minecraft) {
		if (cooldown > 0) {
			cooldown--;
		}

		LocalPlayer player = minecraft.player;
		if (!Modules.BETTER_TOTEM.enabled() || !Modules.AUTO_TOTEM.get() || player == null || minecraft.gameMode == null || cooldown > 0
			|| minecraft.gui.screen() != null || !player.isAlive() || player.isSpectator() || player.hasInfiniteMaterials()
			|| player.containerMenu != player.inventoryMenu || !player.inventoryMenu.getCarried().isEmpty()
			|| player.getOffhandItem().is(Items.TOTEM_OF_UNDYING) || !ClickPacer.canBackgroundInventoryClick(player)) {
			return;
		}

		InventoryMenu menu = player.inventoryMenu;
		if (SlotLocks.blocksMove(menu.getSlot(OFFHAND_SLOT))) {
			return;
		}

		int slot = findTotem(menu);
		if (slot >= 0 && wanted(player)) {
			ClickPacer.batch(minecraft, menu, Modules.BETTER_TOTEM, java.util.List.of(
				new ClickPacer.Click(slot, OFFHAND_BUTTON, ContainerInput.SWAP)));
			int delay = Modules.AUTO_TOTEM_DELAY.getInt();
			if (ClickPacer.isServerCompat()) {
				delay = Math.max(delay, ClickPacer.clickDelayTicks());
			}
			cooldown = delay;
		}
	}

	/** Whether a totem should be in the offhand right now. */
	private static boolean wanted(final LocalPlayer player) {
		if (Modules.AUTO_TOTEM_MODE.is(AutoTotemMode.ALWAYS)) {
			return true;
		}

		if (Modules.AUTO_TOTEM_ELYTRA.get() && player.isFallFlying()) {
			return true;
		}

		float health = player.getHealth() + player.getAbsorptionAmount();
		float threshold = Modules.AUTO_TOTEM_HEALTH.getFloat() * 2.0F;

		if (health <= threshold) {
			return true;
		}
		if (Modules.AUTO_TOTEM_CRYSTALS.get() && hasLethalExplosiveThreat(player, health, threshold)) {
			return true;
		}

		if (Modules.AUTO_TOTEM_FALL.get()) {
			health -= fallDamage(player);
		}

		return health <= threshold;
	}

	/** Checks nearby End Crystals, Primed TNT, swelling Creepers, and charged Respawn Anchors in non-Nether dimensions. */
	private static boolean hasLethalExplosiveThreat(final LocalPlayer player, final float health, final float threshold) {
		Level level = player.level();
		Vec3 playerPos = player.position();
		AABB box = player.getBoundingBox().inflate(CRYSTAL_RANGE);

		for (EndCrystal crystal : level.getEntitiesOfClass(EndCrystal.class, box)) {
			double dist = playerPos.distanceTo(crystal.position());
			if (estimateBlastDamage(dist, 6.0F) >= Math.max(2.0F, health - threshold)) {
				return true;
			}
		}

		for (PrimedTnt tnt : level.getEntitiesOfClass(PrimedTnt.class, player.getBoundingBox().inflate(10.0))) {
			double dist = playerPos.distanceTo(tnt.position());
			if (estimateBlastDamage(dist, 4.0F) >= Math.max(2.0F, health - threshold)) {
				return true;
			}
		}

		for (Creeper creeper : level.getEntitiesOfClass(Creeper.class, player.getBoundingBox().inflate(7.0))) {
			if (creeper.getSwellDir() > 0 || creeper.isIgnited()) {
				float power = creeper.isPowered() ? 6.0F : 3.0F;
				double dist = playerPos.distanceTo(creeper.position());
				if (estimateBlastDamage(dist, power) >= Math.max(2.0F, health - threshold)) {
					return true;
				}
			}
		}

		// Charged Respawn Anchors explode when interacted with outside the Nether.
		if (!level.dimension().equals(Level.NETHER)) {
			BlockPos center = player.blockPosition();
			BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
			for (int dx = -5; dx <= 5; dx++) {
				for (int dy = -4; dy <= 4; dy++) {
					for (int dz = -5; dz <= 5; dz++) {
						pos.set(center.getX() + dx, center.getY() + dy, center.getZ() + dz);
						BlockState state = level.getBlockState(pos);
						if (state.is(Blocks.RESPAWN_ANCHOR) && state.getValue(RespawnAnchorBlock.CHARGE) > 0) {
							double dist = playerPos.distanceTo(Vec3.atCenterOf(pos));
							if (estimateBlastDamage(dist, 5.0F) >= Math.max(2.0F, health - threshold)) {
								return true;
							}
						}
					}
				}
			}
		}

		return false;
	}

	/** Conservative vanilla blast damage curve (assumes full exposure so it errs on the safe side). */
	private static float estimateBlastDamage(final double distance, final float power) {
		double doubleRadius = power * 2.0;
		if (distance > doubleRadius) {
			return 0.0F;
		}
		double impact = 1.0 - distance / doubleRadius;
		return (float) ((impact * impact + impact) * 0.5 * 7.0 * doubleRadius + 1.0);
	}

	/**
	 * Estimates landing fall damage across the player's footprint (center + 4 AABB corners) so ledge edges are never
	 * missed and lava is never mistaken for safe water.
	 */
	private static float fallDamage(final LocalPlayer player) {
		if (player.onGround() || player.isInWater() || player.getAbilities().flying || player.isFallFlying()
			|| player.hasEffect(MobEffects.SLOW_FALLING) || player.getDeltaMovement().y >= 0.0) {
			return 0.0F;
		}

		Level level = player.level();
		AABB bb = player.getBoundingBox();
		double[] xs = {player.getX(), bb.minX + 0.02, bb.maxX - 0.02, bb.minX + 0.02, bb.maxX - 0.02};
		double[] zs = {player.getZ(), bb.minZ + 0.02, bb.minZ + 0.02, bb.maxZ - 0.02, bb.maxZ - 0.02};

		float minSolidDrop = Float.POSITIVE_INFINITY;
		boolean anySafeWater = false;
		boolean anySolid = false;
		int startY = player.blockPosition().getY();
		int bottom = Math.max(level.getMinY(), startY - FALL_SCAN);
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

		for (int i = 0; i < xs.length; i++) {
			int bx = (int) Math.floor(xs[i]);
			int bz = (int) Math.floor(zs[i]);
			for (int y = startY; y >= bottom; y--) {
				pos.set(bx, y, bz);
				BlockState state = level.getBlockState(pos);
				if (state.getFluidState().getType() == Fluids.WATER || state.is(Blocks.COBWEB)) {
					anySafeWater = true;
					break;
				}
				if (state.is(Blocks.SLIME_BLOCK) && !player.isShiftKeyDown()) {
					anySafeWater = true;
					break;
				}

				VoxelShape shape = state.getCollisionShape(level, pos);
				if (!shape.isEmpty()) {
					float drop = (float) (player.getY() - (y + shape.max(Direction.Axis.Y)));
					if (drop < minSolidDrop) {
						minSolidDrop = drop;
					}
					anySolid = true;
					break;
				}
			}
		}

		if (!anySolid) {
			if (anySafeWater) {
				return 0.0F;
			}
			minSolidDrop = FALL_SCAN;
		}

		return Math.max(0.0F, (float) player.fallDistance + minSolidDrop - 3.0F);
	}

	/** An inventory slot holding a totem, the main inventory before the hotbar, or -1. */
	private static int findTotem(final InventoryMenu menu) {
		for (int slot = InventoryMenu.INV_SLOT_START; slot < InventoryMenu.USE_ROW_SLOT_END; slot++) {
			if (menu.getSlot(slot).getItem().is(Items.TOTEM_OF_UNDYING) && !SlotLocks.blocksMove(menu.getSlot(slot))) {
				return slot;
			}
		}

		return -1;
	}
}
