package dev.yotgun.imtweakin.client.feature.seedmap;

import dev.yotgun.imtweakin.client.gui.ui.Icon;
import java.util.Locale;
import net.minecraft.core.Holder;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.levelgen.structure.Structure;
import org.jspecify.annotations.Nullable;

/**
 * The structures the seed map shows, grouped the way players think of them (one "Village" for all five village
 * styles, one "Ruined Portal" for every variant). The item hints at the structure, like the icons on Chunkbase:
 * a bell for villages, an eye of ender for strongholds.
 */
public enum StructureKind {
	VILLAGE("village", Icon.of(Items.BELL, "bell"), 0xF2C14E, 0xFED83D, 8.0F),
	PILLAGER_OUTPOST("pillager_outpost", Icon.of(Items.CROSSBOW, "crossbow_standby"), 0xB0A28C, 0x474F52, 8.0F),
	DESERT_PYRAMID("desert_pyramid", Icon.block(Items.CHISELED_SANDSTONE, "chiseled_sandstone"), 0xF4D58D, 0xF9801D, 8.0F),
	JUNGLE_TEMPLE("jungle_temple", Icon.block(Items.MOSSY_COBBLESTONE, "mossy_cobblestone"), 0x8DBA5B, 0x5E7C16, 8.0F),
	SWAMP_HUT("swamp_hut", Icon.of(Items.CAULDRON, "cauldron"), 0x7FA37A, 0x8932B8, 8.0F),
	IGLOO("igloo", Icon.of(Items.SNOWBALL, "snowball"), 0xE6F4FF, 0xF9FFFE, 8.0F),
	OCEAN_MONUMENT("ocean_monument", Icon.of(Items.PRISMARINE_SHARD, "prismarine_shard"), 0x5FD3C4, 0x169C9C, 16.0F),
	WOODLAND_MANSION("woodland_mansion", Icon.of(Items.TOTEM_OF_UNDYING, "totem_of_undying"), 0xC9A15E, 0x835432, 32.0F),
	STRONGHOLD("stronghold", Icon.of(Items.ENDER_EYE, "ender_eye"), 0x4CD69E, 0x80C71F, 32.0F),
	MINESHAFT("mineshaft", Icon.of(Items.CHEST_MINECART, "chest_minecart"), 0xB98B5E, 0x835432, 3.0F),
	BURIED_TREASURE("buried_treasure", Icon.of(Items.HEART_OF_THE_SEA, "heart_of_the_sea"), 0x3FB6F0, 0x3AB3DA, 3.0F),
	SHIPWRECK("shipwreck", Icon.of(Items.OAK_BOAT, "oak_boat"), 0xC79A62, 0x835432, 8.0F),
	OCEAN_RUIN("ocean_ruin", Icon.of(Items.TRIDENT, "trident"), 0x8FB8A8, 0x169C9C, 6.0F),
	RUINED_PORTAL("ruined_portal", Icon.block(Items.CRYING_OBSIDIAN, "crying_obsidian"), 0xA764E8, 0x8932B8, 8.0F),
	ANCIENT_CITY("ancient_city", Icon.of(Items.ECHO_SHARD, "echo_shard"), 0x2FA3A3, 0x3C44AA, 16.0F),
	TRAIL_RUINS("trail_ruins", Icon.of(Items.BRUSH, "brush"), 0xD39A6A, 0xF9801D, 8.0F),
	TRIAL_CHAMBERS("trial_chambers", Icon.of(Items.TRIAL_KEY, "trial_key"), 0xE07B39, 0xF9801D, 8.0F),
	ABANDONED_CAMP("abandoned_camp", Icon.of(Items.CAMPFIRE, "campfire"), 0xF08A4B, 0xF38BAA, 8.0F),
	FORTRESS("fortress", Icon.of(Items.BLAZE_ROD, "blaze_rod"), 0xF0B03A, 0xB02E26, 16.0F),
	BASTION("bastion", Icon.block(Items.GILDED_BLACKSTONE, "gilded_blackstone"), 0xE2C24A, 0xFED83D, 16.0F),
	END_CITY("end_city", Icon.of(Items.SHULKER_SHELL, "shulker_shell"), 0xC59BE0, 0xC74EBD, 16.0F),
	/** Structures added by data packs or mods: shown with their ID. */
	OTHER("other", Icon.of(Items.PAPER, "paper"), 0xD0D0D0, 0x9D9D97, 8.0F);

