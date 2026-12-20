package dev.yotgun.imtweakin.client.mixin;

import dev.yotgun.imtweakin.client.feature.misc.SoundBlocker;
import dev.yotgun.imtweakin.client.feature.survival.MusicTracker;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.client.sounds.SoundManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Sound Blocker: sounds on the list are never played. */
@Mixin(SoundManager.class)
abstract class SoundManagerMixin {
	@Inject(method = "play", at = @At("HEAD"), cancellable = true)
	private void imtweakin$block(final SoundInstance instance, final CallbackInfoReturnable<SoundEngine.PlayResult> cir) {
		if (SoundBlocker.blocks(instance)) {
			cir.setReturnValue(SoundEngine.PlayResult.NOT_STARTED);
			return;
		}
		MusicTracker.onSoundPlayed(instance);
	}

	@Inject(method = "playDelayed", at = @At("HEAD"), cancellable = true)
	private void imtweakin$blockDelayed(final SoundInstance instance, final int delay, final CallbackInfo ci) {
		if (SoundBlocker.blocks(instance)) {
			ci.cancel();
		}
	}
}
