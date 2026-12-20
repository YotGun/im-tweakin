package dev.yotgun.imtweakin.client.feature.misc;

import dev.yotgun.imtweakin.client.config.Modules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.EggItem;
import net.minecraft.world.item.EnderpearlItem;
import net.minecraft.world.item.ExperienceBottleItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SnowballItem;
import net.minecraft.world.item.ThrowablePotionItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.item.WindChargeItem;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Trajectories: shows where an arrow, trident or thrown item would fly and land. */
public final class Trajectories {
	private record Throw(float power, float yOffset, double gravity, double drag, double waterDrag) {
	}

	private Trajectories() {
	}

	public static void emit(final Minecraft minecraft, final float partialTicks) {
		LocalPlayer player = minecraft.player;
		if (!Modules.TRAJECTORIES.enabled() || player == null || minecraft.level == null) {
			return;
		}

		// Check the actively used hand first so drawing an offhand bow isn't overridden by a mainhand throwable.
		Throw shot = null;
		if (player.isUsingItem()) {
			InteractionHand active = player.getUsedItemHand();
			shot = shot(player, player.getItemInHand(active), active);
		}
		if (shot == null) {
			shot = shot(player, player.getMainHandItem(), InteractionHand.MAIN_HAND);
		}
		if (shot == null) {
			shot = shot(player, player.getOffhandItem(), InteractionHand.OFF_HAND);
		}

		if (shot == null) {
			return;
		}

		float xRot = player.getViewXRot(partialTicks);
		float yRot = player.getViewYRot(partialTicks);
		double x = -Mth.sin(yRot * Mth.DEG_TO_RAD) * Mth.cos(xRot * Mth.DEG_TO_RAD);
		double y = -Mth.sin((xRot + shot.yOffset()) * Mth.DEG_TO_RAD);
		double z = Mth.cos(yRot * Mth.DEG_TO_RAD) * Mth.cos(xRot * Mth.DEG_TO_RAD);
		Vec3 velocity = new Vec3(x, y, z).normalize().scale(shot.power());
		Vec3 movement = player.getKnownMovement();
		velocity = velocity.add(movement.x, player.onGround() ? 0.0 : movement.y, movement.z);
		Vec3 pos = player.getPosition(partialTicks).add(0.0, player.getEyeHeight() - 0.1, 0.0);

		Vec3 eye = pos;
		int colour = ARGB.opaque(Modules.TRAJECTORIES_COLOUR.get());
		int hitColour = ARGB.opaque(Modules.TRAJECTORIES_HIT_COLOUR.get());
		for (int step = 0; step < 300; step++) {
			Vec3 next = pos.add(velocity);
			HitResult hit = minecraft.level.clip(new ClipContext(pos, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
			Vec3 end = hit.getType() != HitResult.Type.MISS ? hit.getLocation() : next;
			EntityHitResult entityHit = ProjectileUtil.getEntityHitResult(
				minecraft.level, player, pos, end, new AABB(pos, end).inflate(1.0), Trajectories::canHit, 0.3F
			);
			if (entityHit != null) {
				end = entityHit.getLocation();
				line(eye, pos, end, colour);
				Gizmos.cuboid(entityHit.getEntity().getBoundingBox(), GizmoStyle.stroke(hitColour, 2.0F)).setAlwaysOnTop();
				return;
			}

			line(eye, pos, end, colour);
			if (hit instanceof BlockHitResult blockHit && hit.getType() != HitResult.Type.MISS) {
				Gizmos.cuboid(blockHit.getBlockPos(), 0.01F, GizmoStyle.strokeAndFill(hitColour, 2.0F, ARGB.color(60, hitColour))).setAlwaysOnTop();
				return;
			}

			pos = next;
			double drag = minecraft.level.getFluidState(BlockPos.containing(pos)).isEmpty() ? shot.drag() : shot.waterDrag();
			velocity = velocity.scale(drag);
			velocity = velocity.add(0.0, -shot.gravity(), 0.0);
			if (pos.y < minecraft.level.getMinY() - 64) {
				return;
			}
		}
	}

	/** The first block of the path starts inside your head and would cut across the screen, so it is left out. */
	private static void line(final Vec3 eye, final Vec3 from, final Vec3 to, final int colour) {
		if (to.distanceToSqr(eye) < 1.0) {
			return;
		}

		Vec3 start = from;
		if (from.distanceToSqr(eye) < 1.0) {
			Vec3 direction = to.subtract(from).normalize();
			// Move the start along the segment until it is a block away from the eye.
			double t = 0.0;
			while (t < from.distanceTo(to) && start.distanceToSqr(eye) < 1.0) {
				t += 0.05;
				start = from.add(direction.scale(t));
			}
		}

		Gizmos.line(start, to, colour, 2.0F);
	}

	private static boolean canHit(final Entity entity) {
		return !entity.isSpectator() && entity.isPickable() && entity != Minecraft.getInstance().player;
	}

	private static @Nullable Throw shot(final LocalPlayer player, final ItemStack stack, final InteractionHand hand) {
		if (stack.getItem() instanceof BowItem) {
			if (!player.isUsingItem() || player.getUsedItemHand() != hand) {
				return null;
			}

			float power = BowItem.getPowerForTime(player.getTicksUsingItem());
			return power < 0.1F ? null : new Throw(power * 3.0F, 0.0F, 0.05, 0.99, 0.6);
		}

		if (stack.getItem() instanceof CrossbowItem) {
			ChargedProjectiles charged = stack.get(DataComponents.CHARGED_PROJECTILES);
			if (charged == null || charged.isEmpty()) {
				return null;
			}

			boolean firework = charged.contains(Items.FIREWORK_ROCKET);
			// A firework flies straight without gravity, but its path is short; draw it like a fast arrow.
			return firework ? new Throw(1.6F, 0.0F, 0.0, 1.0, 1.0) : new Throw(3.15F, 0.0F, 0.05, 0.99, 0.6);
		}

		if (stack.getItem() instanceof TridentItem) {
			if (!player.isUsingItem() || player.getUsedItemHand() != hand) {
				return null;
			}
			// Riptide tridents launch the player instead of being thrown.
			boolean riptide = player.level().registryAccess().lookup(Registries.ENCHANTMENT)
				.flatMap(lookup -> lookup.get(Enchantments.RIPTIDE))
				.map(holder -> EnchantmentHelper.getItemEnchantmentLevel(holder, stack) > 0)
				.orElse(false);
			return riptide ? null : new Throw(2.5F, 0.0F, 0.05, 0.99, 0.99);
		}

		if (stack.getItem() instanceof SnowballItem || stack.getItem() instanceof EggItem || stack.getItem() instanceof EnderpearlItem) {
			return new Throw(1.5F, 0.0F, 0.03, 0.99, 0.8);
		}

		if (stack.getItem() instanceof ThrowablePotionItem) {
			return new Throw(0.5F, -20.0F, 0.05, 0.99, 0.8);
		}

		if (stack.getItem() instanceof ExperienceBottleItem) {
			return new Throw(0.7F, -20.0F, 0.07, 0.99, 0.8);
		}

		if (stack.getItem() instanceof WindChargeItem) {
			return new Throw(1.5F, 0.0F, 0.0, 1.0, 1.0);
		}

		return null;
	}
}
