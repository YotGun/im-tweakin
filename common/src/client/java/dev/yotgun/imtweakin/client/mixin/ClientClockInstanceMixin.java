package dev.yotgun.imtweakin.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.feature.render.RealTimeAccess;
import net.minecraft.client.ClientClockManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Time Changer: the client's sky and lighting show the chosen time of day while {@link RealTimeAccess} lets
 * ClockHud and in-world clock items continue showing real server time.
 */
@Mixin(ClientClockManager.ClientClockInstance.class)
abstract class ClientClockInstanceMixin {
	@ModifyReturnValue(method = "totalTicks", at = @At("RETURN"))
	private long imtweakin$time(final long ticks) {
		if (!Modules.TIME_CHANGER.enabled() || RealTimeAccess.isReadingRealTime()) {
			return ticks;
		}
		return Math.floorDiv(ticks, 24000L) * 24000L + (long) Modules.TIME_CHANGER_TIME.get();
	}

	@ModifyReturnValue(method = "partialTick", at = @At("RETURN"))
	private float imtweakin$partial(final float partial) {
		return Modules.TIME_CHANGER.enabled() && !RealTimeAccess.isReadingRealTime() ? 0.0F : partial;
	}
}
