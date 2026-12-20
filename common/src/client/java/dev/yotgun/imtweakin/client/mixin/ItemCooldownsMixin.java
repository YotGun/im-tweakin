package dev.yotgun.imtweakin.client.mixin;

import dev.yotgun.imtweakin.client.feature.CooldownDurations;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemCooldowns;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keeps the length of each cooldown so the pearl and shield HUDs can show seconds left (#23, #24). */
@Mixin(ItemCooldowns.class)
abstract class ItemCooldownsMixin implements CooldownDurations {
	@Unique
	private final Map<Identifier, Integer> imtweakin$durations = new HashMap<>();

	@Inject(method = "addCooldown(Lnet/minecraft/resources/Identifier;I)V", at = @At("HEAD"))
	private void imtweakin$rememberDuration(final Identifier group, final int time, final CallbackInfo ci) {
		this.imtweakin$durations.put(group, time);
	}

	@Override
	public int imtweakin$duration(final Identifier group) {
		return this.imtweakin$durations.getOrDefault(group, 0);
	}
}
