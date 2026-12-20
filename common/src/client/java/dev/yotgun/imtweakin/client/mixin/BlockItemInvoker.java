package dev.yotgun.imtweakin.client.mixin;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Placement Preview asks the item itself which block it would place (a sign on a wall becomes a wall sign). */
@Mixin(BlockItem.class)
public interface BlockItemInvoker {
	@Invoker("getPlacementState")
	@Nullable BlockState imtweakin$getPlacementState(BlockPlaceContext context);
}
