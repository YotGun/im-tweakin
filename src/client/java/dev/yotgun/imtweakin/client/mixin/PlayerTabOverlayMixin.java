package dev.yotgun.imtweakin.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.yotgun.imtweakin.client.config.Modules;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Better Tab List: more players, taller columns, ping in milliseconds, rank-preserving self highlight, auto-scaling, and game modes. */
@Mixin(PlayerTabOverlay.class)
abstract class PlayerTabOverlayMixin {
	@Unique
	private boolean imtweakin$scaled;

	@Shadow
	protected abstract List<PlayerInfo> getPlayerInfos();

	@Inject(method = "extractContents", at = @At("HEAD"))
	private void imtweakin$autoScaleStart(final GuiGraphicsExtractor graphics, final int screenWidth, final net.minecraft.world.scores.Scoreboard scoreboard,
		final net.minecraft.world.scores.Objective displayObjective, final CallbackInfo ci) {
		this.imtweakin$scaled = false;
		if (!Modules.BETTER_TAB.enabled()) {
			return;
		}

		int rows = Math.max(1, (int) Modules.BETTER_TAB_ROWS.get());
		int count = this.getPlayerInfos().size();
		int cols = Math.max(1, (count + rows - 1) / rows);
		// Estimate total width (approx 140px per column); scale down smoothly when a huge server would overflow screen width.
		float estimatedWidth = cols * 140.0F;
		float available = Math.max(120.0F, screenWidth - 16.0F);
		if (estimatedWidth > available) {
			float scale = Math.max(0.45F, available / estimatedWidth);
			float mid = screenWidth / 2.0F;
			graphics.pose().pushMatrix();
			graphics.pose().translate(mid, 10.0F);
			graphics.pose().scale(scale, scale);
			graphics.pose().translate(-mid, -10.0F);
			this.imtweakin$scaled = true;
		}
	}

	@Inject(method = "extractContents", at = @At("RETURN"))
	private void imtweakin$autoScaleEnd(final GuiGraphicsExtractor graphics, final int screenWidth, final net.minecraft.world.scores.Scoreboard scoreboard,
		final net.minecraft.world.scores.Objective displayObjective, final CallbackInfo ci) {
		if (this.imtweakin$scaled) {
			graphics.pose().popMatrix();
			this.imtweakin$scaled = false;
		}
	}

	@ModifyConstant(method = "getPlayerInfos", constant = @Constant(longValue = 80L))
	private long imtweakin$maxPlayers(final long max) {
		return Modules.BETTER_TAB.enabled() ? (long) Modules.BETTER_TAB_MAX_PLAYERS.get() : max;
	}

	@ModifyConstant(method = "extractContents", constant = @Constant(intValue = 20))
	private int imtweakin$rows(final int rows) {
		return Modules.BETTER_TAB.enabled() ? (int) Modules.BETTER_TAB_ROWS.get() : rows;
	}

	/** Vanilla leaves 13 pixels for the ping bars; reserve enough space for 4-digit "9999ms" pings. */
	@ModifyConstant(method = "extractContents", constant = @Constant(intValue = 13))
	private int imtweakin$pingSpace(final int space) {
		return imtweakin$numericPing() ? 4 + Minecraft.getInstance().font.width("9999ms") : space;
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
			// Preserve server rank prefixes/suffixes and highlight only the player's own username segment.
			int selfColor = Modules.BETTER_TAB_SELF_COLOUR.get() & 0xFFFFFF;
			result = imtweakin$recolorUsername(name, info.getProfile().name(), selfColor);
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

	@Unique
	private static MutableComponent imtweakin$recolorUsername(final Component root, final String username, final int rgb) {
		if (username.isEmpty() || !root.getString().contains(username)) {
			return root.copy().withColor(rgb);
		}

		MutableComponent out = Component.empty();
		root.visitWithoutResult((style, text) -> {
			int idx = text.indexOf(username);
			if (idx >= 0) {
				if (idx > 0) {
					out.append(Component.literal(text.substring(0, idx)).setStyle(style));
				}
				out.append(Component.literal(username).setStyle(style.withColor(rgb)));
				int after = idx + username.length();
				if (after < text.length()) {
					out.append(Component.literal(text.substring(after)).setStyle(style));
				}
			} else {
				out.append(Component.literal(text).setStyle(style));
			}
			return java.util.Optional.empty();
		}, Style.EMPTY);
		return out;
	}

	private static boolean imtweakin$numericPing() {
		return Modules.BETTER_TAB.enabled() && Modules.BETTER_TAB_PING_NUMBER.get();
	}
}
