package dev.yotgun.imtweakin.client.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.yotgun.imtweakin.client.feature.misc.NameProtect;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.MouseButtonEvent;
import org.spongepowered.asm.mixin.Mixin;

/** Name Protect: bypasses text replacement inside EditBox so cursor, scroll and selection positions never desync. */
@Mixin(EditBox.class)
abstract class EditBoxMixin {
	@WrapMethod(method = "extractWidgetRenderState")
	private void imtweakin$render(GuiGraphicsExtractor graphics, Operation<Void> original) {
		NameProtect.enterBypass();
		try {
			original.call(graphics);
		} finally {
			NameProtect.exitBypass();
		}
	}

	@WrapMethod(method = "findClickedPositionInText")
	private int imtweakin$click(MouseButtonEvent event, Operation<Integer> original) {
		NameProtect.enterBypass();
		try {
			return original.call(event);
		} finally {
			NameProtect.exitBypass();
		}
	}

	@WrapMethod(method = "setHighlightPos")
	private void imtweakin$highlightPos(int pos, Operation<Void> original) {
		NameProtect.enterBypass();
		try {
			original.call(pos);
		} finally {
			NameProtect.exitBypass();
		}
	}

	@WrapMethod(method = "updateTextPosition")
	private void imtweakin$textPos(Operation<Void> original) {
		NameProtect.enterBypass();
		try {
			original.call();
		} finally {
			NameProtect.exitBypass();
		}
	}

	@WrapMethod(method = "canChangeValueTo")
	private boolean imtweakin$canChange(String value, Operation<Boolean> original) {
		NameProtect.enterBypass();
		try {
			return original.call(value);
		} finally {
			NameProtect.exitBypass();
		}
	}

	@WrapMethod(method = "getScreenX")
	private int imtweakin$screenX(int index, Operation<Integer> original) {
		NameProtect.enterBypass();
		try {
			return original.call(index);
		} finally {
			NameProtect.exitBypass();
		}
	}
}
