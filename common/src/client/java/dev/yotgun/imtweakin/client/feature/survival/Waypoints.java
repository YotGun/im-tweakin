package dev.yotgun.imtweakin.client.feature.survival;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.yotgun.imtweakin.client.config.DataStore;
import dev.yotgun.imtweakin.client.config.Modules;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import dev.yotgun.imtweakin.client.gui.ui.Draw;
import dev.yotgun.imtweakin.client.gui.ui.Theme;
import java.util.Comparator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * #64 Waypoints and #63 the death waypoint. Waypoints are saved per world (or server) in
 * {@code config/imtweakin-data.json} and drawn with vanilla's gizmos: a beam, a box around the block and a
 * label that stays readable at any distance.
 */
public final class Waypoints {
	/** The 16 dye colours, used for new waypoints in turn and offered in the waypoint screen. */
	public static final int[] COLORS = {
		0xF9FFFE, 0xF9801D, 0xC74EBD, 0x3AB3DA, 0xFED83D, 0x80C71F, 0xF38BAA, 0x474F52,
		0x9D9D97, 0x169C9C, 0x8932B8, 0x3C44AA, 0x835432, 0x5E7C16, 0xB02E26, 0x1D1D21
	};
	public static final int DEATH_COLOR = 0xB02E26;
	/** Maximum number of recent death waypoints kept before rotating out the oldest. */
	private static final int MAX_DEATH_WAYPOINTS = 5;
	/** Beyond this distance, only labels render (beams and boxes cull for performance and visual clarity). */
	private static final double MAX_BEAM_DISTANCE = 512.0;

	private static final List<Waypoint> WAYPOINTS = new ArrayList<>();
	private static @Nullable String loadedWorld;

	public static void invalidate() {
		loadedWorld = null;
		WAYPOINTS.clear();
	}

	private Waypoints() {
	}

	/** The current world's waypoints (all dimensions), or an empty list outside a world. */
	public static List<Waypoint> list(final Minecraft minecraft) {
		String world = DataStore.worldKey(minecraft);
		if (world == null) {
			WAYPOINTS.clear();
			loadedWorld = null;
			return WAYPOINTS;
		}

		if (!world.equals(loadedWorld)) {
			loadedWorld = world;
			WAYPOINTS.clear();
			JsonArray json = DataStore.waypoints(world);
			if (json != null) {
				for (JsonElement element : json) {
					if (element instanceof JsonObject object) {
						Waypoint waypoint = Waypoint.fromJson(object);
						if (waypoint != null) {
							WAYPOINTS.add(waypoint);
						}
					}
				}
			}
		}

		return WAYPOINTS;
	}

	public static void save(final Minecraft minecraft) {
		String world = DataStore.worldKey(minecraft);
		if (world == null || !world.equals(loadedWorld)) {
			return;
		}

		JsonArray json = new JsonArray();
		for (Waypoint waypoint : WAYPOINTS) {
			json.add(waypoint.toJson());
		}

		DataStore.setWaypoints(world, json);
		DataStore.save();
	}

	/** Adds a waypoint where the player stands (the waypoint key). */
	private static boolean taken(List<Waypoint> list, String name) {
		return list.stream().anyMatch(w -> name.equals(w.name));
	}

	public static void addHere(final Minecraft minecraft) {
		if (minecraft.player == null || minecraft.level == null || !Modules.WAYPOINTS.enabled()) {
			return;
		}

		List<Waypoint> list = list(minecraft);
		int number = 1;
		while (taken(list, Component.translatable("imtweakin.waypoints.default_name", number).getString())) {
			number++;
		}
		Waypoint waypoint = new Waypoint(
			Component.translatable("imtweakin.waypoints.default_name", number).getString(),
			minecraft.player.blockPosition(),
			minecraft.level.dimension().identifier().toString(),
			COLORS[(number - 1) % COLORS.length]
		);
		list.add(waypoint);
		save(minecraft);
		minecraft.gui.hud.getChat().addClientSystemMessage(Component.translatable(
			"imtweakin.waypoints.added", Component.literal(waypoint.name).withColor(waypoint.color), coordinates(waypoint.pos())
		));
	}

