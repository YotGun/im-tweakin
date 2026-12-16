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
	private final List<Integer> colors = new ArrayList<>();

	public CoordinatesHud() {
		super(Modules.COORDINATES);
	}

	@Override
	protected boolean prepare(final boolean preview) {
		this.lines.clear();
		this.colors.clear();
		Entity camera = this.minecraft.getCameraEntity();
		Level level = this.minecraft.level;
		if (camera == null || level == null) {
			if (!preview) {
				return false;
			}

			this.add(Component.translatable("imtweakin.hud.coordinates", 0, 64, 0), WHITE);
			if (Modules.COORDINATES_DIRECTION.get()) {
				this.add(Component.translatable("imtweakin.hud.facing", Component.translatable("imtweakin.hud.direction.south"), "+Z"), GRAY);
			}

			if (Modules.COORDINATES_NETHER.get()) {
				this.add(Component.translatable("imtweakin.hud.coordinates.nether", 0, 0), GRAY);
			}
		} else {
			int x = camera.getBlockX();
			int y = camera.getBlockY();
			int z = camera.getBlockZ();
			this.add(Component.translatable("imtweakin.hud.coordinates", x, y, z), WHITE);
			if (Modules.COORDINATES_DIRECTION.get()) {
				Direction facing = camera.getDirection();
				String axis = (facing.getAxisDirection() == Direction.AxisDirection.POSITIVE ? "+" : "-") + facing.getAxis().getName().toUpperCase(Locale.ROOT);
				this.add(Component.translatable("imtweakin.hud.facing", Component.translatable("imtweakin.hud.direction." + facing.getSerializedName()), axis), GRAY);
			}

			if (Modules.COORDINATES_BIOME.get()) {
				level.getBiome(camera.blockPosition()).unwrapKey().ifPresent(key ->
					this.add(Component.translatable(biomeKey(key)), GRAY));
			}

			if (Modules.COORDINATES_NETHER.get()) {
				ResourceKey<Level> dimension = level.dimension();
				if (dimension == Level.OVERWORLD) {
					this.add(Component.translatable("imtweakin.hud.coordinates.nether", Math.floorDiv(x, 8), Math.floorDiv(z, 8)), GRAY);
				} else if (dimension == Level.NETHER) {
					this.add(Component.translatable("imtweakin.hud.coordinates.overworld", x * 8, z * 8), GRAY);
				}
			}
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

	private void add(final Component line, final int color) {
		this.lines.add(line);
		this.colors.add(color);
	}

	@Override
	protected void draw(final GuiGraphicsExtractor graphics) {
		for (int i = 0; i < this.lines.size(); i++) {
			this.line(graphics, this.lines.get(i), i * LINE, this.colors.get(i));
		}
	}
}