	private final String id;
	private final Icon icon;
	private final int color;
	private final int waypointColor;
	private final float maxBlocksPerPixel;

	StructureKind(final String id, final Icon icon, final int color, final int waypointColor, final float maxBlocksPerPixel) {
		this.id = id;
		this.icon = icon;
		this.color = color;
		this.waypointColor = waypointColor;
		this.maxBlocksPerPixel = maxBlocksPerPixel;
	}

	public String id() {
		return this.id;
	}

	public Icon icon() {
		return this.icon;
	}

	/** Marker colour (RGB) for when the map is too far out for icons. */
	public int color() {
		return this.color;
	}

	/** One of the 16 dye colours, for a waypoint added from the map. */
	public int waypointColor() {
		return this.waypointColor;
	}

	/**
	 * Common structures (mineshafts, buried treasure) would bury the map in icons when zoomed far out, so each kind
	 * shows as an icon up to this many blocks per pixel, then as a small dot.
	 */
	public float maxBlocksPerPixel() {
		return this.maxBlocksPerPixel;
	}

	/** Further out than this the kind isn't shown at all: it would only be noise, and slow to find. */
	public float maxBlocksPerPixelForDots() {
		return this.maxBlocksPerPixel * 2.0F;
	}

	public Component displayName() {
		return Component.translatable("imtweakin.seed_map.structure." + this.id);
	}

	/** A shorter name where the full one is long ("Outpost"), for the narrow list beside the map. */
	public Component shortName() {
		String key = "imtweakin.seed_map.structure." + this.id + ".short";
		return Language.getInstance().has(key) ? Component.translatable(key) : this.displayName();
	}

	/**
	 * The name of one structure: the style for villages and other variants ("Desert Village", "Beached
	 * Shipwreck"), otherwise the name of its kind. Unknown structures show their ID.
	 */
	public static Component nameOf(final ResourceKey<Structure> key, final StructureKind kind) {
		Identifier id = key.identifier();
		if (kind == OTHER) {
			return Component.literal(id.toString());
		}

		String variant = "imtweakin.seed_map.structure." + id.getPath();
		return Language.getInstance().has(variant) ? Component.translatable(variant) : kind.displayName();
	}

	/** Which kind a structure belongs to, or {@code null} for ones the map leaves out (nether fossils). */
	public static @Nullable StructureKind of(final Holder<Structure> structure) {
		ResourceKey<Structure> key = structure.unwrapKey().orElse(null);
		if (key == null) {
			return OTHER;
		}

		Identifier id = key.identifier();
		if (!id.getNamespace().equals(Identifier.DEFAULT_NAMESPACE)) {
			return OTHER;
		}

		String path = id.getPath().toLowerCase(Locale.ROOT);
		if (path.startsWith("village")) {
			return VILLAGE;
		} else if (path.startsWith("mineshaft")) {
			return MINESHAFT;
		} else if (path.startsWith("shipwreck")) {
			return SHIPWRECK;
		} else if (path.startsWith("ocean_ruin")) {
			return OCEAN_RUIN;
		} else if (path.startsWith("ruined_portal")) {
			return RUINED_PORTAL;
		} else if (path.startsWith("abandoned_camp")) {
			return ABANDONED_CAMP;
		}

		return switch (path) {
			case "pillager_outpost" -> PILLAGER_OUTPOST;
			case "desert_pyramid" -> DESERT_PYRAMID;
			case "jungle_pyramid" -> JUNGLE_TEMPLE;
			case "swamp_hut" -> SWAMP_HUT;
			case "igloo" -> IGLOO;
			case "monument" -> OCEAN_MONUMENT;
			case "mansion" -> WOODLAND_MANSION;
			case "stronghold" -> STRONGHOLD;
			case "buried_treasure" -> BURIED_TREASURE;
			case "ancient_city" -> ANCIENT_CITY;
			case "trail_ruins" -> TRAIL_RUINS;
			case "trial_chambers" -> TRIAL_CHAMBERS;
			case "fortress" -> FORTRESS;
			case "bastion_remnant" -> BASTION;
			case "end_city" -> END_CITY;
			case "nether_fossil" -> null;
			default -> OTHER;
		};
	}
}
