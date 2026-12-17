package dev.yotgun.imtweakin.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.yotgun.imtweakin.client.config.Modules;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.component.SwingAnimation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Hand View: a faster or slower swing for your own hand. Only the animation changes, not attack timing. */
@Mixin(LivingEntity.class)
abstract class LivingEntitySwingMixin {
	@ModifyReturnValue(method = "getModifiedSwingDuration", at = @At("RETURN"))
	private int imtweakin$swingSpeed(final int duration, final SwingAnimation animation) {
		if ((Object) this != Minecraft.getInstance().player || !Modules.HELD_ITEMS.enabled()) {
			return duration;
		}

		double speed = Modules.HELD_SWING_SPEED.get();
		return speed == 1.0 ? duration : Math.max(1, (int) Math.round(duration / speed));
	}
}
