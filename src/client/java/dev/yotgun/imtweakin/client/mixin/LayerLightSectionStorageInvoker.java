package dev.yotgun.imtweakin.client.mixin;

import net.minecraft.world.level.lighting.LayerLightSectionStorage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Ore light only shines in sections that have light switched on, the same check vanilla emission makes. */
@Mixin(LayerLightSectionStorage.class)
public interface LayerLightSectionStorageInvoker {
	@Invoker("lightOnInSection")
	boolean imtweakin$lightOnInSection(long sectionNode);
}
