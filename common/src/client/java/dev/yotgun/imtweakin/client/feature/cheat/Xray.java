package dev.yotgun.imtweakin.client.feature.cheat;

import dev.yotgun.imtweakin.client.config.ConfigManager;
import dev.yotgun.imtweakin.client.ImTweakinClient;
import dev.yotgun.imtweakin.client.config.Modules;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Xray (from Meteor Client): only the picked blocks are drawn, fully lit, so ores and other blocks can be seen
 * through the ground. Everything else is left out when chunks are built, faces next to hidden blocks are drawn,
 * and cave culling is turned off so nothing behind solid ground is skipped. Chunks are rebuilt when it is turned on
 * or off or the list changes (see {@code ResourceWatcher}).
 *
 * <p>Works with the vanilla and Fabric (Indigo) renderers, and with Sodium through its own hooks ({@code SodiumMeshingTaskMixin}).
 */
public final class Xray {
	public static final String DEFAULT_BLOCKS = String.join(", ",
		"minecraft:coal_ore", "minecraft:deepslate_coal_ore",
		"minecraft:copper_ore", "minecraft:deepslate_copper_ore",
		"minecraft:iron_ore", "minecraft:deepslate_iron_ore",
		"minecraft:gold_ore", "minecraft:deepslate_gold_ore", "minecraft:nether_gold_ore",
		"minecraft:redstone_ore", "minecraft:deepslate_redstone_ore",
		"minecraft:lapis_ore", "minecraft:deepslate_lapis_ore",
		"minecraft:diamond_ore", "minecraft:deepslate_diamond_ore",
		"minecraft:emerald_ore", "minecraft:deepslate_emerald_ore",
		"minecraft:nether_quartz_ore", "minecraft:ancient_debris",
		"minecraft:spawner", "minecraft:trial_spawner"
	);

	/** Read by chunk building threads, so swapped as a whole. */
	private record RenderState(boolean active, boolean fluids, Set<Block> blocks, String key) {}
	private static final RenderState OFF = new RenderState(false, false, Set.of(), "");
	private static volatile RenderState current = OFF;
	private static Set<Block> shown = Set.of();

	public static void reset() {
		current = OFF;
	}

	private static String parsedFrom = "";

	private Xray() {
	}

	/** Whether chunks are being built with Xray. */
	public static boolean active() {
		return current.active;
	}

	/** Whether a block is left out of chunks right now. */
	public static boolean hides(final BlockState state) {
		RenderState snapshot = current;
		return snapshot.active && !state.isAir() && !snapshot.blocks.contains(state.getBlock());
	}

	/** Whether the fluid of a hidden block is left out too. */
	public static boolean hidesFluid(final BlockState state) {
		RenderState snapshot = current;
		return snapshot.active && !snapshot.fluids && !snapshot.blocks.contains(state.getBlock());
	}

	/**
	 * Brings the state chunk building reads up to date with the settings, and returns what it depends on so the
	 * caller can rebuild chunks when it changes. Called every client tick on the main thread.
	 */
	public static String key() {
		if (!Modules.XRAY.enabled()) {
			reset();
			return "";
		}
		String list = Modules.XRAY_BLOCKS.get();
		if (!list.equals(parsedFrom)) {
			parsedFrom = list;
			Set<Block> blocks = new HashSet<>();
			for (String entry : Modules.XRAY_BLOCKS.picked()) {
				Identifier id = Identifier.tryParse(entry);
				if (id != null) {
					BuiltInRegistries.BLOCK.getOptional(id).filter(block -> block != Blocks.AIR).ifPresent(blocks::add);
				}
			}

			shown = Set.copyOf(blocks);
		}

		boolean fluids = Modules.XRAY_FLUIDS.get();
		if (!current.active || current.blocks != shown || current.fluids != fluids) {
			current = new RenderState(true, fluids, shown, "xray:" + fluids + list);
		}
		return current.key;
	}

	/** The Xray key: turns the module on or off. While it's locked (no cheats, no approval) the key does nothing at all. */
	public static void toggle(final Minecraft minecraft) {
		if (Modules.XRAY.locked()) {
			return;
		}

		boolean on = !Modules.XRAY.switchedOn();
		Modules.XRAY.setEnabled(on);
		ConfigManager.save();
		ImTweakinClient.showToggle(minecraft, Modules.XRAY);
	}

	/** Every block, sorted by id, for the block picker. */
	public static List<String> blockChoices() {
		List<String> ids = new ArrayList<>();
		for (Identifier id : BuiltInRegistries.BLOCK.keySet()) {
			if (!id.equals(BuiltInRegistries.BLOCK.getKey(Blocks.AIR))) {
				ids.add(id.toString());
			}
		}

		ids.sort(null);
		return ids;
	}

	public static Component blockName(final String id) {
		Identifier parsed = Identifier.tryParse(id);
		Block block = parsed == null ? null : BuiltInRegistries.BLOCK.getOptional(parsed).orElse(null);
		return block == null ? Component.literal(id) : block.getName();
	}
}
