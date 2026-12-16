package dev.yotgun.imtweakin.client.mixin;

import dev.yotgun.imtweakin.client.feature.CombatTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Counts clicks for the CPS display (#26, #27). Only clicks in game count, not clicks in menus. */
@Mixin(MouseHandler.class)
abstract class MouseHandlerMixin {
	@Shadow
	@Final
	private Minecraft minecraft;

	@Inject(method = "onButton", at = @At("HEAD"))
	private void imtweakin$countClick(final long handle, final MouseButtonInfo button, final int action, final CallbackInfo ci) {
		if (action == 1 && handle == this.minecraft.getWindow().handle() && this.minecraft.gui.screen() == null && this.minecraft.gui.overlay() == null) {
			CombatTracker.click(button.button());
		}
	}
}
