package dev.yotgun.imtweakin.client.mixin;

import dev.yotgun.imtweakin.client.feature.cheat.BlockHighlights;
import dev.yotgun.imtweakin.client.feature.world.OreLight;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A block placed or broken on the client: Glowing Ores' light lights up or goes dark straight away, and Block
 * Highlights adds or drops its box.
 */
@Mixin(LevelChunk.class)
abstract class LevelChunkMixin {
	@Shadow
	@Final
	private Level level;

	@Inject(method = "setBlockState", at = @At("RETURN"))
	private void imtweakin$oreLight(final BlockPos pos, final BlockState state, final int flags, final CallbackInfoReturnable<BlockState> cir) {
		BlockState before = cir.getReturnValue();
		if (before != null && this.level instanceof ClientLevel client) {
			OreLight.blockChanged(client, pos, before, state);
			BlockHighlights.blockChanged(client, pos, before, state);
		}
	}
}
