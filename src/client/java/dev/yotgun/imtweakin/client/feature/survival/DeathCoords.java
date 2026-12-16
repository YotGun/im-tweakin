package dev.yotgun.imtweakin.client.feature.survival;

import dev.yotgun.imtweakin.client.config.Modules;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

/** #63 Death coordinates: a chat message with where you died, and a "Death" waypoint there. */
public final class DeathCoords {
	private static boolean wasDead;

	private DeathCoords() {
	}

	public static void tick(final Minecraft minecraft) {
		LocalPlayer player = minecraft.player;
		boolean dead = player != null && player.isDeadOrDying();
		if (dead && !wasDead && Modules.DEATH_COORDS.enabled() && minecraft.level != null) {
			BlockPos pos = player.blockPosition();
			String dimension = minecraft.level.dimension().identifier().toString();
			if (Modules.DEATH_COORDS_CHAT.get()) {
				minecraft.gui.hud.getChat().addClientSystemMessage(Component.translatable(
					"imtweakin.death_coords.message",
					Waypoints.coordinates(pos).withStyle(ChatFormatting.WHITE),
					Waypoints.dimensionName(dimension)
				).withStyle(ChatFormatting.GRAY));
			}

			if (Modules.DEATH_COORDS_WAYPOINT.get()) {
				Waypoints.setDeath(minecraft, pos, dimension);
			}
		}

		wasDead = dead;
	}
}
