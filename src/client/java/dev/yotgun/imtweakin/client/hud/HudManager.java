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
import dev.yotgun.imtweakin.client.hud.element.ClockHud;
import dev.yotgun.imtweakin.client.hud.element.ComboReachHud;
import dev.yotgun.imtweakin.client.hud.element.CooldownHud;
import dev.yotgun.imtweakin.client.hud.element.CoordinatesHud;
import dev.yotgun.imtweakin.client.hud.element.FpsHud;
import dev.yotgun.imtweakin.client.hud.element.HeldItemInfoHud;
import dev.yotgun.imtweakin.client.hud.element.KeystrokesHud;
import dev.yotgun.imtweakin.client.hud.element.PickupHud;
import dev.yotgun.imtweakin.client.hud.element.PingTpsHud;
import dev.yotgun.imtweakin.client.hud.element.PotionHud;
import dev.yotgun.imtweakin.client.hud.element.SpeedHud;
import dev.yotgun.imtweakin.client.hud.element.TargetInfoHud;
import dev.yotgun.imtweakin.client.hud.element.TotemCounterHud;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/** Owns every {@link HudModule} and draws the enabled ones as a single Fabric HUD layer. */
public final class HudManager {
	private static final List<HudModule> ELEMENTS = List.of(
		new FpsHud(),
		new PingTpsHud(),
		new ClockHud(),
		new SpeedHud(),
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
		new PickupHud(),
		new AutoclickerHud()
	);

	private HudManager() {
	}

	public static void init() {
		// Below the chat, so chat, titles and the tab list stay on top, like the rest of the vanilla HUD.
		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, Identifier.fromNamespaceAndPath(ImTweakin.MOD_ID, "hud"), HudManager::extract);
		HudElementRegistry.replaceElement(VanillaHudElements.MOB_EFFECTS, HideableElement::new);
		HudElementRegistry.replaceElement(VanillaHudElements.BOSS_BAR, ScaledBossBars::new);
	}

	public static List<HudModule> elements() {
		return ELEMENTS;
	}

	/** Whether this element is currently merged into the Unified Telemetry Bar. */
	public static boolean isMergedIntoUnifiedBar(final HudModule element) {
		return Theme.hudStyle() == HudStyle.UNIFIED
			&& (element instanceof FpsHud || element instanceof PingTpsHud || element instanceof ClockHud || element instanceof SpeedHud);
	}

	private static void extract(final GuiGraphicsExtractor graphics) {
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.player == null
			|| minecraft.gui.hud.isHidden()
			|| minecraft.debugEntries.isOverlayVisible()
			|| minecraft.gui.screen() instanceof HudEditorScreen) {
			return;
		}

		boolean unified = Theme.hudStyle() == HudStyle.UNIFIED;
		if (unified) {
			drawUnifiedBar(graphics, minecraft, false);
		}

		for (HudModule element : ELEMENTS) {
			if (!element.shown()) {
				continue;
			}
			if (unified && isMergedIntoUnifiedBar(element)) {
				continue;
			}

			Bounds bounds = layout(element, graphics.guiWidth(), graphics.guiHeight(), false);
			if (bounds != null) {
				draw(graphics, element, bounds);
			}
		}
	}

	/** Draws a single unified telemetry pill combining FPS, Ping/TPS, Clock, and Speed at TOP_LEFT. */
	public static void drawUnifiedBar(final GuiGraphicsExtractor graphics, final Minecraft minecraft, final boolean preview) {
		List<Component> segments = new ArrayList<>();
		for (HudModule element : ELEMENTS) {
			if (element.shown() && isMergedIntoUnifiedBar(element)) {
				Component seg = element.unifiedSegment(preview);
				if (seg != null) {
					segments.add(seg);
				}
			}
		}

		if (segments.isEmpty()) {
			return;
		}

		MutableComponent line = Component.empty();
		for (int i = 0; i < segments.size(); i++) {
			if (i > 0) {
				line.append(Component.literal(" · ").withColor(0x6E7580));
			}
			line.append(segments.get(i));
		}

		Font font = minecraft.font;
		float scale = Theme.hudScale();
		int margin = Theme.hudMargin();
		int padX = 5;
		int padY = 3;
		int w = font.width(line) + padX * 2;
		int h = 9 + padY * 2;

		graphics.pose().pushMatrix();
		graphics.pose().translate(margin, margin);
		graphics.pose().scale(scale);
		HudModule.drawChip(graphics, 0, 0, w, h, 1.0F, HudModule.Align.LEFT);
		graphics.text(font, line, padX, padY, Theme.HUD_LABEL, Theme.hudTextShadow());
		graphics.pose().popMatrix();
	}

	/** Lays the element out and works out where it goes on screen, or returns {@code null} if it shows nothing. */
	public static @Nullable Bounds layout(final HudModule element, final int screenWidth, final int screenHeight, final boolean preview) {
		if (!element.layout(preview)) {
			return null;
		}

		HudPosition position = element.position();
		float scale = (float) position.scale() * Theme.hudScale();
		float w = element.width() * scale;
		float h = element.height() * scale;
		int margin = Theme.hudMargin();
		float x = position.resolveX(screenWidth, w, margin);
		float y = position.resolveY(screenHeight, h, margin);
		return new Bounds(x, y, w, h, scale);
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

	/** The vanilla effect icons in the top right, hidden when the Potion HUD replaces them. */
	private record HideableElement(HudElement original) implements HudElement {
		@Override
		public void update(final DeltaTracker deltaTracker) {
			this.original.update(deltaTracker);
		}

		@Override
		public void extractRenderState(final GuiGraphicsExtractor graphics) {
			if (!(Modules.POTION_HUD.enabled() && Modules.POTION_HUD_HIDE_VANILLA.get())) {
				this.original.extractRenderState(graphics);
			}
		}
	}

	/** Boss Bars (40): the vanilla boss bars, scaled down around the top middle of the screen. */
	private record ScaledBossBars(HudElement original) implements HudElement {
		@Override
		public void update(final DeltaTracker deltaTracker) {
			this.original.update(deltaTracker);
		}

		@Override
		public void extractRenderState(final GuiGraphicsExtractor graphics) {
			float scale = Modules.BOSS_BARS.enabled() ? Modules.BOSS_BARS_SCALE.getFloat() : 1.0F;
			if (scale >= 1.0F) {
				this.original.extractRenderState(graphics);
				return;
			}

			float middle = graphics.guiWidth() / 2.0F;
			graphics.pose().pushMatrix();
			graphics.pose().translate(middle, 0.0F);
			graphics.pose().scale(scale);
			graphics.pose().translate(-middle, 0.0F);
			this.original.extractRenderState(graphics);
			graphics.pose().popMatrix();
		}
	}
}
