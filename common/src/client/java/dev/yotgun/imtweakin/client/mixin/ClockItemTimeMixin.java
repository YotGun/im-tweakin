package dev.yotgun.imtweakin.client.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.yotgun.imtweakin.client.feature.render.RealTimeAccess;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.properties.numeric.Time;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;

/** Keeps in-world clock items showing real server time even when cosmetic Time Changer is active. */
@Mixin(Time.class)
abstract class ClockItemTimeMixin {
	@WrapMethod(method = "calculate")
	private float imtweakin$realTime(final ItemStack stack, final ClientLevel level, final int seed, final ItemOwner owner, final Operation<Float> original) {
		RealTimeAccess.enter();
		try {
			return original.call(stack, level, seed, owner);
		} finally {
			RealTimeAccess.exit();
		}
	}
}
