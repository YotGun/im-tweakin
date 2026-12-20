package dev.yotgun.imtweakin.client.hud.element;

import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.hud.HudModule;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/** #34: frames per second, the same number the debug screen shows. */
public final class FpsHud extends HudModule {
	private Component text = Component.empty();

	public FpsHud() {
		super(Modules.FPS);
	}

	@Override
	protected boolean stabilizeWidth() {
		return true;
	}

	@Override
	public @Nullable Component unifiedSegment(final boolean preview) {
		return Component.translatable("imtweakin.hud.fps", value(this.minecraft.getFps()));
	}

	@Override
	protected boolean prepare(final boolean preview) {
		this.text = Component.translatable("imtweakin.hud.fps", value(this.minecraft.getFps()));
		this.width = this.font().width(this.text);
		this.height = textHeight(1);
		return true;
	}

	@Override
	protected void draw(final GuiGraphicsExtractor graphics) {
		this.line(graphics, this.text, 0, LABEL);
	}
}
