package dev.yotgun.imtweakin.client.mixin;

import dev.yotgun.imtweakin.client.feature.inventory.ContainerSearch;
import dev.yotgun.imtweakin.client.feature.inventory.MouseTweaks;
import dev.yotgun.imtweakin.client.feature.inventory.SlotLocks;
import dev.yotgun.imtweakin.client.feature.inventory.Slots;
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
 * Inventory tweaks inside container screens: the split-stack double-click fixes (#52, always on), mouse tweaks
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

	/** Whether the last click was made with Shift held, so Shift+Double-Click "move all" still works. */
	@Unique
	private boolean imtweakin$lastClickShift;

	@Unique
	private boolean imtweakin$previousClickShift;

	protected AbstractContainerScreenMixin(final Component title) {
		super(title);
	}

	@Inject(method = "mouseClicked", at = @At("HEAD"))
	private void imtweakin$pressed(final MouseButtonEvent event, final boolean doubleClick, final CallbackInfoReturnable<Boolean> cir) {
		this.imtweakin$previousClickShift = this.imtweakin$lastClickShift;
		this.imtweakin$lastClickShift = event.hasShiftDown();
		MouseTweaks.pressed((AbstractContainerScreen<?>) (Object) this, event);
	}

	/**
	 * Bug fixes for split stacks. Vanilla counts any two quick clicks on the same slot as a double-click, and a
	 * double-click gathers every stack of that item:
	 * <ul>
	 *   <li>Shift: after splitting a stack and placing half of it with a click, a quick shift-click on that half
	 *       moved both halves. Now the shift version only counts if the first click had Shift held too, keeping
	 *       vanilla's hold-item Shift+Double-Click "move all stacks" working.</li>
	 *   <li>Pick up: after placing half of a split stack with a click, quickly clicking it again to pick it back up
	 *       gathered the whole stack onto the cursor. A real double-click picks a stack up with the first click and
	 *       gathers with the second, so the cursor is never empty at the second click; now that is required.</li>
	 * </ul>
	 */
	@Inject(method = "mouseClicked", at = @At(value = "FIELD", target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;doubleclick:Z", opcode = Opcodes.PUTFIELD, shift = At.Shift.AFTER))
	private void imtweakin$fixSplitStackDoubleClick(final MouseButtonEvent event, final boolean doubleClick, final CallbackInfoReturnable<Boolean> cir) {
		if (!this.doubleclick) {
			return;
		}

		if (event.hasShiftDown() ? !this.imtweakin$previousClickShift : this.menu.getCarried().isEmpty()) {
			this.doubleclick = false;
		}
	}

	@Inject(method = "mouseReleased", at = @At("HEAD"))
	private void imtweakin$release(final CallbackInfoReturnable<Boolean> cir) {
		MouseTweaks.clear();
	}

	@Inject(method = "mouseDragged", at = @At("HEAD"), cancellable = true)
	private void imtweakin$dragged(final MouseButtonEvent event, final double dx, final double dy, final CallbackInfoReturnable<Boolean> cir) {
		if (MouseTweaks.dragged((AbstractContainerScreen<?>) (Object) this, event)) {
			cir.setReturnValue(true);
		}
	}

	@Inject(method = "slotClicked", at = @At("HEAD"), cancellable = true)
	private void imtweakin$lockedSlot(final @Nullable SlotWidget slotWidget, final int slotId, final int button, final ContainerInput input, final CallbackInfo ci) {
		int id = slotWidget != null ? Slots.menuIndex(this.menu, slotWidget.slot()) : slotId;
		if (SlotLocks.blocksClick(this.menu, id, button, input)) {
			ci.cancel();
		}
	}

	@Inject(method = "onClose", at = @At("HEAD"), cancellable = true)
	private void imtweakin$lockedItemWouldDrop(final CallbackInfo ci) {
		if (SlotLocks.blocksClose(this.menu, this.minecraft.player)) {
			ci.cancel();
		}
	}

	@Inject(method = "extractSlots", at = @At("TAIL"))
	private void imtweakin$slotOverlays(final GuiGraphicsExtractor graphics, final CallbackInfo ci) {
		ContainerSearch.extract(graphics, this.menu, this.leftPos, this.topPos);
		SlotLocks.extract(graphics, this.menu, this.leftPos, this.topPos);
	}
}
