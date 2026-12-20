package dev.yotgun.imtweakin.client.mixin;

import net.minecraft.client.renderer.item.ItemStackRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ItemStackRenderState.class)
public interface ItemStackRenderStateAccessor {
	@Accessor("layers")
	ItemStackRenderState.LayerRenderState[] imtweakin$layers();

	@Accessor("activeLayerCount")
	int imtweakin$activeLayerCount();

	@Accessor("activeLayerCount")
	void imtweakin$setActiveLayerCount(int count);
}