	/** Adds a waypoint somewhere else than where the player stands, e.g. at a structure on the seed map. */
	public static void add(final Minecraft minecraft, final String name, final BlockPos pos, final String dimension, final int color) {
		if (minecraft.level == null) {
			return;
		}

		list(minecraft).add(new Waypoint(name, pos, dimension, color));
		save(minecraft);
	}

	/** Adds a death waypoint where the player just died, keeping up to {@link #MAX_DEATH_WAYPOINTS} recent deaths. */
	public static void setDeath(final Minecraft minecraft, final BlockPos pos, final String dimension) {
		List<Waypoint> list = list(minecraft);
		int deathCount = 0;
		for (Waypoint w : list) {
			if (w.death) {
				deathCount++;
			}
		}
		while (deathCount >= MAX_DEATH_WAYPOINTS) {
			for (int i = 0; i < list.size(); i++) {
				if (list.get(i).death) {
					list.remove(i);
					deathCount--;
					break;
				}
			}
		}

		String base = Component.translatable("imtweakin.waypoints.death").getString();
		String name = base;
		int suffix = 1;
		while (taken(list, name)) {
			name = base + " #" + (++suffix);
		}
		Waypoint waypoint = new Waypoint(name, pos, dimension, DEATH_COLOR);
		waypoint.death = true;
		list.add(waypoint);
		save(minecraft);
	}

	public static MutableComponent coordinates(final BlockPos pos) {
		return Component.translatable("imtweakin.waypoints.coordinates", pos.getX(), pos.getY(), pos.getZ());
	}

	/** "Overworld", "The Nether", "The End", or the ID for modded dimensions. */
	public static Component dimensionName(final String dimension) {
		Identifier id = Identifier.tryParse(dimension);
		if (id == null) {
			return Component.literal(dimension);
		}

		String key = "imtweakin.dimension." + id.getNamespace() + "." + id.getPath();
		return Component.translatableWithFallback(key, id.toString());
	}

	/** Called while the level is extracted for rendering, with the other world overlays. */
	public static void emit(final Minecraft minecraft, final double camX, final double camY, final double camZ) {
		ClientLevel level = minecraft.level;
		if (!Modules.WAYPOINTS.enabled() || level == null) {
			return;
		}

		String dimension = level.dimension().identifier().toString();
		Vec3 camera = new Vec3(camX, camY, camZ);
		List<Label> labels = new ArrayList<>();
		for (Waypoint waypoint : list(minecraft)) {
			if (!waypoint.visible || !waypoint.dimension.equals(dimension)) {
				continue;
			}

			BlockPos pos = waypoint.pos();
			int color = ARGB.opaque(waypoint.color);
			Vec3 center = Vec3.atCenterOf(pos);
			double distance = camera.distanceTo(center);
			if (Modules.WAYPOINTS_BEAM.get() && distance <= MAX_BEAM_DISTANCE) {
				Gizmos.line(
					new Vec3(center.x, level.getMinY(), center.z), new Vec3(center.x, level.getMaxY() + 1.0, center.z), ARGB.color(170, waypoint.color), 4.0F
				);
				if (distance <= 128.0) {
					Gizmos.cuboid(pos, 0.02F, GizmoStyle.strokeAndFill(color, 2.0F, ARGB.color(48, waypoint.color)));
				}
			}

			String text = waypoint.cachedLabel(Modules.WAYPOINTS_DISTANCE.get() ? Math.round(distance) : -1L);

			// Labels are drawn on the HUD as glass cards, so they stay the same size and readable at any distance.
			labels.add(new Label(center.add(0.0, 1.0, 0.0), text, color, distance));
		}
		// Farthest first, so nearer labels are drawn on top.
		labels.sort(Comparator.comparingDouble(Label::distance).reversed());
		pendingLabels = labels;
	}

	private record Label(Vec3 pos, String text, int color, double distance) {}

	/** Labels gathered by the latest {@link #emit}, drawn by {@link #drawLabels} on the HUD of the same frame. */
	private static volatile List<Label> pendingLabels = List.of();

