package dev.yotgun.imtweakin.client.hud.element;

import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.feature.TpsTracker;
import dev.yotgun.imtweakin.client.gui.ui.Theme;
import dev.yotgun.imtweakin.client.hud.HudModule;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.jspecify.annotations.Nullable;

/** #32: your ping and the server's ticks per second. Auto-hides singleplayer 0 ms ping noise when Auto-Hide is on. */
public final class PingTpsHud extends HudModule {
	private @Nullable Component ping;
	private @Nullable Component tps;

	public PingTpsHud() {
		super(Modules.PING_TPS);
	}

	@Override
	protected boolean stabilizeWidth() {
		return true;
	}

	@Override
	public @Nullable Component unifiedSegment(final boolean preview) {
		if (!this.prepare(preview)) {
			return null;
		}
		return this.buildInlineSegment();
	}

	private @Nullable Component buildInlineSegment() {
		if (this.ping != null && this.tps != null) {
			return Component.empty().append(this.ping).append(Component.literal(" | ").withColor(0x959CAA)).append(this.tps);
		}
		return this.ping != null ? this.ping : this.tps;
	}

	@Override
	protected boolean prepare(final boolean preview) {
		this.ping = null;
		this.tps = null;
		boolean hideSpPing = !preview && Theme.hudAutoHide() && this.minecraft.isLocalServer();
		if (Modules.PING_TPS_PING.get() && !hideSpPing) {
			int latency = this.latency();
			int color = latency < 0 ? VALUE : latency < 80 ? GOOD : latency < 150 ? WARNING : DANGER;
			this.ping = Component.translatable("imtweakin.hud.ping", value(latency < 0 ? "-" : Integer.toString(latency), color));
		}

		if (Modules.PING_TPS_TPS.get()) {
			double tps = TpsTracker.tps();
			int color = tps < 0.0 ? VALUE : tps >= 18.0 ? GOOD : tps >= 12.0 ? WARNING : DANGER;
			this.tps = Component.translatable("imtweakin.hud.tps", value(tps < 0.0 ? "-" : String.format(Locale.ROOT, "%.1f", tps), color));
		}

		int lines = (this.ping == null ? 0 : 1) + (this.tps == null ? 0 : 1);
		if (lines == 0) {
			return false;
		}

		this.width = Math.max(this.ping == null ? 0 : this.font().width(this.ping), this.tps == null ? 0 : this.font().width(this.tps));
		this.height = textHeight(lines);
		return true;
	}

	@Override
	protected void draw(final GuiGraphicsExtractor graphics) {
		int y = 0;
		if (this.ping != null) {
			this.line(graphics, this.ping, y, LABEL);
			y += LINE;
		}

		if (this.tps != null) {
			this.line(graphics, this.tps, y, LABEL);
		}
	}

	private int latency() {
		ClientPacketListener connection = this.minecraft.getConnection();
		if (connection == null || this.minecraft.player == null) {
			return -1;
		}

		PlayerInfo info = connection.getPlayerInfo(this.minecraft.player.getUUID());
		return info == null ? -1 : info.getLatency();
	}
}
