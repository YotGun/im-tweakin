package dev.yotgun.imtweakin.client.feature.survival;

import dev.yotgun.imtweakin.ImTweakin;
import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.feature.WorldOverlays;
import java.util.OptionalLong;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.debug.DebugGroups;
import net.minecraft.client.gui.components.debug.DebugScreenDisplayer;
import net.minecraft.client.gui.components.debug.DebugScreenEntry;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import org.jspecify.annotations.Nullable;

/**
 * #75 Better debug screen. Vanilla's F3 screen is already split into entries that can each be shown or hidden
 * (Debug Options, F3 + F6), so instead of a second debug screen this adds entries for what vanilla is missing.
 * They show up in vanilla's Debug Options list and are off until turned on there.
 */
public final class DebugEntries {
	public static final ResourceKey<DebugScreenEntry> SLIME_CHUNK = key("slime_chunk");
	public static final ResourceKey<DebugScreenEntry> FOOD_STATS = key("food_stats");

	private DebugEntries() {
	}

	private static ResourceKey<DebugScreenEntry> key(final String name) {
		return ResourceKey.create(ClientRegistries.DEBUG_SCREEN_ENTRY, Identifier.fromNamespaceAndPath(ImTweakin.MOD_ID, name));
	}

	/** Whether the slime chunk check under the player is shown. Needs the seed (singleplayer or typed in). */
	public static final class SlimeChunk implements DebugScreenEntry {
		@Override
		public void display(
			final DebugScreenDisplayer displayer, final @Nullable Level level, final @Nullable LevelChunk clientChunk, final @Nullable LevelChunk serverChunk
		) {
			Player player = Minecraft.getInstance().player;
			if (!Modules.BETTER_F3.enabled() || player == null || level == null || level.dimension() != Level.OVERWORLD) {
				return;
			}

			OptionalLong seed = WorldOverlays.seed();
			if (seed.isEmpty()) {
				displayer.addFactToGroup(DebugGroups.MISC, "Slime Chunk", fact -> fact.text("unknown seed"));
				return;
			}

			ChunkPos chunk = player.chunkPosition();
			boolean slime = WorldOverlays.isSlimeChunk(seed.getAsLong(), chunk.x(), chunk.z());
			displayer.addFactToGroup(DebugGroups.MISC, "Slime Chunk", fact -> fact.value(slime ? "yes" : "no"));
		}
	}

	/** Hunger and saturation. Vanilla doesn't show saturation anywhere. */
	public static final class FoodStats implements DebugScreenEntry {
		@Override
		public void display(
			final DebugScreenDisplayer displayer, final @Nullable Level level, final @Nullable LevelChunk clientChunk, final @Nullable LevelChunk serverChunk
		) {
			Player player = Minecraft.getInstance().player;
			if (!Modules.BETTER_F3.enabled() || player == null) {
				return;
			}

			FoodData food = player.getFoodData();
			displayer.addFactToGroup(
				DebugGroups.MISC,
				"Food",
				fact -> fact.value(food.getFoodLevel()).text(" Saturation: ").formattedValue("%.1f", food.getSaturationLevel())
			);
		}
	}
}
