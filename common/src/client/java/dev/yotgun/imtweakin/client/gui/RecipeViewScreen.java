package dev.yotgun.imtweakin.client.gui;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.cursor.CursorTypes;
import dev.yotgun.imtweakin.client.feature.inventory.recipes.LootSources;
import dev.yotgun.imtweakin.client.feature.inventory.recipes.RecipeIndex;
import dev.yotgun.imtweakin.client.feature.world.DarkMode;
import dev.yotgun.imtweakin.client.gui.ui.UiWidget;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Util;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.display.FurnaceRecipeDisplay;
import net.minecraft.world.item.crafting.display.ShapedCraftingRecipeDisplay;
import net.minecraft.world.item.crafting.display.ShapelessCraftingRecipeDisplay;
import net.minecraft.world.item.crafting.display.SmithingRecipeDisplay;
import net.minecraft.world.item.crafting.display.StonecutterRecipeDisplay;
import org.jspecify.annotations.Nullable;

/**
 * Recipe Lookup: every way to make an item (crafting, furnaces, stonecutter, smithing) and every other way to get it
 * (blocks, mobs, chests, fishing, bartering...), or with "Uses" everything it is used in. Drawn like a vanilla
 * container. Clicking an item in a recipe shows its recipes, right-clicking shows its uses, and Backspace goes back.
 *
 * <p>Opened from a container screen, which stays open in the background: Escape or the inventory key returns to it.
 */
public final class RecipeViewScreen extends Screen {
	private static final int WIDTH = 176;
	private int panelHeight;
	private static final int TOP = 28;
	private static final int BOTTOM = 26;
	private static final Identifier SLOT = Identifier.withDefaultNamespace("container/slot");
	/** The furnace screen's empty arrow (the progress sprite has its own background since 26.x, so it can't be tinted). */
	private static final Identifier FURNACE = Identifier.withDefaultNamespace("textures/gui/container/furnace.png");
	private static final Identifier FLAME = Identifier.withDefaultNamespace("container/furnace/lit_progress");
	private static final Identifier PAGE_BACK = Identifier.withDefaultNamespace("recipe_book/page_backward");
	private static final Identifier PAGE_BACK_HOVER = Identifier.withDefaultNamespace("recipe_book/page_backward_highlighted");
	private static final Identifier PAGE_NEXT = Identifier.withDefaultNamespace("recipe_book/page_forward");
	private static final Identifier PAGE_NEXT_HOVER = Identifier.withDefaultNamespace("recipe_book/page_forward_highlighted");

	private final Screen parent;
	private final Deque<View> history = new ArrayDeque<>();
	private View view;
	private int page;
	private List<List<Placed>> pages = List.of();
	private boolean waiting;
	private int left;
	private int top;
	private @Nullable Button backButton;
	private @Nullable Button modeButton;
	private @Nullable Button closeButton;

	private record View(Item item, boolean uses) {
	}

	/** Something drawn on a page, at a vertical offset inside the content area. */
	private record Placed(Block block, int y) {
	}

	private sealed interface Block permits Recipe, Source, Heading {
		int height();
	}

	private record Recipe(RecipeIndex.Entry entry) implements Block {
		@Override
		public int height() {
			return switch (this.entry.display()) {
				case ShapedCraftingRecipeDisplay ignored -> 70;
				case ShapelessCraftingRecipeDisplay ignored -> 70;
				case FurnaceRecipeDisplay ignored -> 50;
				default -> 36;
			};
		}
	}

	private record Source(LootSources.Source source) implements Block {
		@Override
		public int height() {
			return 20;
		}
	}

	private record Heading(Component text) implements Block {
		@Override
		public int height() {
			return 14;
		}
	}

	public RecipeViewScreen(final Screen parent, final Item item, final boolean uses) {
		super(Component.translatable("imtweakin.recipes.title"));
		this.parent = parent;
		this.view = new View(item, uses);
	}

