package dev.yotgun.imtweakin.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.yotgun.imtweakin.client.config.Choices.WeatherMode;
import dev.yotgun.imtweakin.client.config.Modules;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Weather Changer: the client world looks clear, rainy or stormy while gameplay checks like {@code isRaining()}
 * (used by Riptide tridents) still observe the real server weather.
 */
@Mixin(Level.class)
abstract class LevelWeatherMixin {
	@Shadow
	protected float rainLevel;

	@Shadow
	protected float thunderLevel;

	@Shadow
	public abstract boolean canHaveWeather();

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

		return Modules.WEATHER_CHANGER_WEATHER.get() == WeatherMode.THUNDER ? 1.0F : 0.0F;
	}

	@ModifyReturnValue(method = "isRaining", at = @At("RETURN"))
	private boolean imtweakin$realIsRaining(final boolean raining) {
		if (!imtweakin$changed()) {
			return raining;
		}

		return this.canHaveWeather() && this.rainLevel > 0.2F;
	}

	@ModifyReturnValue(method = "isThundering", at = @At("RETURN"))
	private boolean imtweakin$realIsThundering(final boolean thundering) {
		if (!imtweakin$changed()) {
			return thundering;
		}

		return this.canHaveWeather() && (this.thunderLevel * this.rainLevel) > 0.9F;
	}

	private boolean imtweakin$changed() {
		return Modules.WEATHER_CHANGER.enabled() && (Object) this instanceof ClientLevel && this.canHaveWeather();
	}
}
