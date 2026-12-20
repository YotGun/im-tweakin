package dev.yotgun.imtweakin.client.hud.element;

import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.hud.HudModule;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobCategory;
import org.jspecify.annotations.Nullable;

/**
 * Entity &amp; Chunk Info HUD: shows local hostile/passive mob counts and current chunk &amp; region coordinates.
 * Respects reduced debug info for chunk/region coordinates and merges cleanly into Unified Bar mode.
 */
public final class ChunkEntityHud extends HudModule {
	private int hostile;
	private int passive;
	private int other;
	private long lastSampleTick = Long.MIN_VALUE;
	private @Nullable Component text;

	public ChunkEntityHud() {
		super(Modules.CHUNK_ENTITY_HUD);
	}

	@Override
	protected boolean stabilizeWidth() {
		return true;
	}

	private void sampleEntities() {
		ClientLevel level = this.minecraft.level;
		if (level == null) {
			return;
		}
		long gameTime = level.getGameTime();
		if (gameTime - this.lastSampleTick < 10 && gameTime >= this.lastSampleTick) {
			return;
		}
		this.lastSampleTick = gameTime;
		int h = 0;
		int p = 0;
		int o = 0;
		for (Entity entity : level.entitiesForRendering()) {
			MobCategory cat = entity.getType().getCategory();
			if (cat == MobCategory.MONSTER) {
				h++;
			} else if (cat == MobCategory.CREATURE || cat == MobCategory.AXOLOTLS || cat == MobCategory.WATER_CREATURE) {
				p++;
			} else if (cat != MobCategory.MISC) {
				o++;
			}
		}
		this.hostile = h;
		this.passive = p;
		this.other = o;
	}

	private @Nullable Component buildText(final boolean preview) {
		boolean showMobs = Modules.CHUNK_ENTITY_SHOW_MOBS.get();
		boolean reduced = !preview && this.minecraft.showOnlyReducedInfo();
		boolean showChunk = Modules.CHUNK_ENTITY_SHOW_CHUNK.get() && !reduced;
		boolean showRegion = Modules.CHUNK_ENTITY_SHOW_REGION.get() && !reduced;
		if (!showMobs && !showChunk && !showRegion) {
			return null;
		}

		MutableComponent out = Component.empty();
		boolean any = false;
		if (showMobs) {
			int h = preview ? 14 : this.hostile;
			int p = preview ? 9 : this.passive;
			if (!preview) {
				sampleEntities();
				h = this.hostile;
				p = this.passive;
			}
			out.append(Component.literal("M ").withColor(LABEL))
				.append(Component.literal(String.valueOf(h)).withColor(h >= 60 ? WARNING : VALUE))
				.append(Component.literal("/").withColor(LABEL))
				.append(Component.literal(String.valueOf(p)).withColor(GOOD));
			any = true;
		}

		if (showChunk || showRegion) {
			int cx;
			int cz;
			if (preview || this.minecraft.player == null) {
				cx = 12;
				cz = -7;
			} else {
				BlockPos pos = this.minecraft.player.blockPosition();
				cx = pos.getX() >> 4;
				cz = pos.getZ() >> 4;
			}
			if (showChunk) {
				if (any) {
					out.append(Component.literal(" | ").withColor(0x959CAA));
				}
				out.append(Component.literal("C ").withColor(LABEL))
					.append(Component.literal(cx + ", " + cz).withColor(VALUE));
				any = true;
			}
			if (showRegion) {
				if (any) {
					out.append(Component.literal(" | ").withColor(0x959CAA));
				}
				out.append(Component.literal("r." + (cx >> 5) + "." + (cz >> 5)).withColor(VALUE));
			}
		}
		return out;
	}

	@Override
	public @Nullable Component unifiedSegment(final boolean preview) {
		return buildText(preview);
	}

	@Override
	protected boolean prepare(final boolean preview) {
		this.text = buildText(preview);
		if (this.text == null) {
			return false;
		}
		this.width = font().width(this.text);
		this.height = textHeight(1);
		return true;
	}

	@Override
	protected void draw(final GuiGraphicsExtractor graphics) {
		if (this.text != null) {
			line(graphics, this.text, 0, VALUE);
		}
	}
}
