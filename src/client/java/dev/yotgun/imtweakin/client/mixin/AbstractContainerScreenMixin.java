package dev.yotgun.imtweakin.client.mixin;

import dev.yotgun.imtweakin.client.feature.inventory.ContainerSearch;
import dev.yotgun.imtweakin.client.feature.inventory.MouseTweaks;
import dev.yotgun.imtweakin.client.feature.inventory.SlotLocks;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import org.jspecify.annotations.Nullable;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Inventory tweaks inside container screens: the split-stack shift-click fix (#52, always on), mouse tweaks
 * (#52), slot locks (#53) and the search and lock overlays (#53, #59).
 */
@Mixin(AbstractContainerScreen.class)
abstract class AbstractContainerScreenMixin<T extends AbstractContainerMenu> extends Screen {
	@Shadow
	private boolean doubleclick;

	@Shadow
	@Final
	protected T menu;

	@Shadow
	protected int leftPos;

	@Shadow
	protected int topPos;

	/** Whether the last click was a shift-click with an empty cursor, i.e. a real "move this stack" click. */
	@Unique
	private boolean imtweakin$lastClickMoved;

	@Unique
	private boolean imtweakin$previousClickMoved;

	protected AbstractContainerScreenMixin(final Component title) {
		super(title);
	}

	@Inject(method = "mouseClicked", at = @At("HEAD"))
	private void imtweakin$pressed(final MouseButtonEvent event, final boolean doubleClick, final CallbackInfoReturnable<Boolean> cir) {
		this.imtweakin$previousClickMoved = this.imtweakin$lastClickMoved;
		this.imtweakin$lastClickMoved = event.hasShiftDown() && this.menu.getCarried().isEmpty();
		MouseTweaks.pressed((AbstractContainerScreen<?>) (Object) this, event);
	}

	/**
	 * Bug fix: shift + double-click moves every stack of that item, and vanilla counts any two quick clicks on
	 * the same slot as a double-click. So after splitting a stack and placing half of it with a click, a quick
	 * shift-click on that half moved both halves. Now the shift version only counts if the first click was a
	 * shift-click too.
	 */
	@Inject(method = "mouseClicked", at = @At(value = "FIELD", target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;doubleclick:Z", opcode = Opcodes.PUTFIELD, shift = At.Shift.AFTER))
	private void imtweakin$fixSplitStackShiftClick(final MouseButtonEvent event, final boolean doubleClick, final CallbackInfoReturnable<Boolean> cir) {
		if (this.doubleclick && event.hasShiftDown() && !this.imtweakin$previousClickMoved) {
			this.doubleclick = false;
		}
	}

	@Inject(method = "mouseDragged", at = @At("HEAD"), cancellable = true)
	private void imtweakin$dragged(final MouseButtonEvent event, final double dx, final double dy, final CallbackInfoReturnable<Boolean> cir) {
		if (MouseTweaks.dragged((AbstractContainerScreen<?>) (Object) this, event)) {
			cir.setReturnValue(true);
		}
	}

	@Inject(method = "slotClicked", at = @At("HEAD"), cancellable = true)
	private void imtweakin$lockedSlot(final @Nullable SlotWidget slotWidget, final int slotId, final int button, final ContainerInput input, final CallbackInfo ci) {
		int id = slotWidget != null ? slotWidget.slot().index : slotId;
		if (SlotLocks.blocksClick(this.menu, id, button, input)) {
			ci.cancel();
		}
	}

	@Inject(method = "extractSlots", at = @At("TAIL"))
	private void imtweakin$slotOverlays(final GuiGraphicsExtractor graphics, final CallbackInfo ci) {
		ContainerSearch.extract(graphics, this.menu, this.leftPos, this.topPos);
		SlotLocks.extract(graphics, this.menu, this.leftPos, this.topPos);
	}
}
