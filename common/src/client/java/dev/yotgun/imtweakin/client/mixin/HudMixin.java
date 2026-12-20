package dev.yotgun.imtweakin.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.feature.CameraControl;
import dev.yotgun.imtweakin.client.feature.EffectVisuals;
import dev.yotgun.imtweakin.client.feature.FoodInfo;
import dev.yotgun.imtweakin.client.feature.inventory.SlotLocks;
import dev.yotgun.imtweakin.client.feature.render.ArmorBarColors;
import dev.yotgun.imtweakin.client.feature.render.Crosshair;
import dev.yotgun.imtweakin.client.feature.render.LocatorBarTweak;
import net.minecraft.client.gui.Font;
import net.minecraft.client.AttackIndicatorStatus;
import net.minecraft.client.Minecraft;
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

/** Pumpkin Overlay (10), Powder Snow Overlay (11), the nausea overlay of Clearer Potion Effects (16), Food Info (37) and Item Lock (53). */
@Mixin(Hud.class)
abstract class HudMixin {
	/** Third Person: draw the crosshair in the back view too. */
	@ModifyExpressionValue(method = "extractCrosshair", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/CameraType;isFirstPerson()Z"))
	private boolean imtweakin$thirdPersonCrosshair(final boolean firstPerson) {
		return firstPerson || CameraControl.thirdPersonCrosshair(Minecraft.getInstance());
	}

	/** Better Crosshair: draws the configured crosshair instead of vanilla's sprite (the attack indicator stays). */
	@WrapOperation(
		method = "extractCrosshair",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lnet/minecraft/client/gui/GuiPipeline;Lnet/minecraft/resources/Identifier;IIII)V",
			ordinal = 0
		)
	)
	private void imtweakin$crosshair(
		final GuiGraphicsExtractor graphics, final GuiPipeline pipeline, final Identifier sprite, final int x, final int y, final int w, final int h,
		final Operation<Void> original
	) {
		if (Crosshair.replacesVanilla()) {
			Crosshair.drawOnScreen(graphics);
		} else {
			original.call(graphics, pipeline, sprite, x, y, w, h);
		}
	}

	/**
	 * Attack Cooldown (#25): with the mod's own indicator on, vanilla's crosshair and hotbar indicators stay hidden so
	 * the cooldown isn't shown twice. Only the attack-indicator option read is changed (other option reads pass through).
	 */
	@ModifyExpressionValue(
		method = {"extractCrosshair", "extractItemHotbar"},
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/OptionInstance;get()Ljava/lang/Object;")
	)
	private Object imtweakin$hideVanillaAttackIndicator(final Object value) {
		return value instanceof AttackIndicatorStatus && Modules.ATTACK_COOLDOWN.enabled() ? AttackIndicatorStatus.OFF : value;
	}

	private static final String TEXTURE_OVERLAY =
		"Lnet/minecraft/client/gui/Hud;extractTextureOverlay(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/resources/Identifier;F)V";

	/** Overlays from worn items (in vanilla only the carved pumpkin). */
	@WrapOperation(method = "extractCameraOverlays", at = @At(value = "INVOKE", target = TEXTURE_OVERLAY, ordinal = 0))
	private void imtweakin$pumpkin(final Hud hud, final GuiGraphicsExtractor graphics, final Identifier texture, final float alpha, final Operation<Void> original) {
		float opacity = Modules.NO_RENDER.enabled() ? Modules.PUMPKIN_BLUR_OPACITY.getFloat() : 1.0F;
		if (opacity > 0.0F) {
			original.call(hud, graphics, texture, alpha * opacity);
		}
	}

	@WrapOperation(method = "extractCameraOverlays", at = @At(value = "INVOKE", target = TEXTURE_OVERLAY, ordinal = 1))
	private void imtweakin$powderSnow(final Hud hud, final GuiGraphicsExtractor graphics, final Identifier texture, final float alpha, final Operation<Void> original) {
		float opacity = Modules.NO_RENDER.enabled() ? Modules.POWDER_SNOW_OPACITY.getFloat() : 1.0F;
		if (opacity > 0.0F) {
			original.call(hud, graphics, texture, alpha * opacity);
		}
	}

	/** No Render: overlays and HUD parts that can be hidden. */
	@Inject(method = "extractPortalOverlay", at = @At("HEAD"), cancellable = true)
	private void imtweakin$noPortalOverlay(final GuiGraphicsExtractor graphics, final float alpha, final CallbackInfo ci) {
		if (Modules.NO_RENDER.enabled() && Modules.NO_RENDER_PORTAL.get()) {
			ci.cancel();
		}
	}

	@Inject(method = "extractVignette", at = @At("HEAD"), cancellable = true)
	private void imtweakin$noVignette(final GuiGraphicsExtractor graphics, final net.minecraft.world.entity.Entity camera, final CallbackInfo ci) {
		if (Modules.NO_RENDER.enabled() && Modules.NO_RENDER_VIGNETTE.get()) {
			ci.cancel();
		}
	}

	@Inject(method = "extractScoreboardSidebar", at = @At("HEAD"), cancellable = true)
	private void imtweakin$noScoreboard(final GuiGraphicsExtractor graphics, final CallbackInfo ci) {
		if (Modules.NO_RENDER.enabled() && Modules.NO_RENDER_SCOREBOARD.get()) {
			ci.cancel();
		}
	}

	@Inject(method = "extractSelectedItemName", at = @At("HEAD"), cancellable = true)
	private void imtweakin$noItemName(final GuiGraphicsExtractor graphics, final CallbackInfo ci) {
		if (Modules.NO_RENDER.enabled() && Modules.NO_RENDER_ITEM_NAME.get()) {
			ci.cancel();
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
		if (Modules.FOOD_INFO.enabled()) {
			FoodInfo.begin(xRight, yLineBase);
		}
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
		if (Modules.FOOD_INFO.enabled()) {
			FoodInfo.icon(x, y);
		}
	}

	@Inject(method = "extractFood", at = @At("TAIL"))
	private void imtweakin$foodEnd(final GuiGraphicsExtractor graphics, final Player player, final int yLineBase, final int xRight, final CallbackInfo ci) {
		FoodInfo.end(graphics, player);
	}

	/** Item Lock (#53): the lock icon on locked hotbar and offhand items while playing, not only in the inventory. */
	@Inject(method = "extractItemHotbar", at = @At("TAIL"))
	private void imtweakin$hotbarLocks(final GuiGraphicsExtractor graphics, final CallbackInfo ci) {
		LocalPlayer player = Minecraft.getInstance().player;
		if (player != null && Minecraft.getInstance().getCameraEntity() == player) {
			SlotLocks.extractHotbar(graphics, player);
		}
	}

	/** Armor Bar Colors: draws the armor bar tinted by material instead. */
	@Inject(method = "extractArmor", at = @At("HEAD"), cancellable = true)
	private static void imtweakin$armorColors(
		final GuiGraphicsExtractor graphics, final Player player, final int yLineBase, final int numHealthRows, final int healthRowHeight, final int xLeft,
		final CallbackInfo ci
	) {
		if (ArmorBarColors.draw(graphics, player, yLineBase, numHealthRows, healthRowHeight, xLeft)) {
			ci.cancel();
		}
	}

	/**
	 * Better Locator Bar, Above XP Bar: everything stacked above the XP bar (hearts, armor, hunger, air, mount health,
	 * the held item's name and the action bar) moves up a row to make room for the locator row. Vanilla draws health
	 * in one method and NeoForge splits it per bar, so both sets of names are listed and each loader matches its own.
	 */
	@WrapMethod(
		method = {
			"extractPlayerHealth", "extractHealthLevel", "extractArmorLevel", "extractFoodLevel", "extractAirLevel", "extractVehicleHealth",
			"extractSelectedItemName(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V", "extractOverlayMessage"
		},
		require = 4
	)
	private void imtweakin$locatorRowShift(final GuiGraphicsExtractor graphics, final Operation<Void> original) {
		int shift = LocatorBarTweak.shift(Minecraft.getInstance());
		if (shift == 0) {
			original.call(graphics);
			return;
		}

		graphics.pose().pushMatrix();
		graphics.pose().translate(0.0F, -shift);
		try {
			original.call(graphics);
		} finally {
			graphics.pose().popMatrix();
		}
	}

	/** The XP level number moves up with the row too, so it stays over the XP bar instead of covering the dots. */
	@WrapOperation(
		method = {"extractHotbarAndDecorations", "extractExperienceLevel"},
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/gui/contextualbar/ContextualBar;extractExperienceLevel(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/gui/Font;I)V"
		)
	)
	private void imtweakin$locatorRowLevel(final GuiGraphicsExtractor graphics, final Font font, final int level, final Operation<Void> original) {
		int shift = LocatorBarTweak.shift(Minecraft.getInstance());
		graphics.pose().pushMatrix();
		graphics.pose().translate(0.0F, -shift);
		try {
			original.call(graphics, font, level);
		} finally {
			graphics.pose().popMatrix();
		}
	}
}
