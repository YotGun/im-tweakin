package dev.yotgun.imtweakin.client.mixin;

import dev.yotgun.imtweakin.client.feature.survival.DebugEntries;
import net.minecraft.client.gui.components.debug.DebugScreenEntries;
import net.minecraft.client.gui.components.debug.DebugScreenEntry;
import net.minecraft.core.Registry;
import net.minecraft.core.WritableRegistry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** #75: our F3 entries, registered next to vanilla's so they appear in the Debug Options screen. */
@Mixin(DebugScreenEntries.class)
abstract class DebugScreenEntriesMixin {
	@Inject(method = "bootstrap", at = @At("TAIL"))
	private static void imtweakin$register(final WritableRegistry<DebugScreenEntry> registry, final CallbackInfo ci) {
		Registry.register(registry, DebugEntries.SLIME_CHUNK, new DebugEntries.SlimeChunk());
		Registry.register(registry, DebugEntries.FOOD_STATS, new DebugEntries.FoodStats());
	}
}
