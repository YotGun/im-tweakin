package dev.yotgun.imtweakin.client.mixin;

import dev.yotgun.imtweakin.client.feature.survival.SignCopy;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignTextSlot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Sign Copy: a newly placed sign is written straight away instead of opening the sign editor. */
@Mixin(LocalPlayer.class)
abstract class LocalPlayerSignMixin {
	@Inject(method = "openTextEdit", at = @At("HEAD"), cancellable = true)
	private void imtweakin$autoWrite(final SignBlockEntity sign, final SignTextSlot slot, final CallbackInfo ci) {
		if (SignCopy.autoWrite(sign, slot)) {
			ci.cancel();
		}
	}
}
