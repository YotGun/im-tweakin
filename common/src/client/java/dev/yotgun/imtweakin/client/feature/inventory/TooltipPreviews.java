package dev.yotgun.imtweakin.client.feature.inventory;

import dev.yotgun.imtweakin.client.config.Modules;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.renderer.state.MapRenderState;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import net.minecraft.world.item.MapItem;
import org.jspecify.annotations.Nullable;

/**
 * Tooltip images for #49 (shulker box and ender chest contents) and #50 (maps). The container grid is drawn
 * with the slots of the shulker box screen's own texture and the map with the map background texture, so
 * resource packs restyle both.
 */
public final class TooltipPreviews {
	private static final Identifier SHULKER_TEXTURE = Identifier.withDefaultNamespace("textures/gui/container/shulker_box.png");
	private static final Identifier MAP_BACKGROUND = Identifier.withDefaultNamespace("textures/map/map_background.png");
	/** Vanilla's dye colours, used to tint the slots of dyed shulker boxes. */
	private static final int[] DYE_COLORS = {
		0xF9FFFE, 0xF9801D, 0xC74EBD, 0x3AB3DA, 0xFED83D, 0x80C71F, 0xF38BAA, 0x474F52,
		0x9D9D97, 0x169C9C, 0x8932B8, 0x3C44AA, 0x835432, 0x5E7C16, 0xB02E26, 0x1D1D21
	};

	private TooltipPreviews() {
	}

	/** The tooltip image to use instead of the item's own, if any. */
	public static Optional<TooltipComponent> image(final ItemStack stack) {
		ContainerTooltip container = container(stack);
		if (container != null) {
			return Optional.of(container);
		}

		if (Modules.MAP_PREVIEW.enabled() && (!Modules.MAP_PREVIEW_SHIFT.get() || Minecraft.getInstance().hasShiftDown())) {
			MapId id = stack.get(DataComponents.MAP_ID);
			Minecraft minecraft = Minecraft.getInstance();
			if (id != null && minecraft.level != null && MapItem.getSavedData(id, minecraft.level) != null) {
				return Optional.of(new MapTooltip(id));
			}
		}

		return Optional.empty();
	}

	public static boolean containerShown(final ItemStack stack) {
		return container(stack) != null;
	}

	/** Whether the preview is on but waits for Shift, so the tooltip can say so. */
	public static boolean waitingForShift(final ItemStack stack) {
		if (Minecraft.getInstance().hasShiftDown()) {
			return false;
		}

		if (Modules.MAP_PREVIEW.enabled() && Modules.MAP_PREVIEW_SHIFT.get()) {
			MapId id = stack.get(DataComponents.MAP_ID);
			Minecraft minecraft = Minecraft.getInstance();
			if (id != null && minecraft.level != null && MapItem.getSavedData(id, minecraft.level) != null) {
				return true;
			}
		}

		return Modules.SHULKER_PREVIEW.enabled() && Modules.SHULKER_PREVIEW_SHIFT.get() && items(stack) != null;
	}

	private static @Nullable ContainerTooltip container(final ItemStack stack) {
		if (!Modules.SHULKER_PREVIEW.enabled() || Modules.SHULKER_PREVIEW_SHIFT.get() && !Minecraft.getInstance().hasShiftDown()) {
			return null;
		}

		List<ItemStack> items = items(stack);
		if (items == null) {
			return null;
		}

		int columns = items.size() <= 5 ? items.size() : items.size() == 9 ? 3 : 9;
		int rows = Math.min(Math.max(1, (Minecraft.getInstance().getWindow().getGuiScaledHeight() - 64) / 18), Math.ceilDiv(items.size(), columns));
		int tint = -1;
		if (stack.getItem() instanceof BlockItem block && block.getBlock() instanceof ShulkerBoxBlock shulker && shulker.getColor() != null) {
			// Halfway between white and the dye colour, so the slots stay light enough to see the items.
			tint = ARGB.opaque(ARGB.srgbLerp(0.5F, 0xFFFFFF, DYE_COLORS[shulker.getColor().getId()]));
		}

		return new ContainerTooltip(items, columns, rows, tint);
	}

