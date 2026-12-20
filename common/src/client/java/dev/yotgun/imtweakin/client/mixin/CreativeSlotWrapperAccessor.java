package dev.yotgun.imtweakin.client.mixin;

import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * The creative inventory tab shows the player's slots through wrappers numbered like the survival inventory
 * screen; the inventory tweaks need the real slot behind them (#51–53).
 */
@Mixin(targets = "net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen$SlotWrapper")
public interface CreativeSlotWrapperAccessor {
	@Accessor("target")
	Slot imtweakin$target();
}
