package dev.yotgun.imtweakin.client.feature.render;

import dev.yotgun.imtweakin.client.config.Modules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.gui.contextualbar.ContextualBar;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.WaypointStyle;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.TickRateManager;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.waypoints.PartialTickSupplier;
import net.minecraft.world.waypoints.TrackedWaypoint;
import net.minecraft.world.waypoints.Waypoint;

/**
 * Better Locator Bar: player heads instead of coloured dots, and two ways of keeping the XP bar visible while the
 * locator bar is shown. With Dots on XP Bar the dots sit on the XP bar itself. With Above XP Bar the locator bar gets
 * its own row above the XP bar, and the hearts, hunger and everything above them move up by {@link #ROW} to make room.
 *
 * <p>Vanilla shows one contextual bar at a time. The bar mixins make every bar that can share the slot (locator,
 * experience and the mount's jump bar) draw the same thing in these modes, so whichever one vanilla picks looks right.
 */
public final class LocatorBarTweak {
	/** The height the Above XP Bar row adds: the 5px bar and a 1px gap. */
	public static final int ROW = 6;
	private static final Identifier BACKGROUND = Identifier.withDefaultNamespace("hud/locator_bar_background");
	private static final Identifier ARROW_UP = Identifier.withDefaultNamespace("hud/locator_bar_arrow_up");
	private static final Identifier ARROW_DOWN = Identifier.withDefaultNamespace("hud/locator_bar_arrow_down");
	private static final int DOT = 9;
	private static final int HEAD = 8;
	private static final double VISIBLE_DEGREES = 60.0;

	private LocatorBarTweak() {
	}

	public static boolean enabled() {
		return Modules.BETTER_LOCATOR_BAR.enabled();
	}

	/** Whether a locator bar would be shown at all: the server is sending waypoints. */
	private static boolean hasWaypoints(final Minecraft minecraft) {
		return minecraft.player != null && minecraft.player.connection.getWaypointManager().hasWaypoints();
	}

	private static boolean hasExperience(final Minecraft minecraft) {
		return minecraft.gameMode != null && minecraft.gameMode.hasExperience();
	}

	/** Dots on XP Bar is in effect: the XP bar stays and the dots are drawn on it. */
	public static boolean dotsOnXp(final Minecraft minecraft) {
		return enabled() && Modules.LOCATOR_BAR_ON_XP.get() && hasExperience(minecraft);
	}

	/** Above XP Bar is in effect: the locator bar has its own row above the XP bar. */
	public static boolean aboveXp(final Minecraft minecraft) {
		return enabled() && !Modules.LOCATOR_BAR_ON_XP.get() && Modules.LOCATOR_BAR_ABOVE_XP.get() && hasExperience(minecraft);
	}

	/** Whether the locator bar should hand its slot to the XP bar. */
	public static boolean keepsXpBar(final Minecraft minecraft) {
		return dotsOnXp(minecraft) || aboveXp(minecraft);
	}

	/** How far up the hearts, hunger, XP level and item name move: one row while the Above XP Bar row is showing. */
	public static int shift(final Minecraft minecraft) {
		return aboveXp(minecraft) && hasWaypoints(minecraft) ? ROW : 0;
	}

	/** After the experience or jump bar's background: the Above XP Bar row's background. */
	public static void afterBackground(final GuiGraphicsExtractor graphics, final ContextualBar bar) {
		Minecraft minecraft = Minecraft.getInstance();
		if (shift(minecraft) > 0) {
			graphics.blitSprite(GuiPipeline.TEXTURED, BACKGROUND, bar.left(minecraft.getWindow()), bar.top(minecraft.getWindow()) - ROW, ContextualBar.WIDTH, ContextualBar.HEIGHT);
		}
	}

	/** After the experience or jump bar: the dots, either on the bar itself or on the row above it. */
	public static void afterBar(final GuiGraphicsExtractor graphics, final ContextualBar bar, final boolean experience) {
		Minecraft minecraft = Minecraft.getInstance();
		if (!hasWaypoints(minecraft)) {
			return;
		}

		int top = bar.top(minecraft.getWindow());
		if (shift(minecraft) > 0) {
			drawDots(graphics, top - ROW);
		} else if (experience && dotsOnXp(minecraft)) {
			drawDots(graphics, top);
		}
	}

	/**
	 * Vanilla's locator dots, with player heads when that setting is on. Waypoints are visited farthest first so the
	 * nearest ends up on top, like vanilla.
	 */
	public static void drawDots(final GuiGraphicsExtractor graphics, final int top) {
		Minecraft minecraft = Minecraft.getInstance();
		Entity camera = minecraft.getCameraEntity();
		ClientPacketListener connection = minecraft.getConnection();
		if (camera == null || connection == null) {
			return;
		}

		Level level = camera.level();
		TickRateManager tickRate = level.tickRateManager();
		PartialTickSupplier partialTick = entity -> graphics.deltaTracker().getGameTimeDeltaPartialTick(!tickRate.isEntityFrozen(entity));
		boolean heads = Modules.LOCATOR_BAR_HEADS.get();
		int middle = Mth.ceil((graphics.guiWidth() - DOT) / 2.0F);
		connection.getWaypointManager().forEachWaypoint(camera, waypoint -> {
			if (waypoint.id().left().map(camera.getUUID()::equals).orElse(false)) {
				return;
			}

			double angle = waypoint.yawAngleToCamera(level, minecraft.gameRenderer.mainCamera(), partialTick);
			if (angle <= -VISIBLE_DEGREES || angle > VISIBLE_DEGREES) {
				return;
			}

			int x = middle + Mth.floor(angle * 173.0 / 2.0 / VISIBLE_DEGREES);
			PlayerInfo player = heads ? waypoint.id().left().map(connection::getPlayerInfo).orElse(null) : null;
			if (player != null) {
				// A 1px dark rim keeps the face readable over the bar and the sky, centred where the dot would be.
				graphics.fill(x - 1, top - 3, x + HEAD + 1, top - 3 + HEAD + 2, 0xC0000000);
				PlayerFaceExtractor.extractRenderState(graphics, player.getSkin(), x, top - 2, HEAD);
			} else {
				Waypoint.Icon icon = waypoint.icon();
				WaypointStyle style = minecraft.gui.hud.getWaypointStyles().get(icon.style);
				float distance = Mth.sqrt((float) waypoint.distanceSquared(camera));
				int color = icon.color.orElseGet(() -> waypoint.id().map(
					uuid -> ARGB.setBrightness(ARGB.color(255, uuid.hashCode()), 0.9F),
					name -> ARGB.setBrightness(ARGB.color(255, name.hashCode()), 0.9F)));
				graphics.blitSprite(GuiPipeline.TEXTURED, style.sprite(distance), x, top - 2, DOT, DOT, color);
			}

			TrackedWaypoint.PitchDirection pitch = waypoint.pitchDirectionToCamera(level, minecraft.gameRenderer, partialTick);
			if (pitch != TrackedWaypoint.PitchDirection.NONE) {
				boolean down = pitch == TrackedWaypoint.PitchDirection.DOWN;
				// Heads are a pixel taller than dots on each side, so their arrows sit a pixel further out.
				int reach = player != null ? 7 : 6;
				graphics.blitSprite(GuiPipeline.TEXTURED, down ? ARROW_DOWN : ARROW_UP, x + 1, top + (down ? reach : -reach), 7, 5);
			}
		});
	}
}
