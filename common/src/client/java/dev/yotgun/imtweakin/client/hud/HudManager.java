package dev.yotgun.imtweakin.client.hud;

import dev.yotgun.imtweakin.ImTweakin;
import dev.yotgun.imtweakin.client.config.Choices.HudStyle;
import dev.yotgun.imtweakin.client.config.HudPosition;
import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.gui.HudEditorScreen;
import dev.yotgun.imtweakin.client.gui.ui.Theme;
import dev.yotgun.imtweakin.client.hud.element.ArmorHud;
import dev.yotgun.imtweakin.client.hud.element.AttackCooldownHud;
import dev.yotgun.imtweakin.client.hud.element.AutoclickerHud;
import dev.yotgun.imtweakin.client.hud.element.ChunkEntityHud;
import dev.yotgun.imtweakin.client.hud.element.ClockHud;
import dev.yotgun.imtweakin.client.hud.element.ComboReachHud;
import dev.yotgun.imtweakin.client.hud.element.CooldownHud;
import dev.yotgun.imtweakin.client.hud.element.CoordinatesHud;
import dev.yotgun.imtweakin.client.hud.element.FpsHud;
import dev.yotgun.imtweakin.client.hud.element.HeldItemInfoHud;
import dev.yotgun.imtweakin.client.hud.element.HorseStatsHud;
import dev.yotgun.imtweakin.client.hud.element.KeystrokesHud;
import dev.yotgun.imtweakin.client.hud.element.MusicHud;
import dev.yotgun.imtweakin.client.hud.element.PickupHud;
import dev.yotgun.imtweakin.client.hud.element.PingTpsHud;
import dev.yotgun.imtweakin.client.hud.element.PotionHud;
import dev.yotgun.imtweakin.client.hud.element.SpeedHud;
import dev.yotgun.imtweakin.client.hud.element.TargetInfoHud;
import dev.yotgun.imtweakin.client.hud.element.TotemCounterHud;
import dev.yotgun.imtweakin.client.hud.element.WailaHud;
import java.util.ArrayList;
import java.util.List;
import dev.yotgun.imtweakin.client.feature.render.LocatorBarTweak;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;

/** Owns every {@link HudModule} and draws the enabled ones as a single Fabric HUD layer. */
public final class HudManager {
	private static final List<HudModule> ELEMENTS = List.of(
		new FpsHud(),
		new PingTpsHud(),
		new ClockHud(),
		new SpeedHud(),
		new ChunkEntityHud(),
		new CoordinatesHud(),
		new ArmorHud(),
		new HeldItemInfoHud(),
		new PotionHud(),
		new TotemCounterHud(),
		CooldownHud.pearl(),
		CooldownHud.shield(),
		new AttackCooldownHud(),
		new KeystrokesHud(),
		new ComboReachHud(),
		new TargetInfoHud(),
		new HorseStatsHud(),
		new PickupHud(),
		new MusicHud(),
		new AutoclickerHud(),
		new WailaHud()
	);

	private HudManager() {
	}

	/** The HUD id the loader glue registers {@link #extract} under, just below the chat. */
	public static final Identifier ID = Identifier.fromNamespaceAndPath(ImTweakin.MOD_ID, "hud");

	public static List<HudModule> elements() {
		return ELEMENTS;
	}

	/** Whether this element is currently merged into the Unified Telemetry Bar. */
	public static boolean isMergedIntoUnifiedBar(final HudModule element) {
		return Theme.hudStyle() == HudStyle.UNIFIED
			&& (element instanceof FpsHud || element instanceof PingTpsHud || element instanceof ClockHud
				|| element instanceof SpeedHud || element instanceof ChunkEntityHud);
	}

	/**
	 * Draws every HUD card. Registered by the loader glue below the chat, so chat, titles and the tab list stay on top,
	 * like the rest of the vanilla HUD.
	 */
	public static void extract(final GuiGraphicsExtractor graphics) {
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.player == null
			|| minecraft.gui.hud.isHidden()
			|| minecraft.gui.screen() instanceof HudEditorScreen) {
			return;
		}

