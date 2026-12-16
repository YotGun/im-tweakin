package dev.yotgun.imtweakin.client.config;

/** The enums used by {@link ChoiceSetting}s. Display names: {@code imtweakin.choice.<name>}. */
public final class Choices {
	private Choices() {
	}

	public enum TotemModel { TOTEM, OWN_SKIN, PLAYER_SKIN }

	public enum DurabilityDisplay { PERCENT, NUMBER, BAR }

	public enum HudLayout { VERTICAL, HORIZONTAL }

	public enum TiltDirection { FROM_ATTACKER, CLASSIC }

	public enum CooldownStyle { NUMBER, BAR }

	public enum HealthTargets { PLAYERS, MOBS, ALL }

	public enum HealthStyle { HEARTS, NUMBER }

	public enum ClockFormat { TWENTY_FOUR_HOUR, TWELVE_HOUR }

	public enum SpeedUnit { BLOCKS_PER_SECOND, KILOMETERS_PER_HOUR }

	public enum LightOverlayMode { SPAWNABLE, ALL_BLOCKS }

	public enum FullbrightMode { GAMMA, NIGHT_VISION }

	public enum KeyMode { HOLD, TOGGLE }

	public enum SortOrder { CREATIVE_ORDER, NAME }

	public enum HotbarRow { CYCLE, TOP, MIDDLE, BOTTOM }

	public enum ClickerMode { WHEN_READY, FIXED_CPS }

	public enum ClickerButton { LEFT, RIGHT }
}
