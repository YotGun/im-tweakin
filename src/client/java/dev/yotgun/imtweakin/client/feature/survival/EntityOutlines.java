package dev.yotgun.imtweakin.client.feature.survival;

import dev.yotgun.imtweakin.client.config.Modules;
import net.minecraft.client.Minecraft;
import net.minecraft.util.ARGB;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.hoglin.Hoglin;
import net.minecraft.world.entity.player.Player;

/**
 * #66 Entity outlines: the vanilla glowing outline (as from a spectral arrow) on dropped items, players, hostile
 * or passive mobs. Players use their team colour, like vanilla glowing, and invisible players are never revealed.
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
			Minecraft minecraft = Minecraft.getInstance();
			if (!Modules.ENTITY_OUTLINES_PLAYERS.get() || entity == minecraft.player || entity.isInvisibleTo(minecraft.player)) {
				return 0;
			}
			return ARGB.opaque(entity.getTeamColor());
		}

		if (entity instanceof Enemy || entity instanceof Hoglin) {
			return Modules.ENTITY_OUTLINES_HOSTILE.get() ? HOSTILE : 0;
		}

		if (entity instanceof Mob) {
			return Modules.ENTITY_OUTLINES_PASSIVE.get() ? PASSIVE : 0;
		}

		return 0;
	}
}