		// Waypoint labels sit in the world, so they go under every HUD card and stay visible with F3 open.
		dev.yotgun.imtweakin.client.feature.survival.Waypoints.drawLabels(graphics);
		if (minecraft.debugEntries.isOverlayVisible()) {
			return;
		}

		List<Placement> placements = layoutAll(graphics.guiWidth(), graphics.guiHeight(), false);
		if (effects != null && replaceEffects() && placements.stream().noneMatch(p -> p.element instanceof PotionHud)) {
			effects.accept(graphics);
		}
		for (Placement entry : placements) {
			draw(graphics, entry.element(), entry.bounds());
		}
	}

	public record Placement(HudModule element, Bounds bounds) {}
	private static final UnifiedBar UNIFIED = new UnifiedBar();
	private static final float[] CAPS = {Float.POSITIVE_INFINITY, 1.15F, 1.0F, 0.9F, 0.8F, 0.75F, 0.70F, 0.65F, 0.60F, 0.55F, 0.50F, 0.45F};
	private static int bossCount;

	public static void bossCount(int count) {
		bossCount = count;
	}

	/** Whether a boss bar is on screen right now. */
	public static boolean hasBossBar() {
		return bossCount > 0;
	}

	public static int effectiveMargin(final int width, final int height) {
		return Math.min(Theme.hudMargin(), Math.min(width, height) / 10);
	}

	/** Prepare content exactly once. A crowded viewport only changes transient scale and translation. */
	public static List<Placement> layoutAll(int width, int height, boolean preview) {
		List<HudModule> visible = new ArrayList<>();
		UNIFIED.viewportWidth = width;
		if (Theme.hudStyle() == HudStyle.UNIFIED && UNIFIED.layout(preview)) {
			visible.add(UNIFIED);
		}
		for (HudModule element : ELEMENTS) {
			if (element.shown() && !isMergedIntoUnifiedBar(element) && element.layout(preview)) {
				visible.add(element);
			}
		}
		if (visible.isEmpty()) {
			return List.of();
		}
		// The default top-left column, in its default order. Cards that are on but hidden right now (Speed while
		// standing still) keep their last slot so the cards below don't jump when they come and go.
		List<HudModule> stack = new ArrayList<>();
		if (Theme.hudStyle() == HudStyle.UNIFIED && UNIFIED.position().inDefaultStack() && visible.contains(UNIFIED)) {
			stack.add(UNIFIED);
		}
		for (HudModule element : ELEMENTS) {
			if (element.shown() && !isMergedIntoUnifiedBar(element) && element.position().inDefaultStack()
				&& (visible.contains(element) || !preview && element.lastHeight() > 0)) {
				stack.add(element);
			}
		}
		stack.sort(java.util.Comparator.comparingInt(element -> element.position().defaultOffsetY()));
		// The stack goes down top first, right after the few cards that must not move, so when the screen is too
		// short only its last cards are pushed elsewhere rather than one from the middle of the column.
		visible.sort(java.util.Comparator.comparingInt(element -> {
			int index = stack.indexOf(element);
			return index >= 0 ? 1 + index : priority(element);
		}));
		int margin = effectiveMargin(width, height);
		List<Placement> result = new ArrayList<>(visible.size());
		Minecraft client = Minecraft.getInstance();
		int pixels = Math.max(1, client.getWindow().getGuiScale());
		for (float cap : CAPS) {
			HudLayout layout = new HudLayout(width, height, margin);
			layout.reserve(width / 2 - 9, height / 2 - 9, 18, 18);
			int hotbar = client.player != null && !client.player.getOffhandItem().isEmpty() ? 120 : 93;
			int health = (client.player != null && client.player.isPassenger() ? 66 : 50) + LocatorBarTweak.shift(client);
			layout.reserve(width / 2 - hotbar, height - health, hotbar * 2, health);
			if (bossCount > 0 && client.level != null) {
				float scale = Modules.BOSS_BARS.enabled() ? Modules.BOSS_BARS_SCALE.getFloat() : 1;
				int step = Modules.BOSS_BARS.enabled() && Modules.BOSS_BARS_COMPACT.get() ? 15 : 19;
				layout.reserve(width / 2 - 92 * scale, 0, 184 * scale, Math.min(height / 3F, (bossCount * step + 4) * scale));
			}
			if (client.gui.screen() instanceof net.minecraft.client.gui.screens.ChatScreen) {
				layout.reserve(0, height - 110, Math.min(324, width), 110);
			}
			if (client.level != null && client.level.getScoreboard().getDisplayObjective(net.minecraft.world.scores.DisplaySlot.SIDEBAR) != null
				&& !(Modules.NO_RENDER.enabled() && Modules.NO_RENDER_SCOREBOARD.get())) {
				layout.reserve(width - 110, height / 2 - 80, 110, 152);
			}
			result.clear();
			java.util.Map<HudModule, Float> stackY = new java.util.IdentityHashMap<>();
			float flow = margin;
			for (HudModule element : stack) {
				boolean shownNow = visible.contains(element);
				float scale = stackScale(element, cap, width, height, margin, pixels);
				stackY.put(element, flow);
				flow += (float) Math.ceil((shownNow ? element.height() : element.lastHeight()) * scale) + 3;
			}
			for (HudModule element : visible) {
				HudPosition pos = element.position();
				float limit = Math.min(cap, Math.min((width - 2F * margin) / element.width(), (height - 2F * margin) / element.height()));
				float scale = crispScale((float) pos.scale() * Theme.hudScale(), limit, pixels);
				float w = (float) Math.ceil(element.width() * scale);
				float h = (float) Math.ceil(element.height() * scale);
				Float stacked = stackY.get(element);
				var rect = layout.place(pos.resolveX(width, w, margin), stacked != null ? stacked : pos.resolveY(height, h, margin), w, h);
				if (rect != null) {
					result.add(new Placement(element, new Bounds(snap(rect.x(), pixels), snap(rect.y(), pixels), w, h, scale)));
				}
			}
			if (result.size() == visible.size()) {
				break;
			}
		}
		return result;
	}

	/** The scale {@link #layoutAll} gives an element; for a hidden one only its saved scale counts. */
	private static float stackScale(final HudModule element, final float cap, final int width, final int height, final int margin, final int pixels) {
		float wanted = (float) element.position().scale() * Theme.hudScale();
		if (element.width() <= 0 || element.height() <= 0) {
			return crispScale(wanted, cap, pixels);
		}
		float limit = Math.min(cap, Math.min((width - 2F * margin) / element.width(), (height - 2F * margin) / element.height()));
		return crispScale(wanted, limit, pixels);
	}

	/**
	 * A scale at which every font pixel covers a whole number of screen pixels, so text keeps vanilla's even
	 * strokes instead of alternating thick and thin columns. The wanted scale is rounded to the nearest such step;
	 * when that would not fit, the largest fitting step is used, unless it is far smaller than the room allows.
	 */
	static float crispScale(final float wanted, final float limit, final int pixels) {
		float snapped = Math.max(1, Math.round(wanted * pixels)) / (float) pixels;
		if (snapped <= limit + 0.0001F) {
			return snapped;
		}
		float down = (float) Math.floor(limit * pixels + 0.0001F) / pixels;
		return down > 0.0F && down >= limit * 0.8F ? down : Math.min(wanted, limit);
	}

	/** Rounds a GUI coordinate to a whole screen pixel. */
	private static float snap(final float value, final int pixels) {
		return Math.round(value * pixels) / (float) pixels;
	}

	private static int priority(HudModule element) {
		if (element instanceof WailaHud) {
			return -3;
		}
		if (element instanceof TargetInfoHud) {
			return -2;
		}
		if (element instanceof HorseStatsHud) {
			return -1;
		}
		if (element instanceof TotemCounterHud || element instanceof PotionHud || element instanceof CooldownHud) {
			return 0;
		}
		return -element.width() * element.height() + 1000000;
	}

	private static final class UnifiedBar extends HudModule {
		private int viewportWidth;
		private final List<Component> lines = new ArrayList<>();

		UnifiedBar() {
			super(Modules.INTERFACE);
		}

		@Override
		public Component name() {
			return Component.translatable("imtweakin.choice.unified");
		}

		@Override
		public void setShown(boolean shown) {
			for (HudModule element : ELEMENTS) {
				if (isMergedIntoUnifiedBar(element)) {
					element.setShown(shown);
				}
			}
		}

		@Override
		protected boolean prepare(boolean preview) {
			lines.clear();
			int limit = Math.max(100, (int) (viewportWidth * 0.75 / Theme.hudScale()));
			MutableComponent line = Component.empty();
			for (HudModule element : ELEMENTS) {
				if (!element.shown() || !isMergedIntoUnifiedBar(element)) {
					continue;
				}
				Component segment = element.unifiedSegment(preview);
				if (segment == null) {
					continue;
				}
				if (font().width(line) > 0) {
					if (font().width(line) + font().width(segment) + 12 > limit) {
						lines.add(line);
						line = Component.empty();
					} else {
						line.append(Component.literal(" | ").withColor(0x959CAA));
					}
				}
				line.append(segment);
			}
			if (font().width(line) > 0) {
				lines.add(line);
			}
			for (Component row : lines) {
				width = Math.max(width, font().width(row));
			}
			height = textHeight(lines.size());
			return !lines.isEmpty();
		}

		@Override
		protected void draw(GuiGraphicsExtractor graphics) {
			for (int i = 0; i < lines.size(); i++) {
				line(graphics, lines.get(i), i * LINE, LABEL);
			}
		}
	}

	public static void draw(final GuiGraphicsExtractor graphics, final HudModule element, final Bounds bounds) {
		graphics.pose().pushMatrix();
		graphics.pose().translate(bounds.x(), bounds.y());
		graphics.pose().scale(bounds.scale());
		element.render(graphics);
		graphics.pose().popMatrix();
	}

	public record Bounds(float x, float y, float w, float h, float scale) {
		public boolean contains(final double px, final double py) {
			return px >= this.x && py >= this.y && px < this.x + this.w && py < this.y + this.h;
		}
	}

	/** Draws the vanilla effect icons in the top right; set by the loader glue when it wraps that HUD layer. */
	private static java.util.function.@org.jspecify.annotations.Nullable Consumer<GuiGraphicsExtractor> effects;

	private static boolean replaceEffects() {
		var mc = Minecraft.getInstance();
		return Modules.POTION_HUD.enabled() && Modules.POTION_HUD_HIDE_VANILLA.get() && mc.player != null
			&& !mc.debugEntries.isOverlayVisible();
	}

	/**
	 * The vanilla effect icons, hidden when the Potion HUD replaces them (its preview does so in the HUD editor). The loader glue wraps that HUD layer with
	 * this; {@code original} draws the icons.
	 */
	public static void extractVanillaEffects(final GuiGraphicsExtractor graphics, final java.util.function.Consumer<GuiGraphicsExtractor> original) {
		if (!replaceEffects()) {
			original.accept(graphics);
		}
	}

	/** Remembers how to draw the vanilla effect icons (the loader glue calls this when it wraps their HUD layer). */
	public static void vanillaEffects(final java.util.function.Consumer<GuiGraphicsExtractor> original) {
		effects = original;
	}

	/** Boss Bars (40): the vanilla boss bars, scaled down around the top middle of the screen. */
	public static void extractBossBars(final GuiGraphicsExtractor graphics, final java.util.function.Consumer<GuiGraphicsExtractor> original) {
		float scale = Modules.BOSS_BARS.enabled() ? Modules.BOSS_BARS_SCALE.getFloat() : 1.0F;
		if (Math.abs(scale - 1.0F) < 0.001F) {
			original.accept(graphics);
			return;
		}

		float middle = graphics.guiWidth() / 2.0F;
		graphics.pose().pushMatrix();
		graphics.pose().translate(middle, 0.0F);
		graphics.pose().scale(scale);
		graphics.pose().translate(-middle, 0.0F);
		original.accept(graphics);
		graphics.pose().popMatrix();
	}
}
