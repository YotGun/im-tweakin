package dev.yotgun.imtweakin.client.hud.element;

import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.hud.HudModule;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Util;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;

/** #33: your block position, which way you face, the biome and the matching Nether/Overworld position. */
public final class CoordinatesHud extends HudModule {
	private final List<Component> lines = new ArrayList<>();

	public CoordinatesHud() {
		super(Modules.COORDINATES);
	}

	@Override
	protected boolean stabilizeWidth() {
		return true;
	}

	@Override
	protected boolean prepare(final boolean preview) {
		this.lines.clear();
		Entity camera = this.minecraft.getCameraEntity();
		Level level = this.minecraft.level;
		if (camera == null || level == null) {
			if (!preview) {
				return false;
			}

			this.add(Component.translatable("imtweakin.hud.coordinates", value(0), value(64), value(0)));
			if (Modules.COORDINATES_DIRECTION.get()) {
				this.add(Component.translatable("imtweakin.hud.facing", value(Component.translatable("imtweakin.hud.direction.south")), "+Z"));
			}

			if (Modules.COORDINATES_NETHER.get()) {
				this.add(Component.translatable("imtweakin.hud.coordinates.nether", value(0), value(0)));
			}
		} else {
			// Servers can hide positions with the reducedDebugInfo game rule (F3 hides them then too); only the
			// direction is left.
			boolean reduced = this.minecraft.player != null && this.minecraft.player.isReducedDebugInfo();
			int x = camera.getBlockX();
			int y = camera.getBlockY();
			int z = camera.getBlockZ();
			if (!reduced) {
				this.add(Component.translatable("imtweakin.hud.coordinates", value(x), value(y), value(z)));
			}

			if (Modules.COORDINATES_DIRECTION.get()) {
				Direction facing = camera.getDirection();
				String axis = (facing.getAxisDirection() == Direction.AxisDirection.POSITIVE ? "+" : "-") + facing.getAxis().getName().toUpperCase(Locale.ROOT);
				this.add(Component.translatable("imtweakin.hud.facing", value(Component.translatable("imtweakin.hud.direction." + facing.getSerializedName())), axis));
			}

			if (Modules.COORDINATES_BIOME.get() && !reduced) {
				level.getBiome(camera.blockPosition()).unwrapKey().ifPresent(key ->
					this.add(value(Component.translatable(biomeKey(key)))));
			}

			if (Modules.COORDINATES_NETHER.get() && !reduced) {
				ResourceKey<Level> dimension = level.dimension();
				if (dimension == Level.OVERWORLD) {
					this.add(Component.translatable("imtweakin.hud.coordinates.nether", value(Math.floorDiv(x, 8)), value(Math.floorDiv(z, 8))));
				} else if (dimension == Level.NETHER) {
					this.add(Component.translatable("imtweakin.hud.coordinates.overworld", value(x * 8), value(z * 8)));
				}
			}
		}

		if (this.lines.isEmpty()) {
			if (!preview) {
				return false;
			}

			// Still something to grab and move in the HUD editor.
			this.add(Component.translatable("imtweakin.hud.coordinates", value(0), value(64), value(0)));
		}

		int w = 0;
		for (Component line : this.lines) {
			w = Math.max(w, this.font().width(line));
		}

		this.width = w;
		this.height = this.lines.size() * LINE - 1;
		return true;
	}

	private static String biomeKey(final ResourceKey<Biome> key) {
		return Util.makeDescriptionId("biome", key.identifier());
	}

	private void add(final Component line) {
		this.lines.add(line);
	}

	@Override
	protected void draw(final GuiGraphicsExtractor graphics) {
		for (int i = 0; i < this.lines.size(); i++) {
			this.line(graphics, this.lines.get(i), i * LINE, LABEL);
		}
	}
}
