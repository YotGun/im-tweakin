package dev.yotgun.imtweakin.client.mixin;

import dev.yotgun.imtweakin.client.config.Choices.BossBarColour;
import dev.yotgun.imtweakin.client.config.Modules;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.BossHealthOverlay;
import net.minecraft.client.gui.components.LerpingBossEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.BossEvent;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Better Boss Bars (40). Draws the bars itself while the module is on: compact spacing, bars with the same name and
 * colour stacked into one with a count, and an optional colour for every bar. Vanilla puts a bar every 19 pixels
 * starting at 12; compact uses 15, which still leaves a pixel between one bar and the next boss's name.
 */
@Mixin(BossHealthOverlay.class)
abstract class BossHealthOverlayMixin {
	@Shadow
	@Final
	private Minecraft minecraft;
	@Shadow
	@Final
	private Map<UUID, LerpingBossEvent> events;

	@Shadow
	protected abstract void extractBar(GuiGraphicsExtractor graphics, int x, int y, BossEvent event);

	@Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
	private void imtweakin$render(final GuiGraphicsExtractor graphics, final CallbackInfo ci) {
		if (!Modules.BOSS_BARS.enabled() || this.events.isEmpty()) {
			dev.yotgun.imtweakin.client.hud.HudManager.bossCount(this.events.size());
			return;
		}

		ci.cancel();
		// Group by name, colour and style so identical bars (like several withers) become one line.
		Map<String, List<LerpingBossEvent>> groups = new LinkedHashMap<>();
		for (LerpingBossEvent event : this.events.values()) {
			String key = Modules.BOSS_BARS_STACK.get()
				? event.getName().getString() + "|" + event.getColor() + "|" + event.getOverlay() + "|" + Math.round(event.getProgress() * 100)
				: event.getId().toString();
			groups.computeIfAbsent(key, k -> new ArrayList<>()).add(event);
		}
		dev.yotgun.imtweakin.client.hud.HudManager.bossCount(groups.size());

		graphics.nextStratum();
		BossBarColour colour = Modules.BOSS_BARS_COLOUR.get();
		int step = Modules.BOSS_BARS_COMPACT.get() ? 15 : 19;
		float scale = Math.max(0.25F, Modules.BOSS_BARS_SCALE.getFloat());
		int maxY = (int) ((graphics.guiHeight() / 3.0F) / scale);
		int screenWidth = graphics.guiWidth();
		int y = 12;
		for (List<LerpingBossEvent> group : groups.values()) {
			LerpingBossEvent event = group.getFirst();
			BossEvent.BossBarColor original = event.getColor();
			if (colour != BossBarColour.DEFAULT) {
				event.setColor(BossEvent.BossBarColor.values()[colour.ordinal() - 1]);
			}

			try {
				this.extractBar(graphics, screenWidth / 2 - 91, y, event);
			} finally {
				event.setColor(original);
			}

			Component name = group.size() > 1
				? Component.empty().append(event.getName()).append(Component.literal(" x" + group.size()))
				: event.getName();
			int width = this.minecraft.font.width(name);
			graphics.text(this.minecraft.font, name, screenWidth / 2 - width / 2, y - 9, -1);
			y += step;
			if (y >= maxY) {
				break;
			}
		}
	}
}
