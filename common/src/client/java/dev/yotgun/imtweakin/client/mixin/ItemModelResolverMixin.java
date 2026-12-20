package dev.yotgun.imtweakin.client.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.yotgun.imtweakin.client.feature.TotemAnimation;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;

/** Totem Animation (2): draws the totem item as the chosen player when the animation uses a player model. */
@Mixin(ItemModelResolver.class)
abstract class ItemModelResolverMixin {
	@WrapMethod(method = "appendItemLayers")
	private void imtweakin$totemDoll(
		final ItemStackRenderState output, final ItemStack item, final ItemDisplayContext displayContext,
		final @Nullable Level level, final @Nullable ItemOwner owner, final int seed, final Operation<Void> original
	) {
		if (!TotemAnimation.replacesItem(item)) {
			original.call(output, item, displayContext, level, owner, seed);
			return;
		}

		ItemStackRenderStateAccessor layers = (ItemStackRenderStateAccessor) output;
		int first = layers.imtweakin$activeLayerCount();
		original.call(output, item, displayContext, level, owner, seed);
		if (layers.imtweakin$activeLayerCount() <= first) {
			return;
		}
		// Keep the first layer's transforms from the totem's model (resource packs included), draw one player doll
		// instead, and drop any extra layers from multi-layer resource-pack models so the doll isn't duplicated.
		ItemStackRenderState.LayerRenderState layer = layers.imtweakin$layers()[first];
		layer.setupSpecialModel(TotemAnimation.Doll.INSTANCE, displayContext);
		if (displayContext.firstPerson()) {
			// Held upright and facing you, instead of side-on and tilted like a flat item.
			layer.setItemTransform(TotemAnimation.Doll.FIRST_PERSON);
		}

		layer.setExtents(TotemAnimation.Doll::extents);
		layer.setFoilType(ItemStackRenderState.FoilType.NONE);
		if (layers.imtweakin$activeLayerCount() > first + 1) {
			layers.imtweakin$setActiveLayerCount(first + 1);
		}

		// The skin may still be downloading, or change; stop the inventory from caching an old picture.
		output.setAnimated();
	}
}
