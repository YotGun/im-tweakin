package dev.yotgun.imtweakin.client.mixin;

import dev.yotgun.imtweakin.client.gui.ui.MenuFade;
import net.minecraft.client.renderer.state.gui.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(GuiItemRenderState.class)
abstract class MenuItemMixin implements MenuFade.ItemOpacity {
	@Unique private final float imtweakin$fade = MenuFade.opacity();

	@Override
	public float imtweakin$opacity() {
		return imtweakin$fade;
	}
}
