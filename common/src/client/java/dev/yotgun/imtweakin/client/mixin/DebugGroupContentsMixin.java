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
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * #75 Better F3 styles for each section of the F3 screen. Modern: one rounded panel per section like the HUD,
 * with the title in the section's color. Minimal: no backgrounds, shadowed text.
 */
@Mixin(DebugGroupContents.class)
abstract class DebugGroupContentsMixin {
	@Shadow
	@Final
	private DebugGroup group;

	@Unique
	private @Nullable Font imtweakin$titleFont;
	@Unique
	private @Nullable Component imtweakin$titleText;
	@Unique
	private int imtweakin$titleX;
	@Unique
	private int imtweakin$titleY;
	@Unique
	private int imtweakin$titleColor;

	/**
	 * The fills, in order: the title bar, the body, then the accent stripe at the screen edge. Modern draws the
	 * whole section as one panel when the body is drawn, then draws the deferred title crisp on top.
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

		// The body fill spans the panel width (not the 1px accent stripe) and covers down to the bottom of the section.
		boolean isBody = x1 - x0 > 4 && (this.imtweakin$titleText != null ? y0 > top : y0 <= top);
		if (style == F3Style.MODERN && isBody) {
			int panelTop = top - 3;
			Draw.round(graphics, x0 - 2, panelTop, x1 - x0 + 4, y1 - panelTop + 2, Theme.hudBackground(), 3);
			if (this.imtweakin$titleText != null && this.imtweakin$titleFont != null) {
				graphics.text(this.imtweakin$titleFont, this.imtweakin$titleText, this.imtweakin$titleX, this.imtweakin$titleY, this.imtweakin$titleColor, false);
				this.imtweakin$titleText = null;
				this.imtweakin$titleFont = null;
			}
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
		// The title is drawn before the body fill; in Modern mode, defer it until after our rounded panel so it stays bright and crisp.
		if (style == F3Style.MODERN && color == -1 && text == this.group.title()) {
			if (this.group.accentColor().isPresent()) {
				tint = Theme.mix(ARGB.opaque(this.group.accentColor().getAsInt()), 0xFFFFFFFF, 0.45F);
			}
			this.imtweakin$titleFont = font;
			this.imtweakin$titleText = text;
			this.imtweakin$titleX = x;
			this.imtweakin$titleY = y;
			this.imtweakin$titleColor = tint;
			return;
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
