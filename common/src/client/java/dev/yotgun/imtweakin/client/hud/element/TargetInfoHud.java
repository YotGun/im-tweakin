package dev.yotgun.imtweakin.client.hud.element;

import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.feature.CombatTracker;
import dev.yotgun.imtweakin.client.gui.ui.Anim;
import dev.yotgun.imtweakin.client.gui.ui.Draw;
import dev.yotgun.imtweakin.client.gui.ui.Theme;
import dev.yotgun.imtweakin.client.hud.HudModule;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Camera;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

/**
 * #29: the entity you last hit — face (for players), name, distance, Winning/Losing badge, smoothly animated
 * health bar with trailing damage-drain ghost bar and golden absorption overlay, and worn gear.
 */
public final class TargetInfoHud extends HudModule {
	private static final EquipmentSlot[] GEAR = {
		EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND
	};
	private static final int FACE = 20;
	private static final int MIN_BAR = 96;
	private static final int BAR_Y = 14;
	private static final int BAR_HEIGHT = 4;

	private static @Nullable TargetInfoHud instance;

	private final Anim smoothHealth = new Anim(14.0F, 1.0F);
	private final Anim ghostHealth = new Anim(3.5F, 1.0F);
	private final Anim fade = new Anim(14.0F, 0.0F);

	private @Nullable LivingEntity target;
	private @Nullable LivingEntity drawnTarget;
	private float drawnVis;
	private int lastTargetId = -1;
	private Component name = Component.empty();
	private Component healthText = Component.empty();
	private @Nullable Component statusBadge;
	private int statusColor;
	private float healthFraction;
	private float absorptionFraction;
	private final List<ItemStack> gear = new ArrayList<>();
	private int textX;

	public TargetInfoHud() {
		super(Modules.TARGET_INFO);
		instance = this;
	}

	public static void clear() {
		if (instance != null) {
			instance.target = null;
			instance.drawnTarget = null;
			instance.drawnVis = 0.0F;
			instance.lastTargetId = -1;
			instance.gear.clear();
			instance.fade.set(0.0F);
		}
	}

