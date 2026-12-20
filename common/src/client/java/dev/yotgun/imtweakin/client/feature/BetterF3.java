package dev.yotgun.imtweakin.client.feature;

import dev.yotgun.imtweakin.client.config.Choices.F3Style;
import dev.yotgun.imtweakin.client.config.Modules;
import java.util.Collection;
import java.util.OptionalLong;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.debug.DebugCustomRenderer;
import net.minecraft.client.gui.components.debug.DebugFact;
import net.minecraft.client.gui.components.debug.DebugGroup;
import net.minecraft.client.gui.components.debug.DebugGroups;
import net.minecraft.client.gui.components.debug.DebugScreenDisplayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * #75 Better F3: while the module is on, the F3 screen shows only the sections chosen in the settings, in one or
 * two columns, in vanilla's look, on the menu's rounded panels, or as plain shadowed text, plus a few facts
 * vanilla doesn't have. With the module off the F3 screen is untouched vanilla.
 *
 * <p>Vanilla's own entries still decide what each section contains (Debug Options, F3 + F6).
 */
public final class BetterF3 {
	private static @Nullable DebugScreenDisplayer cachedTarget;
	private static @Nullable DebugScreenDisplayer cachedFilter;

	private BetterF3() {
	}

	public static boolean active() {
		return Modules.BETTER_F3.enabled();
	}

	public static F3Style style() {
		return active() ? Modules.BETTER_F3_STYLE.get() : F3Style.VANILLA;
	}

	/** Whether a section is shown. Sections the settings don't name (from other mods) are always shown. */
	public static boolean shows(final DebugGroup group) {
		if (!active()) {
			return true;
		}

		if (group == DebugGroups.POSITION) {
			return Modules.BETTER_F3_POSITION.get();
		}

		if (group == DebugGroups.LOOKING_AT_BLOCK || group == DebugGroups.LOOKING_AT_FLUID || group == DebugGroups.LOOKING_AT_ENTITY) {
			return Modules.BETTER_F3_LOOKING_AT.get();
		}

		if (group == DebugGroups.LIGHT) {
			return Modules.BETTER_F3_LIGHT.get();
		}

		if (group == DebugGroups.MEMORY || group == DebugGroups.PERFORMANCE_IMPACTORS || group == DebugGroups.SYSTEM_SPECS
			|| group == DebugGroups.CHUNK_RENDERING) {
			return Modules.BETTER_F3_PERFORMANCE.get();
		}

		if (group == DebugGroups.HEIGHTMAP || group == DebugGroups.CHUNK_GENERATION || group == DebugGroups.SPAWN_COUNTS) {
			return Modules.BETTER_F3_WORLD.get();
		}

		if (group == DebugGroups.MISC) {
			return Modules.BETTER_F3_OTHER.get();
		}

		if (group == DebugGroups.HELP) {
			return Modules.BETTER_F3_HELP.get();
		}

		return true;
	}

	/** Passes everything vanilla's entries add through, except the sections that are turned off. Reuses one wrapper per displayer. */
	public static DebugScreenDisplayer filter(final DebugScreenDisplayer displayer) {
		if (cachedTarget == displayer && cachedFilter != null) {
			return cachedFilter;
		}
		cachedTarget = displayer;
		cachedFilter = new DebugScreenDisplayer() {
			@Override
			public void addPriorityLine(final String line) {
				if (Modules.BETTER_F3_TOP.get()) {
					displayer.addPriorityLine(line);
				}
			}

			@Override
			public void addToGroup(final DebugGroup group, final Collection<String> lines) {
				if (shows(group)) {
					displayer.addToGroup(group, lines);
				}
			}

			@Override
			public void addToGroup(final DebugGroup group, final String lines) {
				if (shows(group)) {
					displayer.addToGroup(group, lines);
				}
			}

			@Override
			public void addFactToGroup(final DebugGroup group, final String name, final Consumer<DebugFact> builder) {
				if (shows(group)) {
					displayer.addFactToGroup(group, name, builder);
				}
			}

			@Override
			public void addToGroup(final DebugGroup group, final DebugCustomRenderer customRenderer) {
				if (shows(group)) {
					displayer.addToGroup(group, customRenderer);
				}
			}
		};
		return cachedFilter;
	}

	/** The facts vanilla doesn't show. Uses Position section when enabled, or Misc when Position is hidden. */
	public static void addExtras(final DebugScreenDisplayer displayer, final Minecraft minecraft) {
		LocalPlayer player = minecraft.player;
		if (!active() || player == null || minecraft.level == null) {
			return;
		}

		DebugGroup targetGroup = Modules.BETTER_F3_POSITION.get() ? DebugGroups.POSITION : DebugGroups.MISC;
		if (!shows(targetGroup)) {
			return;
		}
		if (Modules.BETTER_F3_SLIME.get() && !minecraft.showOnlyReducedInfo() && minecraft.level.dimension() == Level.OVERWORLD) {
			OptionalLong seed = WorldOverlays.seed();
			ChunkPos chunk = player.chunkPosition();
			displayer.addFactToGroup(targetGroup, "Slime Chunk", fact -> fact.text(
				seed.isEmpty() ? "unknown seed" : WorldOverlays.isSlimeChunk(seed.getAsLong(), chunk.x(), chunk.z()) ? "yes" : "no"
			));
		}

		if (Modules.BETTER_F3_FOOD.get()) {
			FoodData food = player.getFoodData();
			displayer.addFactToGroup(targetGroup, "Food", fact -> fact.value(food.getFoodLevel())
				.text(" Saturation: ").formattedValue("%.1f", food.getSaturationLevel()));
		}
	}
}
