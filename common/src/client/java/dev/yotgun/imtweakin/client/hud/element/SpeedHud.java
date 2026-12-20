package dev.yotgun.imtweakin.client.hud.element;

import dev.yotgun.imtweakin.client.config.Choices.SpeedUnit;
import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.gui.ui.Theme;
import dev.yotgun.imtweakin.client.hud.HudModule;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** #36: how fast you (or what you ride) are moving, measured from how far you moved each tick. */
public final class SpeedHud extends HudModule {
	private static @Nullable Vec3 lastPosition;
	/** Blocks per second, averaged a little so it does not flicker. */
	private static long lastTime;
	private static int vehicle;
	private static double horizontal;
	private static double vertical;

	private Component text = Component.empty();

	public SpeedHud() {
		super(Modules.SPEED);
	}

	@Override
	protected boolean stabilizeWidth() {
		return true;
	}

	@Override
	public @Nullable Component unifiedSegment(final boolean preview) {
		return this.prepare(preview) ? this.text : null;
	}

	public static void tick(final Minecraft minecraft) {
		LocalPlayer player = minecraft.player;
		if (player == null || !Modules.SPEED.enabled()) {
			lastPosition = null;
			horizontal = 0.0;
			vertical = 0.0;
			return;
		}

		Entity moving = player.getRootVehicle();
		Vec3 position = moving.position();
		long now = net.minecraft.util.Util.getMillis();
		long elapsed = now - lastTime;
		if (lastPosition != null && moving.getId() == vehicle && elapsed < 35) {
			return;
		}
		if (lastPosition != null && moving.getId() == vehicle && elapsed <= 500 && !minecraft.isPaused()) {
			Vec3 delta = position.subtract(lastPosition);
			// A teleport is not speed.
			if (delta.lengthSqr() < 100.0 * 100.0) {
				horizontal = horizontal * 0.5 + delta.horizontalDistance() * 500.0 / elapsed;
				vertical = vertical * 0.5 + delta.y * 500.0 / elapsed;
			} else {
				horizontal = vertical = 0;
			}
		} else {
			horizontal = vertical = 0;
		}
		lastTime = now;
		vehicle = moving.getId();
		lastPosition = position;
	}

	@Override
	protected boolean prepare(final boolean preview) {
		double speed = Modules.SPEED_VERTICAL.get() ? Math.sqrt(horizontal * horizontal + vertical * vertical) : horizontal;
		if (!preview && Theme.hudAutoHide() && speed < 0.05) {
			return false;
		}

		boolean kmh = Modules.SPEED_UNIT.is(SpeedUnit.KILOMETERS_PER_HOUR);
		String number = String.format(Locale.ROOT, "%.2f", kmh ? speed * 3.6 : speed);
		this.text = Component.translatable(kmh ? "imtweakin.hud.speed.kmh" : "imtweakin.hud.speed.bps", value(number));
		this.width = this.font().width(this.text);
		this.height = textHeight(1);
		return true;
	}

	@Override
	protected void draw(final GuiGraphicsExtractor graphics) {
		this.line(graphics, this.text, 0, LABEL);
	}
}
