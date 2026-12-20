package dev.yotgun.imtweakin.client.feature.misc;

import dev.yotgun.imtweakin.client.config.DataStore;
import dev.yotgun.imtweakin.client.config.Modules;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.ARGB;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Breadcrumbs: a line along the path you walked, so you can find your way back. The trail has no length limit:
 * it stays until it is cleared (the key, or the clear options).
 */
public final class Breadcrumbs {
	/** Where you walked, and in which dimension, so each dimension only draws its own trail. */
	private record Crumb(Vec3 pos, ResourceKey<Level> dimension) {
	}

	private static final int MAX_CRUMBS = 4096;
	private static final Deque<Crumb> CRUMBS = new ArrayDeque<>();
	private static @Nullable ResourceKey<Level> dimension;
	private static @Nullable String lastWorldKey;
	private static boolean wasDead;
	private static boolean inWorld;

	private Breadcrumbs() {
	}

	public static void clear() {
		CRUMBS.clear();
	}

	public static void tick(final Minecraft minecraft) {
		LocalPlayer player = minecraft.player;
		if (player == null || minecraft.level == null) {
			if (inWorld && Modules.BREADCRUMBS_CLEAR_LEAVE.get()) {
				clear();
			}

			inWorld = false;
			dimension = null;
			return;
		}

		inWorld = true;
		String worldKey = DataStore.worldKey(minecraft);
		if (worldKey != null) {
			if (lastWorldKey != null && !lastWorldKey.equals(worldKey)) {
				clear();
			}
			lastWorldKey = worldKey;
		}

		ResourceKey<Level> current = minecraft.level.dimension();
		if (dimension != null && dimension != current && Modules.BREADCRUMBS_CLEAR_DIMENSION.get()) {
			clear();
		}

		dimension = current;
		boolean dead = player.isDeadOrDying();
		if (dead && !wasDead && Modules.BREADCRUMBS_CLEAR_DEATH.get()) {
			clear();
		}

		wasDead = dead;
		if (!Modules.BREADCRUMBS.enabled() || dead || player.isSpectator()) {
			return;
		}

		Vec3 pos = player.position();
		Crumb last = lastIn(current);
		double spacing = Modules.BREADCRUMBS_SPACING.get();
		if (last == null || last.pos().distanceToSqr(pos) >= spacing * spacing) {
			if (CRUMBS.size() >= MAX_CRUMBS) {
				CRUMBS.removeFirst();
			}
			CRUMBS.addLast(new Crumb(pos, current));
		}
	}

	private static @Nullable Crumb lastIn(final ResourceKey<Level> level) {
		Iterator<Crumb> it = CRUMBS.descendingIterator();
		while (it.hasNext()) {
			Crumb crumb = it.next();
			if (crumb.dimension() == level) {
				return crumb;
			}
		}

		return null;
	}

	public static void emit(final Minecraft minecraft) {
		if (!Modules.BREADCRUMBS.enabled() || CRUMBS.size() < 2 || minecraft.level == null) {
			return;
		}

		ResourceKey<Level> level = minecraft.level.dimension();
		Vec3 camera = minecraft.gameRenderer.mainCamera().position();
		// Only the part of the trail within render distance is drawn, so a very long trail stays cheap.
		double reach = (minecraft.options.getEffectiveRenderDistance() + 1) * 16.0;
		double reachSqr = reach * reach;
		int colour = ARGB.opaque(Modules.BREADCRUMBS_COLOUR.get());
		double gap = Math.max(8.0, Modules.BREADCRUMBS_SPACING.get() * 10.0);
		Vec3 previous = null;
		for (Crumb crumb : CRUMBS) {
			if (crumb.dimension() != level) {
				continue;
			}

			Vec3 point = crumb.pos();
			// A long jump between two points is a teleport (or a respawn), not a path to draw.
			if (previous != null && previous.distanceToSqr(point) <= gap * gap
				&& (point.distanceToSqr(camera) <= reachSqr || previous.distanceToSqr(camera) <= reachSqr)) {
				Gizmos.line(previous.add(0.0, 0.1, 0.0), point.add(0.0, 0.1, 0.0), colour, 2.0F);
			}

			previous = point;
		}
	}
}
