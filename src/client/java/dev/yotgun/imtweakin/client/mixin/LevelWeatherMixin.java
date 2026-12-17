package dev.yotgun.imtweakin.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.yotgun.imtweakin.client.config.Modules;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Weather Changer: the client world looks clear, rainy or stormy. Only the client's level is changed; the integrated
 * server's level is left alone, so the real weather (and anything it affects) is unchanged.
 */
@Mixin(Level.class)
abstract class LevelWeatherMixin {
	@ModifyReturnValue(method = "getRainLevel", at = @At("RETURN"))
	private float imtweakin$rain(final float rain) {
		if (!imtweakin$changed()) {
			return rain;
		}

		return switch (Modules.WEATHER_CHANGER_WEATHER.get()) {
			case CLEAR -> 0.0F;
			case RAIN, THUNDER -> 1.0F;
		};
	}

	@ModifyReturnValue(method = "getThunderLevel", at = @At("RETURN"))
	private float imtweakin$thunder(final float thunder) {
		if (!imtweakin$changed()) {
			return thunder;
		}

		return Modules.WEATHER_CHANGER_WEATHER.get() == dev.yotgun.imtweakin.client.config.Choices.WeatherMode.THUNDER ? 1.0F : 0.0F;
	}

	private boolean imtweakin$changed() {
		return Modules.WEATHER_CHANGER.enabled() && (Object) this instanceof ClientLevel && ((Level) (Object) this).canHaveWeather();
	}
}
