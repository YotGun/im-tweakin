package dev.yotgun.imtweakin.client.mixin;

import net.minecraft.world.level.chunk.LightChunkGetter;
import net.minecraft.world.level.lighting.LayerLightSectionStorage;
import net.minecraft.world.level.lighting.LightEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Glowing Ores' light needs to tell the client's light engine from the server's, and its section storage. */
@Mixin(LightEngine.class)
public interface LightEngineAccessor {
	@Accessor("chunkSource")
	LightChunkGetter imtweakin$chunkSource();

	@Accessor("storage")
	LayerLightSectionStorage<?> imtweakin$storage();
}
