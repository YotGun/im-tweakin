package dev.yotgun.imtweakin.client.mixin;

import dev.yotgun.imtweakin.client.feature.inventory.SlotLocks;
import dev.yotgun.imtweakin.client.feature.inventory.Slots;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.world.inventory.ContainerInput;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Item Lock (#53) in the creative inventory, which handles slot clicks itself instead of using the survival code. */
@Mixin(CreativeModeInventoryScreen.class)
abstract class CreativeModeInventoryScreenMixin {
	@Inject(method = "slotClicked", at = @At("HEAD"), cancellable = true)
	private void imtweakin$lockedSlot(final @Nullable SlotWidget slotWidget, final int slotId, final int button, final ContainerInput input, final CallbackInfo ci) {
		CreativeModeInventoryScreen screen = (CreativeModeInventoryScreen) (Object) this;
		int id = slotWidget != null ? Slots.menuIndex(screen.getMenu(), slotWidget.slot()) : slotId;
		if (SlotLocks.blocksClick(screen.getMenu(), id, button, input)) {
			ci.cancel();
		}
	}

	@Inject(method = "slotClicked", at = @At("TAIL"))
	private void imtweakin$lockFollows(final @Nullable SlotWidget slotWidget, final int slotId, final int button, final ContainerInput input, final CallbackInfo ci) {
		SlotLocks.afterClick(net.minecraft.client.Minecraft.getInstance().player);
	}
}
