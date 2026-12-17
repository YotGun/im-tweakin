package dev.yotgun.imtweakin.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.yotgun.imtweakin.client.config.Modules;
import net.minecraft.client.ClientClockManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Time Changer: the client's clocks show the chosen time of day. Client side only: the server keeps its own time, so
 * mobs, crops and beds still follow the real time. The day count is kept so the moon phase does not change.
 */
@Mixin(ClientClockManager.ClientClockInstance.class)
abstract class ClientClockInstanceMixin {
	@ModifyReturnValue(method = "totalTicks", at = @At("RETURN"))
	private long imtweakin$time(final long ticks) {
		return Modules.TIME_CHANGER.enabled() ? Math.floorDiv(ticks, 24000L) * 24000L + (long) Modules.TIME_CHANGER_TIME.get() : ticks;
	}

	@ModifyReturnValue(method = "partialTick", at = @At("RETURN"))
	private float imtweakin$partial(final float partial) {
		return Modules.TIME_CHANGER.enabled() ? 0.0F : partial;
	}
}
