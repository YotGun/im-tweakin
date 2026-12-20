package dev.yotgun.imtweakin.client.mixin;

import dev.yotgun.imtweakin.client.feature.cheat.BoatFly;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Boat Fly: the steered boat moves the way Boat Fly says instead. */
@Mixin(AbstractBoat.class)
abstract class AbstractBoatMixin {
	@ModifyArg(
		method = "tick",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/vehicle/boat/AbstractBoat;move(Lnet/minecraft/world/entity/MoverType;Lnet/minecraft/world/phys/Vec3;)V"),
		index = 1
	)
	private Vec3 imtweakin$boatFly(final Vec3 movement) {
		return BoatFly.movement((AbstractBoat) (Object) this, movement);
	}
}
