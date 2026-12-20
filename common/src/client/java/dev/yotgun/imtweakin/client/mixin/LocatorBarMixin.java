package dev.yotgun.imtweakin.client.mixin;

import dev.yotgun.imtweakin.client.feature.render.LocatorBarTweak;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.contextualbar.ExperienceBar;
import net.minecraft.client.gui.contextualbar.LocatorBar;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Better Locator Bar: when the XP bar should stay visible, the locator bar draws the XP bar in its place (whose own
 * hooks in {@link ContextualBarsMixin} then add the dots), and otherwise it draws its dots with player heads.
 */
@Mixin(LocatorBar.class)
abstract class LocatorBarMixin {
	@Shadow
	@Final
	private Minecraft minecraft;

	@Unique
	private @Nullable ExperienceBar imtweakin$experience;

	@Unique
	private ExperienceBar imtweakin$experience() {
		if (this.imtweakin$experience == null) {
			this.imtweakin$experience = new ExperienceBar(this.minecraft);
		}
		return this.imtweakin$experience;
	}

	@Inject(method = "extractBackground", at = @At("HEAD"), cancellable = true)
	private void imtweakin$background(final GuiGraphicsExtractor graphics, final CallbackInfo ci) {
		if (LocatorBarTweak.keepsXpBar(this.minecraft)) {
			this.imtweakin$experience().extractBackground(graphics);
			ci.cancel();
		}
	}

	@Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
	private void imtweakin$dots(final GuiGraphicsExtractor graphics, final CallbackInfo ci) {
		if (LocatorBarTweak.keepsXpBar(this.minecraft)) {
			this.imtweakin$experience().extractRenderState(graphics);
			ci.cancel();
		} else if (LocatorBarTweak.enabled()) {
			LocatorBarTweak.drawDots(graphics, ((LocatorBar) (Object) this).top(this.minecraft.getWindow()));
			ci.cancel();
		}
	}
}
