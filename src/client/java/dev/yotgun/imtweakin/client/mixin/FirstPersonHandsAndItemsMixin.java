package dev.yotgun.imtweakin.client.mixin;

import dev.yotgun.imtweakin.client.config.Modules;
import net.minecraft.client.player.FirstPersonHandsAndItems;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Hand View: no lowering and raising of the hands when switching items or after attacking. */
@Mixin(FirstPersonHandsAndItems.class)
abstract class FirstPersonHandsAndItemsMixin {
	@Shadow
	private ItemStack mainHandItem;
	@Shadow
	private ItemStack offHandItem;
	@Shadow
	private float mainHandHeight;
	@Shadow
	private float oMainHandHeight;
	@Shadow
	private float offHandHeight;
	@Shadow
	private float oOffHandHeight;

	@Inject(method = "tick", at = @At("TAIL"))
	private void imtweakin$noEquip(final LocalPlayer player, final CallbackInfo ci) {
		if (!Modules.HELD_ITEMS.enabled() || !Modules.HELD_NO_EQUIP.get() || player.isHandsBusy()) {
			return;
		}

		this.mainHandItem = player.getMainHandItem();
		this.offHandItem = player.getOffhandItem();
		this.mainHandHeight = 1.0F;
		this.oMainHandHeight = 1.0F;
		this.offHandHeight = 1.0F;
		this.oOffHandHeight = 1.0F;
	}
}
