package dev.yotgun.imtweakin.client.mixin;

import dev.yotgun.imtweakin.client.feature.misc.NameProtect;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.MouseButtonEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Name Protect: bypasses text replacement inside EditBox so cursor and selection positions never desync. */
@Mixin(EditBox.class)
abstract class EditBoxMixin {
	@Inject(method = "extractWidgetRenderState", at = @At("HEAD"))
	private void imtweakin$enterRenderBypass(final GuiGraphicsExtractor graphics, final CallbackInfo ci) {
		NameProtect.enterBypass();
	}

	@Inject(method = "extractWidgetRenderState", at = @At("RETURN"))
	private void imtweakin$exitRenderBypass(final GuiGraphicsExtractor graphics, final CallbackInfo ci) {
		NameProtect.exitBypass();
	}

	@Inject(method = "findClickedPositionInText", at = @At("HEAD"))
	private void imtweakin$enterClickBypass(final MouseButtonEvent event, final CallbackInfoReturnable<Integer> cir) {
		NameProtect.enterBypass();
	}

	@Inject(method = "findClickedPositionInText", at = @At("RETURN"))
	private void imtweakin$exitClickBypass(final MouseButtonEvent event, final CallbackInfoReturnable<Integer> cir) {
		NameProtect.exitBypass();
	}
}
