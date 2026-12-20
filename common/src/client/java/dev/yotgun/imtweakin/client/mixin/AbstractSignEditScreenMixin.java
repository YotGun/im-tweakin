package dev.yotgun.imtweakin.client.mixin;

import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.feature.survival.SignCopy;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Unique;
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

	@Unique
	private LocalPlayer imtweakin$author;

	@Inject(method = "<init>(Lnet/minecraft/world/level/block/entity/SignBlockEntity;Lnet/minecraft/world/level/block/entity/SignTextSlot;ZLnet/minecraft/network/chat/Component;)V", at = @At("RETURN"))
	private void imtweakin$opened(CallbackInfo ci) {
		if (Modules.SIGN_COPY.enabled() && Modules.SIGN_COPY_LAST.get()) {
			this.imtweakin$author = Minecraft.getInstance().player;
		}
	}

	@Inject(method = "removed", at = @At("HEAD"))
	private void imtweakin$remember(final CallbackInfo ci) {
		if (this.imtweakin$author != null && this.imtweakin$author == Minecraft.getInstance().player) {
			SignCopy.remember(this.messages);
		}
		this.imtweakin$author = null;
	}
}