	@Override
	protected boolean prepare(final boolean preview) {
		if (this.target != null && (this.minecraft.level == null || this.target.level() != this.minecraft.level)) {
			this.target = null;
			this.lastTargetId = -1;
		}
		LivingEntity activeTarget = CombatTracker.target((int) (Modules.TARGET_INFO_TIMEOUT.get() * 20.0));
		if (activeTarget != null && (activeTarget.isDeadOrDying() || this.minecraft.level == null || activeTarget.level() != this.minecraft.level)) {
			activeTarget = null;
		}

		if (activeTarget == null && Modules.TARGET_INFO_LOOKING.get()) {
			activeTarget = this.pickLookedAt();
		}

		LivingEntity displayTarget;
		if (preview) {
			displayTarget = activeTarget != null ? activeTarget : this.minecraft.player;
			this.drawnVis = 1.0F;
		} else {
			boolean hasTarget = activeTarget != null;
			this.fade.target(hasTarget ? 1.0F : 0.0F);
			float vis = this.fade.get();
			if (!hasTarget && vis <= 0.02F) {
				this.target = null;
				this.drawnTarget = null;
				this.drawnVis = 0.0F;
				this.lastTargetId = -1;
				return false;
			}
			if (activeTarget != null) {
				this.target = activeTarget;
			}
			displayTarget = this.target;
			this.drawnVis = vis;
		}
		this.drawnTarget = displayTarget;

		this.gear.clear();
		float health;
		float absorption = 0.0F;
		float maxHealth;
		this.statusBadge = null;

		if (displayTarget != null) {
			int id = displayTarget.getId();
			this.name = displayTarget.getDisplayName();
			health = displayTarget.getHealth();
			absorption = displayTarget.getAbsorptionAmount();
			maxHealth = Math.max(1.0F, displayTarget.getMaxHealth());
			float frac = Math.clamp(health / maxHealth, 0.0F, 1.0F);
			if (id != this.lastTargetId) {
				this.lastTargetId = id;
				this.smoothHealth.set(frac);
				this.ghostHealth.set(frac);
			}

			if (this.minecraft.player != null && displayTarget != this.minecraft.player) {
				double dist = this.minecraft.player.distanceTo(displayTarget);
				float myHp = this.minecraft.player.getHealth() + this.minecraft.player.getAbsorptionAmount();
				float theirHp = health + absorption;
				boolean winning = myHp >= theirHp;
				this.statusColor = winning ? GOOD : DANGER;
				this.statusBadge = Component.literal(String.format(Locale.ROOT, "%.1fm", dist));
			}

			if (Modules.TARGET_INFO_ARMOR.get()) {
				for (EquipmentSlot slot : GEAR) {
					ItemStack stack = displayTarget.getItemBySlot(slot);
					if (!stack.isEmpty()) {
						this.gear.add(stack);
					}
				}
			}
		} else if (preview) {
			this.name = Component.literal("Steve");
			health = 14.0F;
			absorption = 4.0F;
			maxHealth = 20.0F;
			this.statusBadge = Component.literal("3.2m");
			this.statusColor = GOOD;
		} else {
			return false;
		}

		this.healthFraction = Math.clamp(health / maxHealth, 0.0F, 1.0F);
		this.absorptionFraction = Math.clamp(absorption / maxHealth, 0.0F, 1.0F);
		this.smoothHealth.target(this.healthFraction);
		// Ghost bar follows downward slowly to show burst damage, and snaps up immediately on heal.
		if (this.healthFraction > this.ghostHealth.peek()) {
			this.ghostHealth.set(this.healthFraction);
		} else {
			this.ghostHealth.target(this.healthFraction);
		}

		this.healthText = Component.translatable("imtweakin.hud.target.health",
			value(number(health + absorption), healthColor(this.healthFraction)), number(maxHealth));
		this.textX = displayTarget instanceof AbstractClientPlayer ? FACE + 5 : 0;
		int statusW = this.statusBadge == null ? 0 : this.font().width(this.statusBadge) + 6;
		int top = Math.max(this.font().width(this.name) + 8 + statusW + this.font().width(this.healthText), MIN_BAR);
		this.width = Math.max(this.textX + top, this.gear.size() * 17 - 1);
		this.height = FACE + (this.gear.isEmpty() ? 0 : 3 + 16);
		return true;
	}

	private static int healthColor(final float fraction) {
		return fraction > 0.5F ? GOOD : fraction > 0.25F ? WARNING : DANGER;
	}

	/** "7" or "7.5". */
	private static String number(final float value) {
		float rounded = Math.round(value * 2.0F) / 2.0F;
		return rounded == (int) rounded ? Integer.toString((int) rounded) : String.format(Locale.ROOT, "%.1f", rounded);
	}

	/** Picks the living entity under the crosshair within range (matching the configured target filter). */
	private @Nullable LivingEntity pickLookedAt() {
		Entity cameraEntity = this.minecraft.getCameraEntity();
		if (cameraEntity == null || this.minecraft.level == null) {
			return null;
		}

		double range = Modules.TARGET_INFO_RANGE.get();
		Camera mainCam = this.minecraft.gameRenderer.mainCamera();
		Vec3 start = mainCam.position();
		Vector3fc lookF = mainCam.forwardVector();
		Vec3 look = new Vec3(lookF.x(), lookF.y(), lookF.z());
		if (look.lengthSqr() < 1.0E-6) {
			float partialTick = this.minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(true);
			start = cameraEntity.getEyePosition(partialTick);
			look = cameraEntity.getViewVector(partialTick);
		}

		Vec3 end = start.add(look.scale(range));
		BlockHitResult block = this.minecraft.level.clip(new ClipContext(start, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, cameraEntity));
		if (block.getType() != HitResult.Type.MISS) {
			end = block.getLocation();
		}

		AABB area = new AABB(start, end).inflate(1.0);
		EntityHitResult hit = ProjectileUtil.getEntityHitResult(
			cameraEntity, start, end, area,
			entity -> entity instanceof LivingEntity living
				&& !(entity instanceof ArmorStand)
				&& !entity.isSpectator()
				&& entity != cameraEntity
				&& !living.isDeadOrDying()
				&& (this.minecraft.player == null || !entity.isInvisibleTo(this.minecraft.player))
				&& matchesTargetFilter(living),
			start.distanceToSqr(end)
		);
		return hit != null && hit.getEntity() instanceof LivingEntity living ? living : null;
	}

