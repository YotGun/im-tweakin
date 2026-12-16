package dev.yotgun.imtweakin.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.yotgun.imtweakin.client.config.Modules;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.BossHealthOverlay;
import net.minecraft.network.chat.Component;
import net.minecraft.world.BossEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Boss Bars (40), compact: less space between bars. Vanilla puts a bar every 19 pixels starting at 12;
 * compact uses 15, which still leaves a pixel between one bar and the next boss's name.
 */
@Mixin(BossHealthOverlay.class)
abstract class BossHealthOverlayMixin {
	@Unique
	private int imtweakin$bar;
	@Unique
	private int imtweakin$shift;

	@Inject(method = "extractRenderState", at = @At("HEAD"))
	private void imtweakin$start(final GuiGraphicsExtractor graphics, final CallbackInfo ci) {
		this.imtweakin$bar = 0;
		this.imtweakin$shift = 0;
	}

	@WrapOperation(
		method = "extractRenderState",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/BossHealthOverlay;extractBar(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IILnet/minecraft/world/BossEvent;)V")
	)
	private void imtweakin$bar(final BossHealthOverlay overlay, final GuiGraphicsExtractor graphics, final int x, final int y, final BossEvent event, final Operation<Void> original) {
		int compactY = Modules.BOSS_BARS.enabled() && Modules.BOSS_BARS_COMPACT.get() ? 12 + this.imtweakin$bar * 15 : y;
		this.imtweakin$shift = compactY - y;
		original.call(overlay, graphics, x, compactY, event);
	}

	@WrapOperation(
		method = "extractRenderState",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;text(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;III)V")
	)
	private void imtweakin$name(
		final GuiGraphicsExtractor graphics, final Font font, final Component text, final int x, final int y, final int color, final Operation<Void> original
	) {
		original.call(graphics, font, text, x, y + this.imtweakin$shift, color);
		this.imtweakin$bar++;
	}
}
