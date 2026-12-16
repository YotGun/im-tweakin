package dev.yotgun.imtweakin.client.feature.survival;

import dev.yotgun.imtweakin.client.config.Modules;
import net.minecraft.client.Minecraft;
import net.minecraft.util.ARGB;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;

/**
 * #66 Entity outlines: the vanilla glowing outline (as from a spectral arrow) on dropped items, players, hostile
 * or passive mobs. Players use their team colour, like vanilla glowing.
 */
public final class EntityOutlines {
	private static final int ITEM = 0xFFFFFFFF;
	private static final int HOSTILE = 0xFFFF5555;
	private static final int PASSIVE = 0xFF55FF55;

	private EntityOutlines() {
	}

	/** The outline colour for an entity, or 0 for none. */
	public static int color(final Entity entity) {
		if (!Modules.ENTITY_OUTLINES.enabled()) {
			return 0;
		}

		if (entity instanceof ItemEntity) {
			return Modules.ENTITY_OUTLINES_ITEMS.get() ? ITEM : 0;
		}

		if (entity instanceof Player) {
			return Modules.ENTITY_OUTLINES_PLAYERS.get() && entity != Minecraft.getInstance().player ? ARGB.opaque(entity.getTeamColor()) : 0;
		}

		if (entity instanceof Enemy) {
			return Modules.ENTITY_OUTLINES_HOSTILE.get() ? HOSTILE : 0;
		}

		if (entity instanceof Mob) {
			return Modules.ENTITY_OUTLINES_PASSIVE.get() ? PASSIVE : 0;
		}

		return 0;
	}
}
