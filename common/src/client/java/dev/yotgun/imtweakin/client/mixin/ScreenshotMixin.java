package dev.yotgun.imtweakin.client.mixin;

import dev.yotgun.imtweakin.client.feature.survival.ScreenshotManager;
import java.io.File;
import java.util.function.Consumer;
import net.minecraft.client.Screenshot;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Hooks newly saved screenshots so Screenshot Manager can copy them to clipboard or open the editor. */
@Mixin(Screenshot.class)
abstract class ScreenshotMixin {
	@ModifyVariable(
		method = "grab(Ljava/io/File;Ljava/lang/String;Lcom/mojang/blaze3d/pipeline/RenderTarget;ILjava/util/function/Consumer;)V",
		at = @At("HEAD"),
		argsOnly = true
	)
	private static Consumer<Component> imtweakin$wrapScreenshotCallback(final Consumer<Component> original) {
		return message -> {
			if (original != null) {
				original.accept(message);
			}
			File saved = findSavedFile(message);
			if (saved != null) {
				ScreenshotManager.onSaved(saved);
			}
		};
	}

	private static File findSavedFile(final Component component) {
		if (component == null) {
			return null;
		}
		if (component.getStyle().getClickEvent() instanceof ClickEvent.OpenFile openFile) {
			return openFile.file();
		}
		for (Component sibling : component.getSiblings()) {
			File found = findSavedFile(sibling);
			if (found != null) {
				return found;
			}
		}
		if (component.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents translatable) {
			for (Object arg : translatable.getArgs()) {
				if (arg instanceof Component child) {
					File found = findSavedFile(child);
					if (found != null) {
						return found;
					}
				}
			}
		}
		return null;
	}
}
