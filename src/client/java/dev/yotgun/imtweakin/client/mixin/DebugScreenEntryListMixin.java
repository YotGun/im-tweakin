package dev.yotgun.imtweakin.client.mixin;

import dev.yotgun.imtweakin.client.config.Modules;
import net.minecraft.client.gui.components.debug.DebugScreenEntries;
import net.minecraft.client.gui.components.debug.DebugScreenEntry;
import net.minecraft.client.gui.components.debug.DebugScreenEntryList;
import net.minecraft.resources.ResourceKey;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Better F3: keep the F3 axis cursor on screen even when the debug screen is closed. */
@Mixin(DebugScreenEntryList.class)
abstract class DebugScreenEntryListMixin {
	@Inject(method = "isCurrentlyEnabled", at = @At("HEAD"), cancellable = true)
	private void imtweakin$alwaysCursor(final ResourceKey<DebugScreenEntry> location, final CallbackInfoReturnable<Boolean> cir) {
		if (location == DebugScreenEntries.THREE_DIMENSIONAL_CROSSHAIR && Modules.BETTER_F3.enabled() && Modules.BETTER_F3_CURSOR.get()) {
			cir.setReturnValue(true);
		}
	}
}