	/** The items to preview: a container item's contents, or the remembered ender chest. */
	private static @Nullable List<ItemStack> items(final ItemStack stack) {
		if (stack.is(Items.ENDER_CHEST)) {
			return Modules.SHULKER_PREVIEW_ENDER.get() ? EnderChestCache.items(Minecraft.getInstance()) : null;
		}

		ItemContainerContents contents = stack.get(DataComponents.CONTAINER);
		if (contents == null || !contents.nonEmptyItems().iterator().hasNext()) {
			return null;
		}

		boolean shulker = stack.getItem() instanceof BlockItem block && block.getBlock() instanceof ShulkerBoxBlock;
		NonNullList<ItemStack> items = NonNullList.withSize(shulker ? 27 : Math.max(contents.size(), 1), ItemStack.EMPTY);
		contents.copyInto(items);
		return items;
	}

	public static @Nullable ClientTooltipComponent create(final TooltipComponent component) {
		return switch (component) {
			case ContainerTooltip container -> new ClientContainerTooltip(container);
			case MapTooltip map -> new ClientMapTooltip(map.id());
			default -> null;
		};
	}

	public record ContainerTooltip(List<ItemStack> items, int columns, int rows, int tint) implements TooltipComponent {
	}

	public record MapTooltip(MapId id) implements TooltipComponent {
	}

	private record ClientContainerTooltip(ContainerTooltip data) implements ClientTooltipComponent {
		@Override
		public int getHeight(final Font font) {
			return this.data.rows() * 18 + 4;
		}

		@Override
		public int getWidth(final Font font) {
			return this.data.columns() * 18;
		}

		@Override
		public void extractImage(final Font font, final int x, final int y, final int w, final int h, final GuiGraphicsExtractor graphics) {
			int columns = this.data.columns();
			for (int row = 0; row < this.data.rows(); row++) {
				// The slot grid of shulker_box.png has 3 rows starting at (7, 17); wrap with % 3 so >27-slot containers never sample invalid UVs.
				graphics.blit(GuiPipeline.TEXTURED, SHULKER_TEXTURE, x, y + row * 18, 7.0F, 17.0F + (row % 3) * 18, columns * 18, 18, 256, 256, this.data.tint());
			}

			List<ItemStack> items = this.data.items();
			int capacity = columns * this.data.rows();
			int visible = items.size() > capacity ? capacity - 1 : items.size();
			if (visible < items.size()) {
				graphics.text(font, "+" + (items.size() - visible), x + (columns - 1) * 18, y + (this.data.rows() - 1) * 18 + 5, -1);
			}
			for (int i = 0; i < visible; i++) {
				ItemStack stack = items.get(i);
				if (!stack.isEmpty()) {
					int itemX = x + 1 + (i % columns) * 18;
					int itemY = y + 1 + (i / columns) * 18;
					graphics.item(stack, itemX, itemY, i);
					graphics.itemDecorations(font, stack, itemX, itemY);
				}
			}
		}
	}

	private static final class ClientMapTooltip implements ClientTooltipComponent {
		/** 128 map pixels plus the 7 pixel border of the map background on each side. */
		private static final int FULL = 142;
		private final MapId id;
		private final MapRenderState state = new MapRenderState();

		private ClientMapTooltip(final MapId id) {
			this.id = id;
		}

		private static int size() {
			return Math.round(FULL * (float) Modules.MAP_PREVIEW_SCALE.get() * 0.75F);
		}

		@Override
		public int getHeight(final Font font) {
			return size() + 2;
		}

		@Override
		public int getWidth(final Font font) {
			return size();
		}

		@Override
		public void extractImage(final Font font, final int x, final int y, final int w, final int h, final GuiGraphicsExtractor graphics) {
			Minecraft minecraft = Minecraft.getInstance();
			MapItemSavedData data = minecraft.level != null ? MapItem.getSavedData(this.id, minecraft.level) : null;
			if (data == null) {
				return;
			}

			float scale = size() / (float) FULL;
			graphics.pose().pushMatrix();
			graphics.pose().translate(x, y);
			graphics.pose().scale(scale, scale);
			graphics.blit(GuiPipeline.TEXTURED, MAP_BACKGROUND, 0, 0, 0.0F, 0.0F, FULL, FULL, FULL, FULL);
			graphics.pose().translate(7.0F, 7.0F);
			minecraft.getMapRenderer().extractRenderState(this.id, data, this.state);
			graphics.map(this.state);
			graphics.pose().popMatrix();
		}
	}
}
