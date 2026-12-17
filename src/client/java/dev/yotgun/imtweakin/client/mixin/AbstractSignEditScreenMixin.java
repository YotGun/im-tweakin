package dev.yotgun.imtweakin.client.mixin;

import dev.yotgun.imtweakin.client.feature.survival.SignCopy;
import net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Sign Copy: remembers the last sign written by hand, which Copy Last Sign then places on new signs. */
@Mixin(AbstractSignEditScreen.class)
abstract class AbstractSignEditScreenMixin {
	@Shadow
	@Final
	private String[] messages;

	@Inject(method = "removed", at = @At("HEAD"))
	private void imtweakin$remember(final CallbackInfo ci) {
		SignCopy.remember(this.messages);
	}
}
