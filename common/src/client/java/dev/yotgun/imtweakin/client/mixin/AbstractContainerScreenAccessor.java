package dev.yotgun.imtweakin.client.mixin;

import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Where a container screen is drawn and which slot the mouse is over, for the inventory tweaks (#49–60). */
@Mixin(AbstractContainerScreen.class)
public interface AbstractContainerScreenAccessor {
	@Accessor("leftPos")
	int imtweakin$leftPos();

	@Accessor("topPos")
	int imtweakin$topPos();

	@Accessor("imageWidth")
	int imtweakin$imageWidth();

	@Accessor("imageHeight")
	int imtweakin$imageHeight();

	@Invoker("getHoveredSlot")
	@Nullable SlotWidget imtweakin$hoveredSlot();
}
