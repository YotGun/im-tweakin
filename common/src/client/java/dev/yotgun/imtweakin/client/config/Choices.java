package dev.yotgun.imtweakin.client.config;

/** The enums used by {@link ChoiceSetting}s. Display names: {@code imtweakin.choice.<name>}. */
public final class Choices {
	private Choices() {
	}

	public enum TotemModel { TOTEM, OWN_SKIN, PLAYER_SKIN }

	/** Smart holds a totem only when you could die; Always keeps one in the offhand all the time. */
	public enum AutoTotemMode { SMART, ALWAYS }

	/** Stop: you can't walk off edges at all. Sneak: you crouch at the edge, like holding sneak. */
	public enum SafeWalkMode { STOP, SNEAK }

	public enum DurabilityDisplay { PERCENT, NUMBER, BAR }

	public enum HudLayout { VERTICAL, HORIZONTAL }

	public enum TiltDirection { FROM_ATTACKER, CLASSIC }

	public enum CooldownStyle { NUMBER, BAR }

	public enum HealthTargets { PLAYERS, MOBS, ALL }

	public enum ClockFormat { TWENTY_FOUR_HOUR, TWELVE_HOUR }

	public enum SpeedUnit { BLOCKS_PER_SECOND, KILOMETERS_PER_HOUR }

	public enum LightOverlayMode { SPAWNABLE, ALL_BLOCKS }

	public enum FullbrightMode { GAMMA, NIGHT_VISION }

	public enum KeyMode { HOLD, TOGGLE }

	public enum SortOrder { CREATIVE_ORDER, NAME, COUNT, ID, RARITY }

	public enum HotbarRow { CYCLE, TOP, MIDDLE, BOTTOM }

	public enum ClickerMode { WHEN_READY, FIXED_CPS }

	public enum ClickerButton { LEFT, RIGHT }

	public enum F3Layout { BOTH_SIDES, LEFT_SIDE, RIGHT_SIDE }

	public enum F3Style { VANILLA, MODERN, MINIMAL }

	/** DEFAULT, then the vanilla boss bar colours in their own order. */
	public enum WeatherMode { CLEAR, RAIN, THUNDER }

	public enum BossBarColour { DEFAULT, PINK, BLUE, RED, GREEN, YELLOW, PURPLE, WHITE }

	/** Better Crosshair shapes. Brackets is the cross with an L in each corner, a favourite from PvP packs. */
	public enum CrosshairShape { CROSS, DOT, CIRCLE, T_SHAPE, X, BRACKETS }

	/** Invert is vanilla's look: the crosshair is the opposite of whatever is behind it. */
	public enum CrosshairColorMode { INVERT, SOLID }

	/** Visual style of HUD elements (General → Interface). */
	public enum HudStyle { GLASS, MINIMAL, ACCENT_BORDER, PLAIN, UNIFIED }

	/** Radius Overlays render geometry. */
	public enum RadiusStyle { HORIZONTAL_CIRCLE, THREE_RINGS, SPHERE_GRID }

	/** Radius Overlays center behavior for player-relative despawn spheres. */
	public enum RadiusAnchorMode { FOLLOW_PLAYER, ANCHORED }

	/** Motion Blur rendering mode. */
	public enum MotionBlurMode { HYBRID, CAMERA, ACCUMULATION }

	/** Mouse Tuning angle-snapping axes. */
	public enum SnapAxes { HORIZONTAL_ONLY, BOTH }
}
