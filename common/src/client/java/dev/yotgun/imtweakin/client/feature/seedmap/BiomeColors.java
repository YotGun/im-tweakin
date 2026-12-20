package dev.yotgun.imtweakin.client.feature.seedmap;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.level.biome.Biome;

/**
 * Map colours for biomes. Vanilla biomes use the colours of Amidst and Chunkbase, which most players already
 * know from those maps (deep blue oceans, orange deserts, white snow). Biomes from data packs or mods get a
 * stable colour made from their ID.
 */
final class BiomeColors {
	private static final Map<String, Integer> VANILLA = Map.ofEntries(
		Map.entry("ocean", 0x000070),
		Map.entry("deep_ocean", 0x000030),
		Map.entry("warm_ocean", 0x0000AC),
		Map.entry("lukewarm_ocean", 0x000090),
		Map.entry("deep_lukewarm_ocean", 0x000040),
		Map.entry("cold_ocean", 0x202070),
		Map.entry("deep_cold_ocean", 0x202038),
		Map.entry("frozen_ocean", 0x7070D6),
		Map.entry("deep_frozen_ocean", 0x404090),
		Map.entry("river", 0x0000FF),
		Map.entry("frozen_river", 0xA0A0FF),
		Map.entry("beach", 0xFAD55F),
		Map.entry("snowy_beach", 0xFAF0C0),
		Map.entry("stony_shore", 0xA2A284),
		Map.entry("plains", 0x8DB360),
		Map.entry("sunflower_plains", 0xB5DB88),
		Map.entry("snowy_plains", 0xFFFFFF),
		Map.entry("ice_spikes", 0xB4DCDC),
		Map.entry("desert", 0xFA9418),
		Map.entry("swamp", 0x07F9B2),
		Map.entry("mangrove_swamp", 0x2CCC8E),
		Map.entry("forest", 0x056621),
		Map.entry("flower_forest", 0x2D8E49),
		Map.entry("birch_forest", 0x307444),
		Map.entry("old_growth_birch_forest", 0x589C6C),
		Map.entry("dappled_forest", 0x4C8A2E),
		Map.entry("dark_forest", 0x40511A),
		Map.entry("pale_garden", 0x9EA59A),
		Map.entry("taiga", 0x0B6659),
		Map.entry("snowy_taiga", 0x31554A),
		Map.entry("old_growth_pine_taiga", 0x596651),
		Map.entry("old_growth_spruce_taiga", 0x818E79),
		Map.entry("savanna", 0xBDB25F),
		Map.entry("savanna_plateau", 0xA79D64),
		Map.entry("windswept_savanna", 0xE5DA87),
		Map.entry("windswept_hills", 0x606060),
		Map.entry("windswept_gravelly_hills", 0x888888),
		Map.entry("windswept_forest", 0x507050),
		Map.entry("jungle", 0x537B09),
		Map.entry("sparse_jungle", 0x628B17),
		Map.entry("bamboo_jungle", 0x768E14),
		Map.entry("badlands", 0xD94515),
		Map.entry("eroded_badlands", 0xFF6D3D),
		Map.entry("wooded_badlands", 0xB09765),
		Map.entry("meadow", 0x60A445),
		Map.entry("cherry_grove", 0xFF91C8),
		Map.entry("grove", 0x47726C),
		Map.entry("snowy_slopes", 0xC4C4C4),
		Map.entry("frozen_peaks", 0xB0B3CE),
		Map.entry("jagged_peaks", 0xDCDCC8),
		Map.entry("stony_peaks", 0x7B8F74),
		Map.entry("mushroom_fields", 0xFF00FF),
		Map.entry("dripstone_caves", 0x4E3012),
		Map.entry("lush_caves", 0x283C00),
		Map.entry("deep_dark", 0x031F29),
		Map.entry("sulfur_caves", 0xB3A136),
		Map.entry("ice_caves", 0x8FC6E0),
		Map.entry("nether_wastes", 0xBF3B3B),
		Map.entry("soul_sand_valley", 0x5E3830),
		Map.entry("crimson_forest", 0xDD0808),
		Map.entry("warped_forest", 0x49907B),
		Map.entry("basalt_deltas", 0x403636),
		Map.entry("the_end", 0x8C7FD9),
		Map.entry("end_highlands", 0xD8D59A),
		Map.entry("end_midlands", 0xB4B07A),
		Map.entry("end_barrens", 0x8A8660),
		Map.entry("small_end_islands", 0x2A2540),
		Map.entry("the_void", 0x000000)
	);
	private static final Map<Identifier, Integer> CACHE = new ConcurrentHashMap<>();

	private BiomeColors() {
	}

	/** Opaque ARGB colour of {@code biome} on the map. */
	static int color(final Holder<Biome> biome) {
		Identifier id = biome.unwrapKey().map(key -> key.identifier()).orElse(null);
		if (id != null) {
			Integer cached = CACHE.get(id);
			if (cached != null) {
				return cached;
			}
		}

		Integer known = id != null && id.getNamespace().equals(Identifier.DEFAULT_NAMESPACE) ? VANILLA.get(id.getPath()) : null;
		int color;
		if (known != null) {
			color = ARGB.opaque(known);
		} else {
			// A muted colour from the ID's hash, so the same biome always gets the same colour.
			float hue = ((id == null ? biome.hashCode() : id.hashCode()) & 0xFFFF) / 65536.0F;
			color = ARGB.opaque(Mth.hsvToRgb(hue, 0.45F, 0.7F));
		}

		if (id != null) {
			CACHE.put(id, color);
		}
		return color;
	}
}
