package dev.yotgun.imtweakin.client.hud.element;

import dev.yotgun.imtweakin.client.config.Choices.ClockFormat;
import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.feature.render.RealTimeAccess;
import dev.yotgun.imtweakin.client.hud.HudModule;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/** #35: the in-game time of day and the day counter. There is deliberately no "night is coming" warning. */
public final class ClockHud extends HudModule {
	private static final long DAY = 24000L;
	private Component time = Component.empty();
	private @Nullable Component day;

	public ClockHud() {
		super(Modules.CLOCK);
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
		if (this.day != null) {
			return Component.empty().append(value(this.time)).append(Component.literal(" (").withColor(LABEL & 0xFFFFFF))
				.append(this.day).append(Component.literal(")").withColor(LABEL & 0xFFFFFF));
		}
		return value(this.time);
	}

	@Override
	protected boolean prepare(final boolean preview) {
		// Clock time 0 is sunrise, 06:00. Always read real server time even when cosmetic Time Changer is active.
		long ticks = 6000L;
		if (this.minecraft.level != null) {
			RealTimeAccess.enter();
			try {
				ticks = this.minecraft.level.getOverworldClockTime();
			} finally {
				RealTimeAccess.exit();
			}
		}
		long ofDay = Math.floorMod(ticks, DAY);
		int minutesOfDay = (int) ((ofDay * 1440L / DAY + 360L) % 1440L);
		int hour = minutesOfDay / 60;
		int minute = minutesOfDay % 60;
		String clock;
		if (Modules.CLOCK_FORMAT.is(ClockFormat.TWELVE_HOUR)) {
			int h12 = hour % 12 == 0 ? 12 : hour % 12;
			clock = String.format(Locale.ROOT, "%d:%02d %s", h12, minute, hour < 12 ? "AM" : "PM");
		} else {
			clock = String.format(Locale.ROOT, "%02d:%02d", hour, minute);
		}

		this.time = Component.literal(clock);
		this.day = Modules.CLOCK_DAY.get() ? Component.translatable("imtweakin.hud.day", value(Math.floorDiv(ticks, DAY) + 1)) : null;
		this.width = Math.max(this.font().width(this.time), this.day == null ? 0 : this.font().width(this.day));
		this.height = (this.day == null ? 1 : 2) * LINE - 1;
		return true;
	}

	@Override
	protected void draw(final GuiGraphicsExtractor graphics) {
		this.line(graphics, this.time, 0, VALUE);
		if (this.day != null) {
			this.line(graphics, this.day, LINE, LABEL);
		}
	}
}
