package dev.yotgun.imtweakin.client.feature;

import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.util.Util;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * Server ticks per second.
 *
 * <p>In singleplayer this reads the integrated server's own tick time. On a server it compares how far the
 * world time moved between two time packets (sent every 20 ticks) with how much real time passed.
 */
public final class TpsTracker {
	private static final int SAMPLES = 5;
	private static final double[] samples = new double[SAMPLES];
	private static int sampleCount;
	private static int nextSample;
	private static long lastGameTime = -1L;
	private static long lastMillis;
	private static @Nullable Level lastLevel;

	private TpsTracker() {
	}

	/** Called for every time packet from the server. */
	public static void time(final long gameTime) {
		if (!dev.yotgun.imtweakin.client.config.Modules.PING_TPS.enabled()) {
			return;
		}
		long now = Util.getMillis();
		if (lastGameTime >= 0L && gameTime >= lastGameTime) {
			double seconds = (now - lastMillis) / 1000.0;
			if (seconds < 0.5) {
				// Clock updates can send extra time packets; wait for a longer gap so the sample isn't noisy.
				return;
			}

			samples[nextSample] = (gameTime - lastGameTime) / seconds;
			nextSample = (nextSample + 1) % SAMPLES;
			sampleCount = Math.min(sampleCount + 1, SAMPLES);
		}

		lastGameTime = gameTime;
		lastMillis = now;
	}

	public static void clear() {
		lastLevel = null;
		sampleCount = 0;
		nextSample = 0;
		lastGameTime = -1L;
		lastMillis = 0L;
	}

	public static void tick(final Minecraft minecraft) {
		if (minecraft.level != lastLevel) {
			lastLevel = minecraft.level;
			sampleCount = 0;
			nextSample = 0;
			lastGameTime = -1L;
			lastMillis = 0L;
		}
	}

	/** Ticks per second, or a negative number while it is still unknown. */
	public static double tps() {
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.level == null) {
			return -1.0;
		}

		float tickrate = minecraft.level.tickRateManager().tickrate();
		IntegratedServer server = minecraft.getSingleplayerServer();
		if (server != null) {
			double mspt = server.getAverageTickTimeNanos() / 1_000_000.0;
			return mspt <= 0.0 ? tickrate : Math.min(tickrate, 1000.0 / mspt);
		}

		if (sampleCount == 0) {
			return -1.0;
		}

		double sum = 0.0;
		for (int i = 0; i < sampleCount; i++) {
			sum += samples[i];
		}

		double avg = Math.clamp(sum / sampleCount, 0.0, tickrate);
		// If the server stalls/freezes and stops sending 1-second time packets, decay displayed TPS cleanly.
		double sinceLast = (Util.getMillis() - lastMillis) / 1000.0;
		if (sinceLast > 10.0) {
			return -1.0;
		}
		if (sinceLast > 1.5 && lastMillis > 0L) {
			double effective = 20.0 / sinceLast;
			return Math.clamp(Math.min(avg, effective), 0.0, tickrate);
		}

		return avg;
	}
}
