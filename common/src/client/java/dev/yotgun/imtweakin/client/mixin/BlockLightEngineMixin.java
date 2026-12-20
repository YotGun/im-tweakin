package dev.yotgun.imtweakin.client.mixin;

import dev.yotgun.imtweakin.client.feature.world.OreLight;
import net.minecraft.client.multiplayer.ClientChunkCache;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.BlockLightEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Glowing Ores' light: glowing ores give off light in the client's light engine only. The integrated server's
 * engine (same class, different chunk source) is left alone, so the world and mob spawning don't change.
 */
@Mixin(BlockLightEngine.class)
abstract class BlockLightEngineMixin {
	@Inject(method = "getEmission", at = @At("RETURN"), cancellable = true)
	private void imtweakin$oreLight(final long blockNode, final BlockState state, final CallbackInfoReturnable<Integer> cir) {
		LightEngineAccessor engine = (LightEngineAccessor) (Object) this;
		if (!(engine.imtweakin$chunkSource() instanceof ClientChunkCache)) {
			return;
		}

		int ore = OreLight.emission(state);
		if (ore > cir.getReturnValueI()
			&& ((LayerLightSectionStorageInvoker) engine.imtweakin$storage()).imtweakin$lightOnInSection(SectionPos.blockToSection(blockNode))) {
			cir.setReturnValue(ore);
		}
	}
}
