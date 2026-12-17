package dev.yotgun.imtweakin.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.yotgun.imtweakin.client.config.Modules;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Better Tab List: more players, taller columns, ping in milliseconds, your own name highlighted and game modes. */
@Mixin(PlayerTabOverlay.class)
abstract class PlayerTabOverlayMixin {
	@ModifyConstant(method = "getPlayerInfos", constant = @Constant(longValue = 80L))
	private long imtweakin$maxPlayers(final long max) {
		return Modules.BETTER_TAB.enabled() ? (long) Modules.BETTER_TAB_MAX_PLAYERS.get() : max;
	}

	@ModifyConstant(method = "extractContents", constant = @Constant(intValue = 20))
	private int imtweakin$rows(final int rows) {
		return Modules.BETTER_TAB.enabled() ? (int) Modules.BETTER_TAB_ROWS.get() : rows;
	}

	/** Vanilla leaves 13 pixels for the ping bars; a number needs more. */
	@ModifyConstant(method = "extractContents", constant = @Constant(intValue = 13))
	private int imtweakin$pingSpace(final int space) {
		return imtweakin$numericPing() ? 3 + Minecraft.getInstance().font.width("999ms") : space;
	}

	@Inject(method = "extractPingIcon", at = @At("HEAD"), cancellable = true)
	private void imtweakin$pingNumber(final GuiGraphicsExtractor graphics, final int slotWidth, final int xo, final int yo, final PlayerInfo info, final CallbackInfo ci) {
		if (!imtweakin$numericPing()) {
			return;
		}

		ci.cancel();
		int latency = info.getLatency();
		String text = latency < 0 ? "?" : Math.min(latency, 9999) + "ms";
		int colour = latency < 0 ? 0xFFAAAAAA : latency < 100 ? 0xFF55FF55 : latency < 200 ? 0xFFFFFF55 : latency < 400 ? 0xFFFFAA00 : 0xFFFF5555;
		var font = Minecraft.getInstance().font;
		graphics.text(font, text, xo + slotWidth - font.width(text) - 1, yo, colour);
	}

	@ModifyReturnValue(method = "getNameForDisplay", at = @At("RETURN"))
	private Component imtweakin$decorate(final Component name, final PlayerInfo info) {
		if (!Modules.BETTER_TAB.enabled()) {
			return name;
		}

		MutableComponent result = name.copy();
		Minecraft minecraft = Minecraft.getInstance();
		if (Modules.BETTER_TAB_HIGHLIGHT_SELF.get() && minecraft.player != null && info.getProfile().id().equals(minecraft.player.getUUID())) {
			// Your plain name in one colour, so team colours inside the name do not cover the highlight.
			result = Component.literal(info.getProfile().name()).withColor(Modules.BETTER_TAB_SELF_COLOUR.get() & 0xFFFFFF);
		}

		if (Modules.BETTER_TAB_GAMEMODE.get() && info.getGameMode() != null) {
			String mode = switch (info.getGameMode()) {
				case SURVIVAL -> "S";
				case CREATIVE -> "C";
				case ADVENTURE -> "A";
				case SPECTATOR -> "Sp";
			};
			result.append(Component.literal(" [" + mode + "]").withStyle(ChatFormatting.GRAY));
		}

		return result;
	}

	private static boolean imtweakin$numericPing() {
		return Modules.BETTER_TAB.enabled() && Modules.BETTER_TAB_PING_NUMBER.get();
	}
}
