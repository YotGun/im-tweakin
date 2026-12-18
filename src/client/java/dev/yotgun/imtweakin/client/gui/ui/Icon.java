package dev.yotgun.imtweakin.client.gui.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.resources.model.sprite.SpriteId;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * A 16×16 picture of a Minecraft item (or a GUI sprite such as the crosshair), used as the icon of a feature or category.
 *
 * <p>In a world the real item is drawn (so blocks such as chests show in 3D and compasses spin). Items can't
 * be created before a world is loaded, so on the title screen a flat item texture is drawn instead.
 */
public final class Icon {
	private final @Nullable Item item;
	private final @Nullable SpriteId texture;
	/** A sprite from the GUI atlas (textures/gui/sprites), drawn at its own size in the middle of the 16×16 square. */
	private final @Nullable Identifier guiSprite;
	private final int spriteSize;
	private @Nullable ItemStack stack;

	private Icon(final @Nullable Item item, final @Nullable SpriteId texture, final @Nullable Identifier guiSprite, final int spriteSize) {
		this.item = item;
		this.texture = texture;
		this.guiSprite = guiSprite;
		this.spriteSize = spriteSize;
	}

	private Icon(final @Nullable Item item, final SpriteId texture) {
		this(item, texture, null, 16);
	}

	/** The item in a world, {@code texture} (a file in textures/item) on the title screen. */
	public static Icon of(final Item item, final String texture) {
		return new Icon(item, new SpriteId(TextureAtlas.LOCATION_ITEMS, Identifier.withDefaultNamespace("item/" + texture)));
	}

	/** The item in a world, the block texture {@code texture} (a file in textures/block) on the title screen. */
	public static Icon block(final Item item, final String texture) {
		return new Icon(item, new SpriteId(TextureAtlas.LOCATION_BLOCKS, Identifier.withDefaultNamespace("block/" + texture)));
	}

	/** Always the flat item texture, e.g. for textures that are not an item of their own ("elytra_broken"). */
	public static Icon texture(final String texture) {
		return new Icon(null, new SpriteId(TextureAtlas.LOCATION_ITEMS, Identifier.withDefaultNamespace("item/" + texture)));
	}

	/** A GUI sprite such as "hud/crosshair", {@code size} pixels square, centred in the icon. */
	public static Icon guiSprite(final String sprite, final int size) {
		return new Icon(null, null, Identifier.withDefaultNamespace(sprite), size);
	}

	public void draw(final GuiGraphicsExtractor graphics, final int x, final int y) {
		if (this.item != null && Minecraft.getInstance().level != null) {
			if (this.stack == null) {
				this.stack = new ItemStack(this.item);
			}

			graphics.fakeItem(this.stack, x, y);
		} else {
			this.drawFlat(graphics, x, y);
		}
	}

	/** Always the flat texture, so the icon looks the same everywhere (used for small map markers). */
	public void drawFlat(final GuiGraphicsExtractor graphics, final int x, final int y) {
		if (this.guiSprite != null) {
			int offset = (16 - this.spriteSize) / 2;
			graphics.blitSprite(GuiPipeline.TEXTURED, this.guiSprite, x + offset, y + offset, this.spriteSize, this.spriteSize);
		} else if (this.texture != null) {
			graphics.blitSprite(GuiPipeline.TEXTURED, graphics.getSprite(this.texture), x, y, 16, 16);
		}
	}

	/** Draws the icon {@code scale} times as big (whole numbers keep the pixels crisp). */
	public void draw(final GuiGraphicsExtractor graphics, final int x, final int y, final int scale) {
		if (scale == 1) {
			this.draw(graphics, x, y);
			return;
		}

		graphics.pose().pushMatrix();
		graphics.pose().translate(x, y);
		graphics.pose().scale(scale);
		this.draw(graphics, 0, 0);
		graphics.pose().popMatrix();
	}
}
