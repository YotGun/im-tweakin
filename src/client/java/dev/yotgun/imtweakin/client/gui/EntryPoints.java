package dev.yotgun.imtweakin.client.gui;

import dev.yotgun.imtweakin.ImTweakin;
import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.gui.menu.TweakinScreen;
import dev.yotgun.imtweakin.client.gui.ui.TweakinToast;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.SpriteIconButton;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * Ways into the menu that don't depend on knowing the key or having Mod Menu: a small button in the row of
 * icon buttons on the title screen (next to Language and Accessibility) and in the pause menu (next to
 * Feedback), plus a one-time hint the first time the game starts with the mod.
 */
public final class EntryPoints {
	private static final Identifier ICON = Identifier.fromNamespaceAndPath(ImTweakin.MOD_ID, "icon/menu");
	private static final int SIZE = 20;
	private static final int GAP = 4;
	private static final Object HINT_TOKEN = new Object();
	private static boolean hintShown;

	private EntryPoints() {
	}

	public static void init() {
		ScreenEvents.AFTER_INIT.register((minecraft, screen, width, height) -> {
			if (screen instanceof TitleScreen) {
				if (Modules.INTERFACE_TITLE_BUTTON.get()) {
					addButton(screen, width);
				}

				showFirstRunHint();
			} else if (screen instanceof PauseScreen pause && pause.showsPauseMenu() && Modules.INTERFACE_PAUSE_BUTTON.get()) {
				addButton(screen, width);
			}
		});
	}

	private static void addButton(final Screen screen, final int screenWidth) {
		SpriteIconButton button = SpriteIconButton.builder(
				Component.translatable("imtweakin.gui.title"),
				pressed -> Minecraft.getInstance().gui.setScreen(new TweakinScreen(screen)),
				true
			)
			.width(SIZE)
			.sprite(ICON, 15, 15)
			.withTootip()
			.build();

		List<AbstractWidget> widgets = Screens.getWidgets(screen);
		List<AbstractWidget> row = findIconRow(widgets);
		if (row.isEmpty()) {
			// Another mod rearranged the screen: fall back to the top right corner, out of everything's way.
			button.setPosition(screenWidth - SIZE - GAP, GAP);
		} else {
			// Join the row and keep it centred on the same point.
			row.sort(Comparator.comparingInt(AbstractWidget::getX));
			AbstractWidget last = row.getLast();
			int shift = (SIZE + GAP) / 2;
			for (AbstractWidget widget : row) {
				widget.setX(widget.getX() - shift);
			}

			button.setPosition(last.getRight() + GAP, last.getY());
		}

		widgets.add(button);
	}

	/**
	 * The vanilla row of square 20×20 icon buttons: the widest group of them that share a line and sit
	 * {@link #GAP} apart. Empty if there's no such row with at least two buttons.
	 */
	private static List<AbstractWidget> findIconRow(final List<AbstractWidget> widgets) {
		Map<Integer, List<AbstractWidget>> byLine = new HashMap<>();
		for (AbstractWidget widget : widgets) {
			if (widget instanceof SpriteIconButton && widget.getWidth() == SIZE && widget.getHeight() == SIZE && widget.isVisible()) {
				byLine.computeIfAbsent(widget.getY(), y -> new ArrayList<>()).add(widget);
			}
		}

		List<AbstractWidget> best = List.of();
		for (List<AbstractWidget> line : byLine.values()) {
			line.sort(Comparator.comparingInt(AbstractWidget::getX));
			// Only count buttons that are actually next to each other, not two lone icons at opposite edges.
			List<AbstractWidget> run = new ArrayList<>();
			for (AbstractWidget widget : line) {
				if (!run.isEmpty() && widget.getX() - run.getLast().getRight() > GAP + 2) {
					if (run.size() > best.size()) {
						best = run;
					}

					run = new ArrayList<>();
				}

				run.add(widget);
			}

			if (run.size() > best.size()) {
				best = run;
			}
		}

		return best.size() >= 2 ? new ArrayList<>(best) : List.of();
	}

	/** Hides the first-run hint; called when the menu opens, since the hint has done its job. */
	public static void dismissHint() {
		TweakinToast.dismiss(HINT_TOKEN);
	}

	/** Until the menu has been opened once, tell new players how to get to it (once per game start). */
	private static void showFirstRunHint() {
		if (hintShown || Modules.INTERFACE_MENU_OPENED.get()) {
			return;
		}

		hintShown = true;
		KeyMapping key = KeyMapping.get("key.imtweakin.open_menu");
		Component message = key != null && !key.isUnbound()
			? Component.translatable("imtweakin.gui.hint.key", key.getTranslatedKeyMessage())
			: Component.translatable("imtweakin.gui.hint.button");
		TweakinToast.show(HINT_TOKEN, Component.translatable("imtweakin.gui.hint.title"), message, 9000L);
	}
}