	private static boolean matchesTargetFilter(final LivingEntity entity) {
		boolean isPlayer = entity instanceof Player;
		return switch (Modules.TARGET_INFO_TARGETS.get()) {
			case PLAYERS -> isPlayer;
			case MOBS -> !isPlayer;
			case ALL -> true;
		};
	}

	@Override
	protected float chipAlpha() {
		return this.drawnVis;
	}

	@Override
	protected void draw(final GuiGraphicsExtractor graphics) {
		float vis = this.drawnVis;
		if (vis <= 0.02F) {
			return;
		}

		float slide = (1.0F - vis) * -4.0F;
		graphics.pose().pushMatrix();
		graphics.pose().translate(0.0F, slide);

		if (this.drawnTarget instanceof AbstractClientPlayer player) {
			PlayerFaceExtractor.extractRenderState(graphics, player.getSkin(), 0, 0, FACE);
		}

		this.text(graphics, this.name, this.textX, 1, Theme.fade(VALUE, vis));
		int hpW = this.font().width(this.healthText);
		this.text(graphics, this.healthText, this.width - hpW, 1, Theme.fade(LABEL, vis));
		if (this.statusBadge != null) {
			int sw = this.font().width(this.statusBadge);
			this.text(graphics, this.statusBadge, this.width - hpW - sw - 5, 1, Theme.fade(this.statusColor, vis));
		}

		int barW = this.width - this.textX;
		float hp = this.smoothHealth.get();
		float ghost = this.ghostHealth.get();
		// Track
		Draw.round(graphics, this.textX, BAR_Y, barW, BAR_HEIGHT, Theme.fade(Theme.hudBackgrounds() ? 0x33FFFFFF : 0xA0000000, vis), 2);
		// Trailing damage ghost bar
		int ghostW = Math.round(barW * Math.clamp(ghost, 0.0F, 1.0F));
		if (ghostW > 0) {
			Draw.round(graphics, this.textX, BAR_Y, Math.max(ghostW, BAR_HEIGHT), BAR_HEIGHT, Theme.fade(0xCCFFFFFF, vis), 2);
		}
		// Live health bar
		int fillW = Math.round(barW * Math.clamp(hp, 0.0F, 1.0F));
		if (fillW > 0) {
			Draw.round(graphics, this.textX, BAR_Y, Math.max(fillW, BAR_HEIGHT), BAR_HEIGHT, Theme.fade(healthColor(hp) | 0xFF000000, vis), 2);
		}
		// Golden absorption bar layered on top (2px slim top highlight)
		if (this.absorptionFraction > 0.01F) {
			int absW = Math.round(barW * this.absorptionFraction);
			if (absW > 0) {
				Draw.round(graphics, this.textX, BAR_Y, Math.max(absW, 2), 2, Theme.fade(0xFFF5D142, vis), 1);
			}
		}

		int x = 0;
		for (ItemStack stack : this.gear) {
			graphics.item(stack, x, FACE + 3);
			graphics.itemDecorations(this.font(), stack, x, FACE + 3);
			x += 17;
		}

		graphics.pose().popMatrix();
	}
}
