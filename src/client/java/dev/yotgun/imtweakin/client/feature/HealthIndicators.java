package dev.yotgun.imtweakin.client.feature;

import dev.yotgun.imtweakin.client.config.Choices.HealthStyle;
import dev.yotgun.imtweakin.client.config.Modules;
import java.util.Locale;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * #30: health shown above entities, as an extra name tag line. The line is built while the render state is
 * extracted and stored on the state with Fabric's render state data, then submitted with the name tag.
 */
public final class HealthIndicators {
	public static final RenderStateDataKey<Component> LABEL = RenderStateDataKey.create(() -> "imtweakin:health");
	/** The same distance vanilla shows name tags at. */
	private static final double MAX_DISTANCE_SQ = 64.0 * 64.0;
	private static final int MAX_HEARTS = 10;

	private static @Nullable Entity lookedAt;

	private HealthIndicators() {
	}

	public static void tick(final Minecraft minecraft) {
		lookedAt = Modules.HEALTH_INDICATORS.enabled() && Modules.HEALTH_INDICATORS_LOOKING.get() ? pick(minecraft) : null;
	}

	/** The line to show above {@code entity}, or {@code null} for none. */
	public static @Nullable Component label(final Entity entity) {
		if (!Modules.HEALTH_INDICATORS.enabled() || !(entity instanceof LivingEntity living) || entity instanceof ArmorStand) {
			return null;
		}

		Minecraft minecraft = Minecraft.getInstance();
		Entity camera = minecraft.getCameraEntity();
		if (camera == null || entity == camera || living.isDeadOrDying() || entity.isInvisibleTo(minecraft.player)) {
			return null;
		}

		boolean isPlayer = entity instanceof Player;
		boolean wanted = switch (Modules.HEALTH_INDICATORS_TARGETS.get()) {
			case PLAYERS -> isPlayer;
			case MOBS -> !isPlayer;
			case ALL -> true;
		};
		if (!wanted) {
			return null;
		}

		if (Modules.HEALTH_INDICATORS_LOOKING.get() ? entity != lookedAt : entity.distanceToSqr(camera) > MAX_DISTANCE_SQ) {
			return null;
		}

		return format(living);
	}

	private static Component format(final LivingEntity entity) {
		float health = entity.getHealth();
		float absorption = entity.getAbsorptionAmount();
		float maxHealth = Math.max(1.0F, entity.getMaxHealth());
		if (Modules.HEALTH_INDICATORS_STYLE.is(HealthStyle.HEARTS)) {
			// One heart is two health, up to 10 hearts; anything with more health shows 10 hearts that each stand for a tenth.
			int maxHearts = Math.min(Mth.ceil(maxHealth / 2.0F), MAX_HEARTS);
			float perHeart = maxHealth / maxHearts;
			int full = Math.min(Mth.ceil(health / perHeart), maxHearts);
			int extra = Math.min(Mth.ceil(absorption / perHeart), MAX_HEARTS);
			MutableComponent text = Component.literal("❤".repeat(full)).withStyle(ChatFormatting.RED);
			text.append(Component.literal("❤".repeat(Math.max(0, maxHearts - full))).withStyle(ChatFormatting.DARK_GRAY));
			if (extra > 0) {
				text.append(Component.literal("❤".repeat(extra)).withStyle(ChatFormatting.GOLD));
			}

			return text;
		}

		MutableComponent text = Component.literal(number(health)).withStyle(ChatFormatting.RED);
		if (absorption > 0.0F) {
			text.append(Component.literal(" +" + number(absorption)).withStyle(ChatFormatting.GOLD));
		}

		text.append(Component.literal(" / " + number(maxHealth) + " ❤").withStyle(ChatFormatting.GRAY));

		return text;
	}

	/** "7" or "7.5". */
	public static String number(final float value) {
		float rounded = Math.round(value * 2.0F) / 2.0F;
		return rounded == (int) rounded ? Integer.toString((int) rounded) : String.format(Locale.ROOT, "%.1f", rounded);
	}

	/** The living entity under the crosshair within range, ignoring anything behind a block. */
	private static @Nullable Entity pick(final Minecraft minecraft) {
		Entity camera = minecraft.getCameraEntity();
		if (camera == null || minecraft.level == null) {
			return null;
		}

		double range = Modules.HEALTH_INDICATORS_RANGE.get();
		float partialTick = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(true);
		Vec3 eye = camera.getEyePosition(partialTick);
		Vec3 end = eye.add(camera.getViewVector(partialTick).scale(range));
		BlockHitResult block = minecraft.level.clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, camera));
		if (block.getType() != HitResult.Type.MISS) {
			end = block.getLocation();
		}

		AABB area = camera.getBoundingBox().expandTowards(end.subtract(eye)).inflate(1.0);
		EntityHitResult hit = ProjectileUtil.getEntityHitResult(
			camera, eye, end, area, entity -> entity instanceof LivingEntity && !entity.isSpectator(), eye.distanceToSqr(end)
		);
		return hit == null ? null : hit.getEntity();
	}
}
