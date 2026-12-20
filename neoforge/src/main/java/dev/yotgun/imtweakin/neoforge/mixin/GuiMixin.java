package dev.yotgun.imtweakin.neoforge.mixin;

import dev.yotgun.imtweakin.neoforge.client.NeoForgeClientPlatform;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.jspecify.annotations.Nullable;

/** NeoForge only: a screen's after-tick hooks run right after it ticks, where Fabric API runs them. */
@Mixin(Gui.class)
abstract class GuiMixin {
	@Shadow
	private @Nullable Screen screen;

	@Inject(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Screen;tick()V", shift = At.Shift.AFTER))
	private void imtweakin$afterScreenTick(final CallbackInfo ci) {
		if (this.screen != null) {
			NeoForgeClientPlatform.afterTick(this.screen);
		}
	}
}