	@Override
	protected void init() {
		this.panelHeight = Math.min(186, Math.max(88, this.height - 4));
		this.left = (this.width - WIDTH) / 2;
		this.top = (this.height - panelHeight) / 2;
		this.backButton = this.addRenderableWidget(Button.builder(Component.literal("<"), b -> {
			if (!this.history.isEmpty()) {
				this.open(this.history.pop(), false);
			}
		}).bounds(this.left + 6, this.top + 7, 14, 14).build());
		this.closeButton = this.addRenderableWidget(Button.builder(Component.literal("x"), b -> this.onClose())
			.bounds(this.left + WIDTH - 20, this.top + 7, 14, 14).build());
		Component usesLabel = Component.translatable("imtweakin.recipes.show_uses");
		Component recipesLabel = Component.translatable("imtweakin.recipes.show_recipes");
		int modeW = Math.clamp(Math.max(this.font.width(usesLabel), this.font.width(recipesLabel)) + 10, 42, 66);
		this.modeButton = this.addRenderableWidget(Button.builder(Component.empty(), b -> this.open(new View(this.view.item(), !this.view.uses()), true))
			.bounds(this.left + WIDTH - 22 - modeW, this.top + 7, modeW, 14).build());
		this.rebuild();
	}

	private void open(final View next, final boolean remember) {
		if (remember) {
			this.history.push(this.view);
		}

		this.view = next;
		this.page = 0;
		this.rebuild();
	}

	private void rebuild() {
		if (this.backButton != null) {
			this.backButton.setVisible(!this.history.isEmpty());
		}
		if (this.modeButton != null) {
			this.modeButton.setMessage(Component.translatable(this.view.uses() ? "imtweakin.recipes.show_recipes" : "imtweakin.recipes.show_uses"));
		}

		RecipeIndex index = RecipeIndex.get();
		this.waiting = index == null;
		if (index == null) {
			this.pages = List.of();
			return;
		}

		List<Block> blocks = new ArrayList<>();
		List<RecipeIndex.Entry> recipes = this.view.uses() ? index.usesOf(this.view.item()) : index.recipesFor(this.view.item());
		for (RecipeIndex.Entry entry : recipes) {
			blocks.add(new Recipe(entry));
		}

		if (!this.view.uses()) {
			List<LootSources.Source> sources = index.lootFor(this.view.item());
			if (!sources.isEmpty()) {
				blocks.add(new Heading(Component.translatable("imtweakin.recipes.other_sources")));
				for (LootSources.Source source : sources) {
					blocks.add(new Source(source));
				}
			}
		}

		int space = panelHeight - TOP - BOTTOM;
		List<List<Placed>> result = new ArrayList<>();
		List<Placed> current = new ArrayList<>();
		int y = 0;
		for (Block block : blocks) {
			if (y + block.height() > space && !current.isEmpty()) {
				result.add(current);
				current = new ArrayList<>();
				y = 0;
			}

			current.add(new Placed(block, y));
			y += block.height();
		}

		if (!current.isEmpty()) {
			result.add(current);
		}

		this.pages = result;
		this.page = Math.clamp(this.page, 0, Math.max(0, result.size() - 1));
	}

