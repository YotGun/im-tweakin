package dev.yotgun.imtweakin.client.feature.render;

import dev.yotgun.imtweakin.client.config.Modules;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.BlockEntityTypes;

/** No Render (from Meteor): world things that can be hidden. Only changes what this client draws. */
public final class NoRender {
	private NoRender() {
	}

	public static boolean hides(final Entity entity) {
		if (!Modules.NO_RENDER.enabled()) {
			return false;
		}

		EntityType<?> type = entity.getType();
		return type == EntityTypes.FALLING_BLOCK && Modules.NO_RENDER_FALLING_BLOCKS.get()
			|| type == EntityTypes.FIREWORK_ROCKET && Modules.NO_RENDER_FIREWORKS.get()
			|| type == EntityTypes.EXPERIENCE_ORB && Modules.NO_RENDER_XP_ORBS.get()
			|| type == EntityTypes.ARMOR_STAND && Modules.NO_RENDER_ARMOR_STANDS.get()
			|| Modules.NO_RENDER_DEAD_MOBS.get() && entity instanceof LivingEntity living && living.isDeadOrDying()
				&& entity != Minecraft.getInstance().getCameraEntity();
	}

	public static boolean hidesSignText() {
		return Modules.NO_RENDER.enabled() && Modules.NO_RENDER_SIGN_TEXT.get();
	}

	public static boolean hides(final BlockEntity blockEntity) {
		if (!Modules.NO_RENDER.enabled()) {
			return false;
		}

		BlockEntityType<?> type = blockEntity.getType();
		return type == BlockEntityTypes.BEACON && Modules.NO_RENDER_BEACON_BEAMS.get()
			|| type == BlockEntityTypes.ENCHANTING_TABLE && Modules.NO_RENDER_ENCHANTING_BOOK.get()
			|| (type == BlockEntityTypes.MOB_SPAWNER || type == BlockEntityTypes.TRIAL_SPAWNER) && Modules.NO_RENDER_SPAWNER_MOB.get();
	}
}
