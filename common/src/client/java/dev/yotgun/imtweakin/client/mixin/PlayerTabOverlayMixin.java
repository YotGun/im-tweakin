package dev.yotgun.imtweakin.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.blaze3d.platform.InputConstants;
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
	@Unique private int imtweakin$page, imtweakin$rows, imtweakin$nameWidth;
	@Unique private boolean imtweakin$keyHeld;
	@Shadow private Component header;
	@Shadow private Component footer;
	@Shadow public abstract Component getNameForDisplay(PlayerInfo player);

	@Unique
	private static int imtweakin$lines(Component text, int width) {
		return text == null ? 0 : Math.min(3, Minecraft.getInstance().font.split(text, width).size());
	}

	@ModifyExpressionValue(method = "extractContents", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/Font;split(Lnet/minecraft/network/chat/FormattedText;I)Ljava/util/List;"))
	private List<net.minecraft.util.FormattedCharSequence> imtweakin$limitHeader(List<net.minecraft.util.FormattedCharSequence> lines) {
		return Modules.BETTER_TAB.enabled() && lines.size() > 3 ? lines.subList(0, 3) : lines;
	}

	@ModifyExpressionValue(method = "extractContents", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/components/PlayerTabOverlay;getPlayerInfos()Ljava/util/List;"))
	private List<PlayerInfo> imtweakin$paginate(List<PlayerInfo> players, GuiGraphicsExtractor graphics, int screenWidth,
			net.minecraft.world.scores.Scoreboard scoreboard, net.minecraft.world.scores.Objective objective) {
		if (!Modules.BETTER_TAB.enabled()) {
			return players;
		}
		var client = Minecraft.getInstance();
		int available = Math.max(1, screenWidth - 50);
		int lines = imtweakin$lines(header, available) + imtweakin$lines(footer, available);
		imtweakin$rows = Math.clamp((graphics.guiHeight() - 32) / 9 - lines, 1, Modules.BETTER_TAB_ROWS.getInt());
		int score = 0, name = 48, self = 0;
		boolean hearts = objective != null && objective.getRenderType() == net.minecraft.world.scores.criteria.ObjectiveCriteria.RenderType.HEARTS;
		for (int i = 0; i < players.size(); i++) {
			PlayerInfo info = players.get(i);
			if (client.player != null && info.getProfile().id().equals(client.player.getUUID())) {
				self = i;
			}
			name = Math.max(name, client.font.width(getNameForDisplay(info)));
			if (objective != null && !hearts) {
				var value = scoreboard.getPlayerScoreInfo(net.minecraft.world.scores.ScoreHolder.fromGameProfile(info.getProfile()), objective);
				if (value != null) {
					var format = objective.numberFormatOrDefault(net.minecraft.network.chat.numbers.StyledFormat.PLAYER_LIST_DEFAULT);
					score = Math.max(score, client.font.width(value.formatValue(format)) + client.font.width(" "));
				}
			}
		}
		int suffix = (hearts ? 90 : score) + (imtweakin$numericPing() ? 4 + client.font.width("9999ms") : 13) + 9;
		int columns = Math.clamp(available / (Math.min(name, 160) + suffix + 5), 1, 10);
		imtweakin$nameWidth = Math.max(1, available / columns - suffix - 2);
		int capacity = columns * imtweakin$rows;
		int pages = Math.max(1, Math.ceilDiv(players.size(), capacity));
		boolean next = InputConstants.isKeyDown(InputConstants.KEY_PAGEDOWN);
		boolean previous = InputConstants.isKeyDown(InputConstants.KEY_PAGEUP);
		boolean home = InputConstants.isKeyDown(InputConstants.KEY_HOME);
		if (!imtweakin$keyHeld && client.gui.screen() == null) {
			imtweakin$page = home ? self / capacity : Math.floorMod(imtweakin$page + (next ? 1 : previous ? -1 : 0), pages);
		}
		imtweakin$keyHeld = next || previous || home;
		imtweakin$page = Math.clamp(imtweakin$page, 0, pages - 1);
		if (pages > 1) {
			Component label = Component.translatable("imtweakin.tab.page", imtweakin$page + 1, pages);
			graphics.text(client.font, label, (screenWidth - client.font.width(label)) / 2, graphics.guiHeight() - 12, -1);
		}
		int start = imtweakin$page * capacity;
		return players.subList(start, Math.min(start + capacity, players.size()));
	}

	@ModifyExpressionValue(method = "extractContents", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/components/PlayerTabOverlay;getNameForDisplay(Lnet/minecraft/client/multiplayer/PlayerInfo;)Lnet/minecraft/network/chat/Component;"))
	private Component imtweakin$fitName(Component name) {
		var font = Minecraft.getInstance().font;
		if (!Modules.BETTER_TAB.enabled() || font.width(name) <= imtweakin$nameWidth) {
			return name;
		}
		MutableComponent clipped = Component.empty();
		font.substrByWidth(name, Math.max(1, imtweakin$nameWidth - font.width("…"))).visitWithoutResult(
			(style, text) -> {
				clipped.append(Component.literal(text).setStyle(style));
				return java.util.Optional.empty();
			}, Style.EMPTY);
		return clipped.append("…");
	}

	@ModifyConstant(method = "getPlayerInfos", constant = @Constant(longValue = 80L))
	private long imtweakin$maxPlayers(final long max) {
		return Modules.BETTER_TAB.enabled() ? (long) Modules.BETTER_TAB_MAX_PLAYERS.get() : max;
	}

	@ModifyConstant(method = "extractContents", constant = @Constant(intValue = 20))
	private int imtweakin$rows(final int rows) {
		return Modules.BETTER_TAB.enabled() ? Math.max(1, imtweakin$rows) : rows;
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
