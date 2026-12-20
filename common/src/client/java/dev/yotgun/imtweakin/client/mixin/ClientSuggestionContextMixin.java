package dev.yotgun.imtweakin.client.mixin;

import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.feature.survival.ChatTweaks;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientSuggestionContext;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.commands.suggestions.SuggestionContext.TextCoordinates;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Better Chat's coordinate tab-complete (from Tweakeroo): when you aren't looking at a block, commands suggest
 * your own position as numbers instead of "~ ~ ~". Looking at a block still suggests that block, like vanilla.
 */
@Mixin(ClientSuggestionContext.class)
abstract class ClientSuggestionContextMixin {
	@Shadow
	@Final
	private Minecraft minecraft;

	@Inject(method = "relevantCoordinates", at = @At("HEAD"), cancellable = true)
	private void imtweakin$blockPosition(final CallbackInfoReturnable<Collection<TextCoordinates>> cir) {
		LocalPlayer player = this.imtweakin$player();
		if (player != null) {
			BlockPos pos = player.blockPosition();
			cir.setReturnValue(List.of(
				new TextCoordinates(Integer.toString(pos.getX()), Integer.toString(pos.getY()), Integer.toString(pos.getZ())),
				TextCoordinates.DEFAULT_GLOBAL
			));
		}
	}

	@Inject(method = "absoluteCoordinates", at = @At("HEAD"), cancellable = true)
	private void imtweakin$exactPosition(final CallbackInfoReturnable<Collection<TextCoordinates>> cir) {
		LocalPlayer player = this.imtweakin$player();
		if (player != null) {
			cir.setReturnValue(List.of(
				new TextCoordinates(format(player.getX()), format(player.getY()), format(player.getZ())),
				TextCoordinates.DEFAULT_GLOBAL
			));
		}
	}

	private LocalPlayer imtweakin$player() {
		HitResult hit = this.minecraft.hitResult;
		boolean lookingAtBlock = hit != null && hit.getType() == HitResult.Type.BLOCK;
		return ChatTweaks.enabled() && Modules.CHAT_TWEAKS_COORDINATES.get() && !lookingAtBlock ? this.minecraft.player : null;
	}

	private static String format(final double value) {
		return String.format(Locale.ROOT, "%.2f", value);
	}
}