	@Override
	public void tick() {
		if (this.waiting && RecipeIndex.get() != null) {
			this.rebuild();
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void onClose() {
		this.minecraft.gui.setScreen(dev.yotgun.imtweakin.client.feature.inventory.recipes.RecipeLookup.validParent(this.parent, this.minecraft) ? this.parent : null);
	}

	// ---------------------------------------------------------------------------------------------------- drawing

	private static int color(final int argb) {
		return DarkMode.applied() ? DarkMode.darken(argb) : argb;
	}

	private static int textColor() {
		return DarkMode.applied() ? 0xFFE0E0E0 : 0xFF404040;
	}

	private static int mutedTextColor() {
		return DarkMode.applied() ? 0xFFA4A8B0 : 0xFF707070;
	}

	@Override
	public void extractRenderState(final GuiGraphicsExtractor graphics) {
		int mouseX = graphics.mouseX();
		int mouseY = graphics.mouseY();
		this.panel(graphics, this.left, this.top, WIDTH, panelHeight);
		super.extractRenderState(graphics);

		int titleLeft = this.left + (this.backButton != null && this.backButton.isVisible() ? 22 : 8);
		int modeLeft = this.modeButton != null ? this.modeButton.getX() : this.left + WIDTH - 58;
		ItemStack target = new ItemStack(this.view.item());
		graphics.item(target, titleLeft, this.top + 6);
		Component title = Component.translatable(this.view.uses() ? "imtweakin.recipes.uses_of" : "imtweakin.recipes.recipes_for", target.getHoverName());
		int titleSpace = Math.max(12, modeLeft - (titleLeft + 20) - 4);
		FormattedCharSequence clipped = dev.yotgun.imtweakin.client.gui.ui.Draw.ellipsize(this.font, title.copy(), titleSpace);
		graphics.text(this.font, clipped, titleLeft + 20, this.top + 11, textColor(), false);
		graphics.fill(this.left + 7, this.top + TOP - 4, this.left + WIDTH - 7, this.top + TOP - 3, color(0xFF8B8B8B));

		int contentBottom = this.top + panelHeight - BOTTOM;
		boolean inContent = mouseX >= this.left + 7 && mouseX < this.left + WIDTH - 7 && mouseY >= this.top + TOP && mouseY < contentBottom;
		ItemStack hovered = null;
		Component hoveredText = null;
		graphics.enableScissor(this.left + 7, this.top + TOP, this.left + WIDTH - 7, Math.max(this.top + TOP, contentBottom));
		if (this.waiting) {
			this.centered(graphics, Component.translatable("imtweakin.recipes.loading"));
		} else if (this.pages.isEmpty()) {
			this.centered(graphics, Component.translatable(this.view.uses() ? "imtweakin.recipes.no_uses" : "imtweakin.recipes.none"));
		} else {
			for (Placed placed : this.pages.get(this.page)) {
				int by = this.top + TOP + placed.y();
				if (placed.block() instanceof Source source) {
					Component label = source.source().label();
					int labelSpace = WIDTH - 16 - 22;
					if (inContent && this.font.width(label) > labelSpace
						&& mouseX >= this.left + 8 && mouseX < this.left + WIDTH - 8 && mouseY >= by && mouseY < by + 20) {
						hoveredText = label;
					}
				}
				ItemStack h = this.drawBlock(graphics, placed.block(), this.left + 8, by, inContent ? mouseX : -1, inContent ? mouseY : -1);
				if (h != null) {
					hovered = h;
				}
			}
		}
		graphics.disableScissor();

		this.drawPager(graphics, mouseX, mouseY);
		RecipeIndex index = RecipeIndex.get();
		if (index != null && index.vanillaOnly()) {
			Component note = Component.translatable("imtweakin.recipes.vanilla_only");
			int maxNoteW = this.pages.size() > 1 ? (this.left + WIDTH - 76) - (this.left + 8) : WIDTH - 16;
			int noteY = this.top + panelHeight - 16;
			graphics.text(this.font, dev.yotgun.imtweakin.client.gui.ui.Draw.ellipsize(this.font, note, maxNoteW),
				this.left + 8, noteY, mutedTextColor(), false);
			if (this.font.width(note) > maxNoteW && mouseX >= this.left + 8 && mouseX < this.left + 8 + maxNoteW
				&& mouseY >= noteY - 2 && mouseY < noteY + 10) {
				hoveredText = note;
			}
		}

		if (hovered != null && !hovered.isEmpty()) {
			graphics.requestCursor(CursorTypes.POINTING_HAND);
			graphics.setTooltipForNextFrame(this.font, hovered, mouseX, mouseY);
		} else if (hoveredText != null) {
			graphics.setTooltipForNextFrame(this.font, hoveredText, mouseX, mouseY);
		}
	}

	private void centered(final GuiGraphicsExtractor graphics, final Component text) {
		List<FormattedCharSequence> lines = this.font.split(text, WIDTH - 24);
		int space = Math.max(0, panelHeight - TOP - BOTTOM);
		int y = this.top + TOP + Math.max(4, (space - lines.size() * 10) / 2);
		for (FormattedCharSequence line : lines) {
			graphics.text(this.font, line, this.left + (WIDTH - this.font.width(line)) / 2, y, textColor(), false);
			y += 10;
		}
	}

	/** The vanilla container look: light grey with a white top-left bevel, dark bottom-right and a black rim. */
	private void panel(final GuiGraphicsExtractor graphics, final int x, final int y, final int w, final int h) {
		int black = 0xFF000000;
		graphics.fill(x + 2, y, x + w - 2, y + 1, black);
		graphics.fill(x + 2, y + h - 1, x + w - 2, y + h, black);
		graphics.fill(x, y + 2, x + 1, y + h - 2, black);
		graphics.fill(x + w - 1, y + 2, x + w, y + h - 2, black);
		graphics.fill(x + 1, y + 1, x + 2, y + 2, black);
		graphics.fill(x + w - 2, y + 1, x + w - 1, y + 2, black);
		graphics.fill(x + 1, y + h - 2, x + 2, y + h - 1, black);
		graphics.fill(x + w - 2, y + h - 2, x + w - 1, y + h - 1, black);
		graphics.fill(x + 1, y + 2, x + w - 1, y + h - 2, color(0xFFC6C6C6));
		graphics.fill(x + 2, y + 1, x + w - 2, y + h - 1, color(0xFFC6C6C6));
		graphics.fill(x + 2, y + 1, x + w - 3, y + 3, color(0xFFFFFFFF));
		graphics.fill(x + 1, y + 2, x + 3, y + h - 3, color(0xFFFFFFFF));
		graphics.fill(x + 3, y + h - 3, x + w - 2, y + h - 1, color(0xFF555555));
		graphics.fill(x + w - 3, y + 3, x + w - 1, y + h - 2, color(0xFF555555));
	}

	/** Draws one block and returns the stack under the mouse, if any. */
	private @Nullable ItemStack drawBlock(final GuiGraphicsExtractor graphics, final Block block, final int x, final int y, final int mouseX, final int mouseY) {
		int width = WIDTH - 16;
		return switch (block) {
			case Heading heading -> {
				graphics.text(this.font, heading.text(), x, y + 3, textColor(), false);
				yield null;
			}
			case Source source -> {
				graphics.item(source.source().icon(), x, y + 1);
				FormattedCharSequence label = dev.yotgun.imtweakin.client.gui.ui.Draw.ellipsize(this.font, source.source().label().copy(), width - 22);
				graphics.text(this.font, label, x + 20, y + 5, textColor(), false);
				yield null;
			}
			case Recipe recipe -> this.drawRecipe(graphics, recipe.entry(), x, y, width, mouseX, mouseY);
		};
	}

	/**
	 * How long a recipe takes in its station. Since 26.4 the recipes of smokers and blast furnaces list the furnace's
	 * time, and the block itself cooks twice as fast (the {@code cooking/speed_default} value in the vanilla data).
	 */
	public static float cookTicks(final int duration, final ItemStack station) {
		return station.is(Items.SMOKER) || station.is(Items.BLAST_FURNACE) ? duration / 2.0F : duration;
	}

	private @Nullable ItemStack drawRecipe(final GuiGraphicsExtractor graphics, final RecipeIndex.Entry entry, final int x, final int y, final int width,
		final int mouseX, final int mouseY) {
		Component label = entry.station().isEmpty() ? Component.translatable("imtweakin.recipes.recipe") : entry.station().getHoverName();
		Component furnaceInfo = entry.display() instanceof FurnaceRecipeDisplay f
			? Component.translatable("imtweakin.recipes.furnace_info",
				String.format(Locale.ROOT, "%.1f", cookTicks(f.duration(), entry.station()) / 20.0F),
				String.format(Locale.ROOT, "%.1f", f.experience()))
			: null;
		int labelMaxW = furnaceInfo != null ? Math.max(20, width - this.font.width(furnaceInfo) - 6) : width;
		graphics.text(this.font, dev.yotgun.imtweakin.client.gui.ui.Draw.ellipsize(this.font, label, labelMaxW), x, y + 1, textColor(), false);
		ItemStack hovered = null;
		int top = y + 11;
		List<List<ItemStack>> inputs = entry.inputs();
		int resultX;
		int resultY;
		switch (entry.display()) {
			case ShapedCraftingRecipeDisplay shaped -> {
				int gridX = x + (width - 118) / 2;
				for (int row = 0; row < 3; row++) {
					for (int col = 0; col < 3; col++) {
						int idx = row * shaped.width() + col;
						List<ItemStack> stacks = row < shaped.height() && col < shaped.width() && idx < inputs.size() ? inputs.get(idx) : List.of();
						hovered = this.slot(graphics, stacks, gridX + col * 18, top + row * 18, mouseX, mouseY, hovered);
					}
				}

				this.arrow(graphics, gridX + 62, top + 19);
				resultX = gridX + 96;
				resultY = top + 18;
			}
			case ShapelessCraftingRecipeDisplay ignored -> {
				int gridX = x + (width - 118) / 2;
				for (int i = 0; i < 9; i++) {
					List<ItemStack> stacks = i < inputs.size() ? inputs.get(i) : List.of();
					hovered = this.slot(graphics, stacks, gridX + i % 3 * 18, top + i / 3 * 18, mouseX, mouseY, hovered);
				}

				this.arrow(graphics, gridX + 62, top + 19);
				resultX = gridX + 96;
				resultY = top + 18;
			}
			case FurnaceRecipeDisplay furnace -> {
				int startX = x + (width - 90) / 2;
				hovered = this.slot(graphics, inputs.isEmpty() ? List.of() : inputs.getFirst(), startX, top, mouseX, mouseY, hovered);
				graphics.blitSprite(GuiPipeline.TEXTURED, FLAME, startX + 2, top + 20, 14, 14);
				this.arrow(graphics, startX + 30, top + 10);
				resultX = startX + 64;
				resultY = top + 9;
				if (furnaceInfo != null) {
					graphics.text(this.font, furnaceInfo, x + width - this.font.width(furnaceInfo), y + 1, mutedTextColor(), false);
				}
			}
			case StonecutterRecipeDisplay ignored -> {
				int startX = x + (width - 80) / 2;
				hovered = this.slot(graphics, inputs.isEmpty() ? List.of() : inputs.getFirst(), startX, top + 2, mouseX, mouseY, hovered);
				this.arrow(graphics, startX + 26, top + 3);
				resultX = startX + 60;
				resultY = top + 2;
			}
			case SmithingRecipeDisplay ignored -> {
				int startX = x + (width - 116) / 2;
				for (int i = 0; i < 3; i++) {
					List<ItemStack> stacks = i < inputs.size() ? inputs.get(i) : List.of();
					hovered = this.slot(graphics, stacks, startX + i * 18, top + 2, mouseX, mouseY, hovered);
				}

				this.arrow(graphics, startX + 62, top + 3);
				resultX = startX + 96;
				resultY = top + 2;
			}
			default -> {
				return null;
			}
		}

		return this.slot(graphics, entry.results(), resultX, resultY, mouseX, mouseY, hovered);
	}

	private void arrow(final GuiGraphicsExtractor graphics, final int x, final int y) {
		graphics.blit(GuiPipeline.TEXTURED, FURNACE, x, y, 79.0F, 35.0F, 24, 16, 256, 256);
	}

	/** A slot showing one of {@code stacks} (cycling every second); returns the hovered stack. */
	private @Nullable ItemStack slot(final GuiGraphicsExtractor graphics, final List<ItemStack> stacks, final int x, final int y,
		final int mouseX, final int mouseY, final @Nullable ItemStack hovered) {
		graphics.blitSprite(GuiPipeline.TEXTURED, SLOT, x, y, 18, 18);
		if (stacks.isEmpty()) {
			return hovered;
		}

		ItemStack stack = stacks.get((int) (Util.getMillis() / 1000L % stacks.size()));
		graphics.item(stack, x + 1, y + 1);
		graphics.itemDecorations(this.font, stack, x + 1, y + 1);
		if (mouseX >= x && mouseX < x + 18 && mouseY >= y && mouseY < y + 18) {
			graphics.fill(x + 1, y + 1, x + 17, y + 17, 0x80FFFFFF);
			return stack;
		}

		return hovered;
	}

	private void drawPager(final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY) {
		if (this.pages.size() <= 1) {
			return;
		}

		int y = this.top + panelHeight - 21;
		int backX = this.left + WIDTH - 72;
		int nextX = this.left + WIDTH - 20;
		if (this.page > 0) {
			boolean hoveredBack = overBack(mouseX, mouseY);
			graphics.blitSprite(GuiPipeline.TEXTURED, hoveredBack ? PAGE_BACK_HOVER : PAGE_BACK, backX, y, 12, 17);
			if (hoveredBack) {
				graphics.requestCursor(CursorTypes.POINTING_HAND);
			}
		}

		if (this.page < this.pages.size() - 1) {
			boolean hoveredNext = overNext(mouseX, mouseY);
			graphics.blitSprite(GuiPipeline.TEXTURED, hoveredNext ? PAGE_NEXT_HOVER : PAGE_NEXT, nextX, y, 12, 17);
			if (hoveredNext) {
				graphics.requestCursor(CursorTypes.POINTING_HAND);
			}
		}

		String text = (this.page + 1) + "/" + this.pages.size();
		graphics.text(this.font, text, this.left + WIDTH - 40 - this.font.width(text) / 2, y + 5, textColor(), false);
	}

	private boolean overBack(final double mouseX, final double mouseY) {
		int y = this.top + panelHeight - 21;
		int x = this.left + WIDTH - 72;
		return mouseX >= x && mouseX < x + 12 && mouseY >= y && mouseY < y + 17;
	}

	private boolean overNext(final double mouseX, final double mouseY) {
		int y = this.top + panelHeight - 21;
		int x = this.left + WIDTH - 20;
		return mouseX >= x && mouseX < x + 12 && mouseY >= y && mouseY < y + 17;
	}

	// ---------------------------------------------------------------------------------------------------- input

	@Override
	public boolean mouseClicked(final MouseButtonEvent event, final boolean doubleClick) {
		if (super.mouseClicked(event, doubleClick)) {
			return true;
		}

		if (this.page > 0 && this.overBack(event.x(), event.y())) {
			UiWidget.playButtonClickSound(this.minecraft.getSoundManager());
			this.page--;
			return true;
		}

		if (this.page < this.pages.size() - 1 && this.overNext(event.x(), event.y())) {
			UiWidget.playButtonClickSound(this.minecraft.getSoundManager());
			this.page++;
			return true;
		}

		if (event.x() >= this.left + 7 && event.x() < this.left + WIDTH - 7
			&& event.y() >= this.top + TOP && event.y() < this.top + panelHeight - BOTTOM) {
			ItemStack clicked = this.stackAt((int) event.x(), (int) event.y());
			if (clicked != null && !clicked.isEmpty() && (event.isLeftMouse() || event.isRightMouse())) {
				View next = new View(clicked.getItem(), event.isRightMouse());
				if (!next.equals(this.view)) {
					UiWidget.playButtonClickSound(this.minecraft.getSoundManager());
					this.open(next, true);
				}

				return true;
			}
		}

		return false;
	}

	/** The stack under a point: reruns the slot layout of the current page without drawing. */
	private @Nullable ItemStack stackAt(final int mouseX, final int mouseY) {
		if (this.pages.isEmpty()) {
			return null;
		}

		for (Placed placed : this.pages.get(this.page)) {
			if (placed.block() instanceof Recipe recipe) {
				ItemStack hit = this.hitRecipe(recipe.entry(), this.left + 8, this.top + TOP + placed.y(), WIDTH - 16, mouseX, mouseY);
				if (hit != null) {
					return hit;
				}
			}
		}

		return null;
	}

	/** The same layout as {@link #drawRecipe}, only hit-testing. */
	private @Nullable ItemStack hitRecipe(final RecipeIndex.Entry entry, final int x, final int y, final int width, final int mouseX, final int mouseY) {
		int top = y + 11;
		List<List<ItemStack>> inputs = entry.inputs();
		List<int[]> slots = new ArrayList<>();
		List<List<ItemStack>> contents = new ArrayList<>();
		switch (entry.display()) {
			case ShapedCraftingRecipeDisplay shaped -> {
				int gridX = x + (width - 118) / 2;
				int maxRow = Math.min(3, shaped.height());
				int maxCol = Math.min(3, shaped.width());
				for (int row = 0; row < maxRow; row++) {
					for (int col = 0; col < maxCol; col++) {
						int idx = row * shaped.width() + col;
						if (idx < inputs.size()) {
							slots.add(new int[] {gridX + col * 18, top + row * 18});
							contents.add(inputs.get(idx));
						}
					}
				}

				slots.add(new int[] {gridX + 96, top + 18});
			}
			case ShapelessCraftingRecipeDisplay ignored -> {
				int gridX = x + (width - 118) / 2;
				for (int i = 0; i < inputs.size() && i < 9; i++) {
					slots.add(new int[] {gridX + i % 3 * 18, top + i / 3 * 18});
					contents.add(inputs.get(i));
				}

				slots.add(new int[] {gridX + 96, top + 18});
			}
			case FurnaceRecipeDisplay ignored -> {
				int startX = x + (width - 90) / 2;
				if (!inputs.isEmpty()) {
					slots.add(new int[] {startX, top});
					contents.add(inputs.getFirst());
				}
				slots.add(new int[] {startX + 64, top + 9});
			}
			case StonecutterRecipeDisplay ignored -> {
				int startX = x + (width - 80) / 2;
				if (!inputs.isEmpty()) {
					slots.add(new int[] {startX, top + 2});
					contents.add(inputs.getFirst());
				}
				slots.add(new int[] {startX + 60, top + 2});
			}
			case SmithingRecipeDisplay ignored -> {
				int startX = x + (width - 116) / 2;
				for (int i = 0; i < 3 && i < inputs.size(); i++) {
					slots.add(new int[] {startX + i * 18, top + 2});
					contents.add(inputs.get(i));
				}

				slots.add(new int[] {startX + 96, top + 2});
			}
			default -> {
				return null;
			}
		}

		contents.add(entry.results());
		for (int i = 0; i < slots.size(); i++) {
			int[] slot = slots.get(i);
			List<ItemStack> stacks = contents.get(i);
			if (!stacks.isEmpty() && mouseX >= slot[0] && mouseX < slot[0] + 18 && mouseY >= slot[1] && mouseY < slot[1] + 18) {
				return stacks.get((int) (Util.getMillis() / 1000L % stacks.size()));
			}
		}

		return null;
	}

	@Override
	public boolean mouseScrolled(final double x, final double y, final double scrollX, final double scrollY) {
		if (scrollY < 0 && this.page < this.pages.size() - 1) {
			this.page++;
			return true;
		}

		if (scrollY > 0 && this.page > 0) {
			this.page--;
			return true;
		}

		return super.mouseScrolled(x, y, scrollX, scrollY);
	}

	@Override
	public boolean keyPressed(final KeyEvent event) {
		if (event.key() == InputConstants.KEY_BACKSPACE && !this.history.isEmpty()) {
			UiWidget.playButtonClickSound(this.minecraft.getSoundManager());
			this.open(this.history.pop(), false);
			return true;
		}
		if ((event.isLeft() || event.key() == InputConstants.KEY_PAGEUP) && this.page > 0) {
			UiWidget.playButtonClickSound(this.minecraft.getSoundManager());
			this.page--;
			return true;
		}
		if ((event.isRight() || event.key() == InputConstants.KEY_PAGEDOWN) && this.page < this.pages.size() - 1) {
			UiWidget.playButtonClickSound(this.minecraft.getSoundManager());
			this.page++;
			return true;
		}

		if (this.minecraft.options.keyInventory.matches(event)) {
			this.onClose();
			return true;
		}

		return super.keyPressed(event);
	}
}
