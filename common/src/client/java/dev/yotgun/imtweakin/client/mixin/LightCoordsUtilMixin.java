package dev.yotgun.imtweakin.client.mixin;

import dev.yotgun.imtweakin.client.feature.cheat.Xray;
import dev.yotgun.imtweakin.client.feature.world.DynamicLighting;
import net.minecraft.core.BlockPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.BlockAndLightGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Xray: everything is fully lit, so ores deep in the ground (where there is no light at all) can be seen.
 * Dynamic Lighting: blends smooth 240-step fractional block light from held/dropped/entity light sources.
 */
@Mixin(LightCoordsUtil.class)
abstract class LightCoordsUtilMixin {
	@Inject(
		method = "getLightCoords(Lnet/minecraft/util/LightCoordsUtil$BrightnessGetter;Lnet/minecraft/world/level/BlockAndLightGetter;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;)I",
		at = @At("HEAD"),
		cancellable = true
	)
	private static void imtweakin$xrayFullBright(
		final LightCoordsUtil.BrightnessGetter brightness, final BlockAndLightGetter level, final BlockState state, final BlockPos pos,
		final CallbackInfoReturnable<Integer> cir
	) {
		if (Xray.active()) {
			cir.setReturnValue(LightCoordsUtil.FULL_BRIGHT);
		}
	}

	@Inject(
		method = "getLightCoords(Lnet/minecraft/util/LightCoordsUtil$BrightnessGetter;Lnet/minecraft/world/level/BlockAndLightGetter;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;)I",
		at = @At("RETURN"),
		cancellable = true
	)
	private static void imtweakin$smoothDynamicLight(
		final LightCoordsUtil.BrightnessGetter brightness, final BlockAndLightGetter level, final BlockState state, final BlockPos pos,
		final CallbackInfoReturnable<Integer> cir
	) {
		if (!DynamicLighting.active()) {
			return;
		}
		int dyn240 = DynamicLighting.smoothBlockLightAt(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
		if (dyn240 <= 0) {
			return;
		}
		int packed = cir.getReturnValueI();
		if (dyn240 > LightCoordsUtil.smoothBlock(packed)) {
			cir.setReturnValue(LightCoordsUtil.smoothPack(dyn240, LightCoordsUtil.smoothSky(packed)));
		}
	}
}
