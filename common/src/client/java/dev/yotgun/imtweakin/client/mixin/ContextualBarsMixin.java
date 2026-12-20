package dev.yotgun.imtweakin.client.mixin;

import dev.yotgun.imtweakin.client.feature.render.LocatorBarTweak;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.contextualbar.ContextualBar;
import net.minecraft.client.gui.contextualbar.ExperienceBar;
import net.minecraft.client.gui.contextualbar.JumpableVehicleBar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Better Locator Bar: the XP and mount jump bars add the locator row above them (Above XP Bar), and the XP bar adds
 * the dots on itself (Dots on XP Bar), so the locator stays visible whichever bar vanilla picks for the slot.
 */
@Mixin({ExperienceBar.class, JumpableVehicleBar.class})
abstract class ContextualBarsMixin {
	@Inject(method = "extractBackground", at = @At("RETURN"))
	private void imtweakin$locatorRow(final GuiGraphicsExtractor graphics, final CallbackInfo ci) {
		if (LocatorBarTweak.enabled()) {
			LocatorBarTweak.afterBackground(graphics, (ContextualBar) this);
		}
	}

	@Inject(method = "extractRenderState", at = @At("RETURN"))
	private void imtweakin$locatorDots(final GuiGraphicsExtractor graphics, final CallbackInfo ci) {
		if (LocatorBarTweak.enabled()) {
			LocatorBarTweak.afterBar(graphics, (ContextualBar) this, (Object) this instanceof ExperienceBar);
		}
	}
}
