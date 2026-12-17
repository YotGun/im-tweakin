package dev.yotgun.imtweakin.client.gui.menu;

import com.mojang.blaze3d.platform.InputConstants;
import dev.yotgun.imtweakin.client.config.ConfigManager;
import dev.yotgun.imtweakin.client.config.Module;
import dev.yotgun.imtweakin.client.gui.ui.Anim;
import dev.yotgun.imtweakin.client.gui.ui.Draw;
import dev.yotgun.imtweakin.client.gui.ui.Glyph;
import dev.yotgun.imtweakin.client.gui.ui.Icons;
import dev.yotgun.imtweakin.client.gui.ui.SwitchWidget;
import dev.yotgun.imtweakin.client.gui.ui.Theme;
import dev.yotgun.imtweakin.client.gui.ui.UiWidget;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.jspecify.annotations.Nullable;

/**
 * One feature in a grid: its item icon, its name and its on/off switch. The switch toggles right there; the rest
 * of the tile opens the feature's page. Features without a switch (only settings) show an arrow instead.
 * What the feature does shows as a tooltip after resting on the tile, so the grid itself stays clean.
 */
final class ModuleTile extends UiWidget {
	static final int HEIGHT = 26;
	private static final int SWITCH_AREA = 30;

	private final Module module;
	private final Consumer<Module> open;
	private final @Nullable Component subtitle;
	private final Anim knob;
	/** Whether the name was too long for the tile and got cut off; the tooltip then starts with it in full. */
	private boolean nameClipped;

	ModuleTile(final Module module, final @Nullable Component subtitle, final Consumer<Module> open) {
		super(100, HEIGHT, module.displayName());
		this.module = module;
		this.subtitle = subtitle;
		this.open = open;
		this.knob = new Anim(22.0F, module.enabled() ? 1.0F : 0.0F);
		this.setDescription(() -> {
			Component description = module.description();
			if (!this.nameClipped) {
				return description;
			}

			MutableComponent text = module.displayName().copy().withColor(Theme.TEXT & 0xFFFFFF);
			return description == null ? text : text.append("\n").append(description.copy().withColor(Theme.TEXT_MUTED & 0xFFFFFF));
		});
	}

	Module module() {
		return this.module;
	}

	private boolean overSwitch(final double mouseX) {
		return this.module.hasToggle() && mouseX >= this.getX() + this.width - SWITCH_AREA;
	}

	private void toggle() {
		this.module.setEnabled(!this.module.enabled());
		ConfigManager.save();
	}

	@Override
	public void onClick(final MouseButtonEvent event, final boolean doubleClick) {
		if (this.overSwitch(event.x())) {
			this.toggle();
		} else {
			this.activate();
		}
	}

	@Override
	protected void onPress() {
		this.activate();
	}

	/** Opens the feature's page. */
	void activate() {
		this.open.accept(this.module);
	}

	@Override
	public boolean keyPressed(final KeyEvent event) {
		if (this.isFocused() && event.key() == InputConstants.KEY_SPACE && this.module.hasToggle()) {
			playButtonClickSound(this.minecraft.getSoundManager());
			this.toggle();
			return true;
		}

		return super.keyPressed(event);
	}

	@Override
	protected void draw(final GuiGraphicsExtractor graphics, final float hover) {
		int x = this.getX();
		int y = this.getY();
		Draw.round(graphics, x, y, this.width, this.height, Theme.mix(Theme.SURFACE, Theme.SURFACE_HOVER, hover), 3);
		Icons.of(this.module).draw(graphics, x + 5, y + (this.height - 16) / 2);

		int textX = x + 27;
		int textWidth = this.width - 27 - SWITCH_AREA;
		boolean on = this.module.enabled() || !this.module.hasToggle();
		this.nameClipped = this.font.width(this.getMessage()) > textWidth;
		int nameColor = on ? Theme.TEXT : Theme.mix(Theme.TEXT_MUTED, Theme.TEXT, hover * 0.6F);
		if (this.subtitle == null) {
			Draw.clipped(graphics, this.font, this.getMessage(), textX, y + (this.height - 8) / 2, textWidth, nameColor);
		} else {
			Draw.clipped(graphics, this.font, this.getMessage(), textX, y + 4, textWidth, nameColor);
			Draw.clipped(graphics, this.font, this.subtitle, textX, y + 14, textWidth, Theme.TEXT_MUTED);
		}

		if (this.module.hasToggle()) {
			this.knob.target(this.module.enabled());
			boolean switchHovered = this.isHovered() && this.overSwitch(graphics.mouseX());
			SwitchWidget.drawSwitch(graphics, x + this.width - 24, y + (this.height - 10) / 2, this.knob.get(), switchHovered ? 1.0F : 0.0F, true);
		} else {
			Glyph.CHEVRON.drawCentered(graphics, x + this.width - 18, y, 10, this.height, Theme.mix(Theme.TEXT_MUTED, Theme.TEXT, hover));
		}
	}

	@Override
	protected void updateWidgetNarration(final NarrationElementOutput output) {
		Component name = this.module.hasToggle() ? CommonComponents.optionStatus(this.getMessage(), this.module.enabled()) : this.getMessage();
		output.add(NarratedElementType.TITLE, name);
		Component description = this.module.description();
		if (description != null) {
			output.add(NarratedElementType.HINT, description);
		}
	}
}
