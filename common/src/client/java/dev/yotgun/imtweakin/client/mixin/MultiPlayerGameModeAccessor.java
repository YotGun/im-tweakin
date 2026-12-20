package dev.yotgun.imtweakin.client.mixin;

import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** WAILA: the block being mined and how far along it is. */
@Mixin(MultiPlayerGameMode.class)
public interface MultiPlayerGameModeAccessor {
	@Accessor("destroyBlockPos")
	BlockPos imtweakin$destroyBlockPos();

	@Accessor("destroyProgress")
	float imtweakin$destroyProgress();
}
