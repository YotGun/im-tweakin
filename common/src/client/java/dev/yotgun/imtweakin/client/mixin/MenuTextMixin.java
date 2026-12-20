package dev.yotgun.imtweakin.client.mixin;

import dev.yotgun.imtweakin.client.gui.ui.MenuFade;
import net.minecraft.client.renderer.state.gui.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(GuiTextRenderState.class)
abstract class MenuTextMixin {
	@ModifyVariable(method = "<init>", at = @At("HEAD"), argsOnly = true, ordinal = 2)
	private static int imtweakin$fade(int color) {
		return MenuFade.color(color);
	}
}
