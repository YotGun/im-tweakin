package dev.yotgun.imtweakin.client.mixin;

import dev.yotgun.imtweakin.client.gui.ui.MenuFade;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.renderer.state.gui.*;
import net.minecraft.util.ARGB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(GuiRenderState.class)
abstract class MenuElementMixin {
	@ModifyVariable(method = "addGuiElement", at = @At("HEAD"), argsOnly = true)
	private GuiElementRenderState imtweakin$fade(GuiElementRenderState state) {
		float opacity = MenuFade.opacity();
		if (opacity == 1F) {
			return state;
		}
		return switch (state) {
			case ColoredRectangleRenderState r -> {
				int col1 = MenuFade.color(r.col1());
				int col2 = MenuFade.color(r.col2());
				if (r.pipeline() == GuiPipeline.INVERT || r.pipeline() == GuiPipeline.TEXT_HIGHLIGHT) {
					col1 = ARGB.scaleRGB(col1, opacity);
					col2 = ARGB.scaleRGB(col2, opacity);
				}
				yield new ColoredRectangleRenderState(r.pipeline(), r.textureSetup(), r.pose(),
					r.x0(), r.y0(), r.x1(), r.y1(), col1, col2, r.scissorArea(), r.bounds());
			}
			case BlitRenderState b -> new BlitRenderState(b.pipeline(), b.textureSetup(), b.pose(), b.x0(), b.y0(), b.x1(),
				b.y1(), b.u0(), b.u1(), b.v0(), b.v1(), MenuFade.color(b.color()), b.scissorArea(), b.bounds());
			case TiledBlitRenderState b -> new TiledBlitRenderState(b.pipeline(), b.textureSetup(), b.pose(), b.tileWidth(),
				b.tileHeight(), b.x0(), b.y0(), b.x1(), b.y1(), b.u0(), b.u1(), b.v0(), b.v1(),
				MenuFade.color(b.color()), b.scissorArea(), b.bounds());
			default -> state;
		};
	}
}
