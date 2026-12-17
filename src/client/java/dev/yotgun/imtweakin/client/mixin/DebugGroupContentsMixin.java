package dev.yotgun.imtweakin.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.yotgun.imtweakin.client.config.Choices.F3Style;
import dev.yotgun.imtweakin.client.feature.BetterF3;
import dev.yotgun.imtweakin.client.gui.ui.Draw;
import dev.yotgun.imtweakin.client.gui.ui.Theme;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.debug.DebugGroup;
import net.minecraft.client.gui.components.debug.DebugGroupContents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * #75 Better F3 styles for each section of the F3 screen. Modern: one rounded panel per section like the HUD,
 * with the title in the section's colour. Text Only: no backgrounds, shadowed text.
 */
@Mixin(DebugGroupContents.class)
abstract class DebugGroupContentsMixin {
	@Shadow
	@Final
	private DebugGroup group;

	/**
	 * The fills, in order: the title bar, the body, then the accent stripe at the screen edge. Modern draws the
	 * whole section as one panel when the body is drawn (it reaches from the section's top to its bottom).
	 */
	@WrapOperation(method = "extract", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;fill(IIIII)V"))
	private void imtweakin$background(
		final GuiGraphicsExtractor graphics, final int x0, final int y0, final int x1, final int y1, final int color, final Operation<Void> original,
		@Local(argsOnly = true, ordinal = 0) final int top
	) {
		F3Style style = BetterF3.style();
		if (style == F3Style.VANILLA) {
			original.call(graphics, x0, y0, x1, y1, color);
			return;
		}

		if (style == F3Style.MODERN && color == -1873784752) {
			Draw.round(graphics, x0 - 2, top - 3, x1 - x0 + 4, y1 - (top - 3) + 2, Theme.hudBackground(), 3);
		}
	}

	@WrapOperation(
		method = "extract",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;text(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;IIIZ)V")
	)
	private void imtweakin$componentText(
		final GuiGraphicsExtractor graphics, final Font font, final Component text, final int x, final int y, final int color, final boolean shadow,
		final Operation<Void> original
	) {
		F3Style style = BetterF3.style();
		int tint = color;
		// The title is the only text drawn in plain white; give it the section's colour.
		if (style == F3Style.MODERN && color == -1 && text == this.group.title() && this.group.accentColor().isPresent()) {
			tint = Theme.mix(ARGB.opaque(this.group.accentColor().getAsInt()), 0xFFFFFFFF, 0.35F);
		}

		original.call(graphics, font, text, x, y, tint, shadow || style == F3Style.MINIMAL);
	}

	@WrapOperation(
		method = "extract",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;text(Lnet/minecraft/client/gui/Font;Ljava/lang/String;IIIZ)V")
	)
	private void imtweakin$stringText(
		final GuiGraphicsExtractor graphics, final Font font, final String text, final int x, final int y, final int color, final boolean shadow,
		final Operation<Void> original
	) {
		original.call(graphics, font, text, x, y, color, shadow || BetterF3.style() == F3Style.MINIMAL);
	}
}
