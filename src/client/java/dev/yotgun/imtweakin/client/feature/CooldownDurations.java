package dev.yotgun.imtweakin.client.feature;

import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemCooldowns;

/**
 * Added to {@link ItemCooldowns} by a mixin. Vanilla only exposes how far through a cooldown is; this keeps
 * how long each one was, so the cooldown HUD can show seconds left.
 */
public interface CooldownDurations {
	/** Length in ticks of the latest cooldown started for {@code group}, or 0 if none was seen. */
	int imtweakin$duration(Identifier group);

	static int of(final ItemCooldowns cooldowns, final Identifier group) {
		return ((CooldownDurations) cooldowns).imtweakin$duration(group);
	}
}
