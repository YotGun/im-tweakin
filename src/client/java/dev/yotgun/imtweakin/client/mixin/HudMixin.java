package dev.yotgun.imtweakin.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.feature.EffectVisuals;
import dev.yotgun.imtweakin.client.feature.FoodInfo;
import dev.yotgun.imtweakin.client.feature.inventory.ItemBars;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.gui.Font;
import net.minecraft.world.item.ItemStack;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffect;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Pumpkin Overlay (10), Powder Snow Overlay (11), the nausea overlay of Clearer Potion Effects (16) and Food Info (37). */
@Mixin(Hud.class)
abstract class HudMixin {
	private static final String TEXTURE_OVERLAY =
		"Lnet/minecraft/client/gui/Hud;extractTextureOverlay(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/resources/Identifier;F)V";

	/** Overlays from worn items (in vanilla only the carved pumpkin). */
	@WrapOperation(method = "extractCameraOverlays", at = @At(value = "INVOKE", target = TEXTURE_OVERLAY, ordinal = 0))
	private void imtweakin$pumpkin(final Hud hud, final GuiGraphicsExtractor graphics, final Identifier texture, final float alpha, final Operation<Void> original) {
		float opacity = Modules.PUMPKIN_BLUR.enabled() ? Modules.PUMPKIN_BLUR_OPACITY.getFloat() : 1.0F;
		if (opacity > 0.0F) {
			original.call(hud, graphics, texture, alpha * opacity);
		}
	}

	@WrapOperation(method = "extractCameraOverlays", at = @At(value = "INVOKE", target = TEXTURE_OVERLAY, ordinal = 1))
	private void imtweakin$powderSnow(final Hud hud, final GuiGraphicsExtractor graphics, final Identifier texture, final float alpha, final Operation<Void> original) {
		float opacity = Modules.POWDER_SNOW.enabled() ? Modules.POWDER_SNOW_OPACITY.getFloat() : 1.0F;
		if (opacity > 0.0F) {
			original.call(hud, graphics, texture, alpha * opacity);
		}
	}

	/** The only effect blend factor read here is nausea's. */
	@WrapOperation(
		method = "extractCameraOverlays",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;getEffectBlendFactor(Lnet/minecraft/core/Holder;F)F")
	)
	private float imtweakin$nauseaOverlay(final LocalPlayer player, final Holder<MobEffect> effect, final float partialTicks, final Operation<Float> original) {
		return EffectVisuals.hideNegative() ? 0.0F : original.call(player, effect, partialTicks);
	}

	@Inject(method = "extractFood", at = @At("HEAD"))
	private void imtweakin$foodStart(final GuiGraphicsExtractor graphics, final Player player, final int yLineBase, final int xRight, final CallbackInfo ci) {
		FoodInfo.begin(xRight, yLineBase);
	}

	/** The empty icon is drawn under every food icon, so it gives each icon's position (including the starving shake). */
	@WrapOperation(
		method = "extractFood",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lnet/minecraft/client/gui/GuiPipeline;Lnet/minecraft/resources/Identifier;IIII)V",
			ordinal = 0
		)
	)
	private void imtweakin$foodIcon(
		final GuiGraphicsExtractor graphics, final GuiPipeline pipeline, final Identifier sprite, final int x, final int y, final int w, final int h, final Operation<Void> original
	) {
		original.call(graphics, pipeline, sprite, x, y, w, h);
		FoodInfo.icon(x, y);
	}

	@Inject(method = "extractFood", at = @At("TAIL"))
	private void imtweakin$foodEnd(final GuiGraphicsExtractor graphics, final Player player, final int yLineBase, final int xRight, final CallbackInfo ci) {
		FoodInfo.end(graphics, player);
	}

	/** #58 Hotbar item count: hotbar items show how many of them are in the whole inventory. */
	@WrapOperation(method = "extractSlot", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;itemDecorations(Lnet/minecraft/client/gui/Font;Lnet/minecraft/world/item/ItemStack;II)V"))
	private void imtweakin$hotbarCount(
		final GuiGraphicsExtractor graphics, final Font font, final ItemStack stack, final int x, final int y, final Operation<Void> original,
		@Local(argsOnly = true) final Player player
	) {
		String total = ItemBars.hotbarCount(player, stack);
		if (total == null) {
			original.call(graphics, font, stack, x, y);
		} else {
			graphics.itemDecorations(font, stack, x, y, total);
		}
	}
}