	/** Draws each visible waypoint's name above it in a glass card (rounded translucent chip with a hairline border). */
	public static void drawLabels(final GuiGraphicsExtractor graphics) {
		Minecraft minecraft = Minecraft.getInstance();
		List<Label> labels = pendingLabels;
		if (labels.isEmpty() || !Modules.WAYPOINTS.enabled() || minecraft.level == null) {
			return;
		}

		var camera = minecraft.gameRenderer.mainCamera();
		Vec3 eye = camera.position();
		var forward = camera.forwardVector();
		Font font = minecraft.font;
		int screenW = graphics.guiWidth();
		int screenH = graphics.guiHeight();
		// 100% Text Size is half the normal GUI text scale, which keeps labels small next to the world.
		float size = Modules.WAYPOINTS_TEXT_SIZE.getFloat() * 0.5F;
		for (Label label : labels) {
			Vec3 offset = label.pos().subtract(eye);
			// Skip anything behind the camera; projecting it would mirror it onto the screen.
			if (offset.x * forward.x() + offset.y * forward.y() + offset.z * forward.z() <= 0.05) {
				continue;
			}

			Vec3 ndc = minecraft.gameRenderer.projectPointToScreen(label.pos());
			int width = font.width(label.text()) + 8;
			int height = 13;
			// The card's bottom centre sits on the waypoint; Text Size scales the card around that point.
			float anchorX = (float) ((ndc.x + 1.0) * 0.5 * screenW);
			float anchorY = (float) ((1.0 - ndc.y) * 0.5 * screenH);
			if (anchorX + width * size / 2 < 0 || anchorX - width * size / 2 > screenW || anchorY < 0 || anchorY - height * size > screenH) {
				continue;
			}

			graphics.pose().pushMatrix();
			graphics.pose().translate(anchorX, anchorY);
			graphics.pose().scale(size);
			int x = -width / 2;
			int y = -height;
			Draw.round(graphics, x, y, width, height, Theme.hudBackground(), 2);
			Draw.outline(graphics, x, y, width, height, Theme.HAIRLINE, 2);
			// Dark waypoint colours (gray, black, navy) are lifted towards white so the name stays readable on the glass.
			int textColor = Theme.luminance(label.color()) < 0.15F ? Theme.mix(label.color(), Theme.TEXT, 0.55F) : label.color();
			Draw.text(graphics, font, Component.literal(label.text()), x + 4, y + 3, textColor);
			graphics.pose().popMatrix();
		}
	}

	public static final class Waypoint {
		public String name;
		public int x;
		public int y;
		public int z;
		public final String dimension;
		public int color;
		public boolean visible = true;
		public boolean death;
		private @Nullable String cachedName;
		private long cachedDistance = Long.MIN_VALUE;
		private String cachedLabel = "";

		String cachedLabel(final long distance) {
			if (distance != this.cachedDistance || !this.name.equals(this.cachedName)) {
				this.cachedName = this.name;
				this.cachedDistance = distance;
				this.cachedLabel = distance < 0L ? this.name : this.name + " (" + distance + "m)";
			}
			return this.cachedLabel;
		}

		Waypoint(final String name, final BlockPos pos, final String dimension, final int color) {
			this.name = name;
			this.x = pos.getX();
			this.y = pos.getY();
			this.z = pos.getZ();
			this.dimension = dimension;
			this.color = color & 0xFFFFFF;
		}

		public BlockPos pos() {
			return new BlockPos(this.x, this.y, this.z);
		}

		JsonObject toJson() {
			JsonObject json = new JsonObject();
			json.addProperty("name", this.name);
			json.addProperty("x", this.x);
			json.addProperty("y", this.y);
			json.addProperty("z", this.z);
			json.addProperty("dimension", this.dimension);
			json.addProperty("color", String.format(Locale.ROOT, "#%06X", this.color));
			json.addProperty("visible", this.visible);
			if (this.death) {
				json.addProperty("death", true);
			}

			return json;
		}

		static @Nullable Waypoint fromJson(final JsonObject json) {
			try {
				Waypoint waypoint = new Waypoint(
					json.get("name").getAsString(),
					new BlockPos(json.get("x").getAsInt(), json.get("y").getAsInt(), json.get("z").getAsInt()),
					json.get("dimension").getAsString(),
					Integer.parseInt(json.get("color").getAsString().replace("#", ""), 16)
				);
				waypoint.visible = !json.has("visible") || json.get("visible").getAsBoolean();
				waypoint.death = json.has("death") && json.get("death").getAsBoolean();
				return waypoint;
			} catch (RuntimeException e) {
				return null;
			}
		}
	}
}
