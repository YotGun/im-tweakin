package dev.yotgun.imtweakin.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.yotgun.imtweakin.client.feature.survival.UnfocusedSound;
import net.minecraft.client.sounds.SoundEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Mute When Unfocused (72): lowers every sound while the window is in the background. */
@Mixin(SoundEngine.class)
abstract class SoundEngineMixin {
	@ModifyReturnValue(method = "calculateVolume(FLnet/minecraft/sounds/SoundSource;)F", at = @At("RETURN"))
	private float imtweakin$unfocused(final float volume) {
		return volume * UnfocusedSound.factor();
	}
}
