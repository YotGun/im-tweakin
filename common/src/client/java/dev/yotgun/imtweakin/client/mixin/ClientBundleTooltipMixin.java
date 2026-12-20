package dev.yotgun.imtweakin.client.mixin;

import dev.yotgun.imtweakin.client.feature.inventory.BundlePreview;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientBundleTooltip;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.component.BundleContents;
import org.apache.commons.lang3.math.Fraction;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Bundle Preview: every item in a wider grid, laid out like vanilla's (filled from the bottom right). */
@Mixin(ClientBundleTooltip.class)
abstract class ClientBundleTooltipMixin {
	@Unique
	private static final Identifier SLOT_BACKGROUND = Identifier.withDefaultNamespace("container/bundle/slot_background");
	@Unique
	private static final Identifier SLOT_HIGHLIGHT_BACK = Identifier.withDefaultNamespace("container/bundle/slot_highlight_back");
	@Unique
	private static final Identifier SLOT_HIGHLIGHT_FRONT = Identifier.withDefaultNamespace("container/bundle/slot_highlight_front");
	@Unique
	private static final int SLOT = 24;

	@Shadow
	@Final
	private BundleContents contents;

	@Shadow
	private void extractSelectedItemTooltip(final Font font, final GuiGraphicsExtractor graphics, final int x, final int y, final int w) {
	}

	@Shadow
	private static void extractProgressbar(final int x, final int y, final Font font, final GuiGraphicsExtractor graphics, final Fraction weight) {
	}

	@Shadow
	private static int getContentXOffset(final int tooltipWidth) {
		return 0;
	}

	@Inject(method = "getWidth", at = @At("HEAD"), cancellable = true)
	private void imtweakin$width(final Font font, final CallbackInfoReturnable<Integer> cir) {
		if (BundlePreview.active() && !this.contents.isEmpty()) {
			cir.setReturnValue(Math.max(96, BundlePreview.columns(this.contents.size()) * SLOT));
		}
	}

	@Inject(method = "gridSizeY", at = @At("HEAD"), cancellable = true)
	private void imtweakin$rows(final CallbackInfoReturnable<Integer> cir) {
		if (BundlePreview.active()) {
			cir.setReturnValue(BundlePreview.rows(this.contents.size()));
		}
	}

	@Inject(method = "extractBundleWithItemsTooltip", at = @At("HEAD"), cancellable = true)
	private void imtweakin$extractAll(
		final Font font, final int x, final int y, final int w, final int h, final GuiGraphicsExtractor graphics, final Fraction weight, final CallbackInfo ci
	) {
		if (!BundlePreview.active()) {
			return;
		}

		ci.cancel();
		List<ItemStackTemplate> items = this.contents.items();
		int size = items.size();
		int columns = BundlePreview.columns(size);
		int rows = BundlePreview.rows(size);
		int right = x + (w + columns * SLOT) / 2;
		int bottom = y + rows * SLOT;
		int selected = this.contents.getSelectedItemIndex();
		// Slot 1 is the bottom right one and holds the last item, as in vanilla, so the first item is top left.
		int capacity = rows * columns;
		int pageSize = size > capacity ? capacity - 1 : capacity;
		int start = Math.max(0, selected) / pageSize * pageSize;
		int end = Math.min(size, start + pageSize);
		if (size > capacity) {
			graphics.text(font, "+" + (size - (end - start)), right - columns * SLOT + 2, y + 7, -1);
		}
		for (int slot = 1; slot <= end - start; slot++) {
			int index = end - slot;
			int drawX = right - ((slot - 1) % columns + 1) * SLOT;
			int drawY = bottom - ((slot - 1) / columns + 1) * SLOT;
			boolean highlight = index == selected;
			graphics.blitSprite(GuiPipeline.TEXTURED, highlight ? SLOT_HIGHLIGHT_BACK : SLOT_BACKGROUND, drawX, drawY, SLOT, SLOT);
			ItemStack stack = items.get(index).create();
			graphics.item(stack, drawX + 4, drawY + 4, slot);
			graphics.itemDecorations(font, stack, drawX + 4, drawY + 4);
			if (highlight) {
				graphics.blitSprite(GuiPipeline.TEXTURED, SLOT_HIGHLIGHT_FRONT, drawX, drawY, SLOT, SLOT);
			}
		}

		this.extractSelectedItemTooltip(font, graphics, x, y, w);
		extractProgressbar(x + getContentXOffset(w), y + rows * SLOT + 4, font, graphics, weight);
	}
}
