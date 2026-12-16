package dev.yotgun.imtweakin.client.hud.element;

import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.feature.TpsTracker;
import dev.yotgun.imtweakin.client.hud.HudModule;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/** #32: your ping and the server's ticks per second. */
public final class PingTpsHud extends HudModule {
	private @Nullable Component ping;
	private int pingColor;
	private @Nullable Component tps;
	private int tpsColor;

	public PingTpsHud() {
		super(Modules.PING_TPS);
	}

	@Override
	protected boolean prepare(final boolean preview) {
		this.ping = null;
		this.tps = null;
		if (Modules.PING_TPS_PING.get()) {
			int latency = this.latency();
			this.ping = Component.translatable("imtweakin.hud.ping", latency < 0 ? "-" : Integer.toString(latency));
			this.pingColor = latency < 0 ? GRAY : latency < 80 ? GREEN : latency < 150 ? YELLOW : RED;
		}

		if (Modules.PING_TPS_TPS.get()) {
			double tps = TpsTracker.tps();
			this.tps = Component.translatable("imtweakin.hud.tps", tps < 0.0 ? "-" : String.format(Locale.ROOT, "%.1f", tps));
			this.tpsColor = tps < 0.0 ? GRAY : tps >= 18.0 ? GREEN : tps >= 12.0 ? YELLOW : RED;
		}

		int lines = (this.ping == null ? 0 : 1) + (this.tps == null ? 0 : 1);
		if (lines == 0) {
			return false;
		}

		this.width = Math.max(this.ping == null ? 0 : this.font().width(this.ping), this.tps == null ? 0 : this.font().width(this.tps));
		this.height = lines * LINE - 1;
		return true;
	}

	@Override
	protected void draw(final GuiGraphicsExtractor graphics) {
		int y = 0;
		if (this.ping != null) {
			this.line(graphics, this.ping, y, this.pingColor);
			y += LINE;
		}

		if (this.tps != null) {
			this.line(graphics, this.tps, y, this.tpsColor);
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
