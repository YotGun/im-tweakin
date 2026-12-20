package dev.yotgun.imtweakin.client.mixin;

import dev.yotgun.imtweakin.client.gui.ui.MenuFade;
import net.minecraft.client.renderer.state.gui.*;
import org.spongepowered.asm.mixin.Mixin;
import net.minecraft.client.gui.render.GuiRenderer;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(GuiRenderer.class)
abstract class MenuAtlasMixin {
	@ModifyConstant(method = "submitBlitFromItemAtlas", constant = @Constant(intValue = -1))
	private int imtweakin$fade(int color, GuiItemRenderState item) {
		// The atlas uses premultiplied alpha, so scale RGB along with opacity.
		int channel = Math.round(((MenuFade.ItemOpacity) (Object) item).imtweakin$opacity() * 255);
		return channel * 0x01010101;
	}
}
