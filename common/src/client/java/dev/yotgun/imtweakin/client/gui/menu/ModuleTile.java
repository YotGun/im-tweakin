package dev.yotgun.imtweakin.client.gui.menu;

import com.mojang.blaze3d.platform.InputConstants;
import dev.yotgun.imtweakin.client.config.CheatAccess;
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
		this.knob = new Anim(22.0F, module.shownOn() ? 1.0F : 0.0F);
		this.setDescription(this::tooltip);
	}

	/**
	 * The full name if it got cut off, then what the feature does. A cheat module starts with why it's locked, or,
	 * outside a world, ends with a reminder of when it works.
	 */
	private @Nullable Component tooltip() {
		Component description = this.module.description();
		CheatAccess.Restriction restriction = this.module.restriction();
		if (!this.nameClipped && restriction == null && !this.module.isCheat()) {
			return description;
		}

		MutableComponent text = Component.empty();
		if (restriction != null) {
			text.append(restriction.message().copy().withColor(Theme.WARNING & 0xFFFFFF));
		}

		if (this.nameClipped) {
			appendLine(text, this.module.displayName().copy().withColor(Theme.TEXT & 0xFFFFFF));
		}

		if (description != null) {
			appendLine(text, description.copy().withColor((this.nameClipped || restriction != null ? Theme.TEXT_MUTED : Theme.TEXT) & 0xFFFFFF));
		}

		if (restriction == null && this.module.isCheat() && !CheatAccess.inWorld()) {
			appendLine(text, Component.translatable("imtweakin.gui.locked.note").withColor(Theme.TEXT_MUTED & 0xFFFFFF));
		}

		return text;
	}

	private static void appendLine(final MutableComponent text, final Component line) {
		if (!text.getSiblings().isEmpty()) {
			text.append("\n");
		}

		text.append(line);
	}

	Module module() {
		return this.module;
	}

	private boolean overSwitch(final double mouseX) {
		return this.module.hasToggle() && mouseX >= this.getX() + this.width - SWITCH_AREA;
	}

	private boolean switchLocked() {
		return this.module.locked()
			|| this.module == dev.yotgun.imtweakin.client.config.Modules.CONNECTED_TEXTURES
				&& dev.yotgun.imtweakin.client.feature.world.Continuity.loaded()
				&& !dev.yotgun.imtweakin.client.feature.world.Continuity.controllable();
	}

	/** Flips the switch. A locked cheat module's switch doesn't move. */
	private void toggle() {
		if (this.switchLocked()) {
			return;
		}

		this.module.setEnabled(!this.module.switchedOn());
		ConfigManager.save();
	}

	/** A locked switch ignores clicks completely: no toggle and no click sound. The rest of the tile still opens the page. */
	@Override
	public boolean mouseClicked(final MouseButtonEvent event, final boolean doubleClick) {
		if (this.switchLocked() && this.isMouseOver(event.x(), event.y()) && this.overSwitch(event.x())) {
			return true;
		}

		return super.mouseClicked(event, doubleClick);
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
			if (this.switchLocked()) {
				return true; // locked: Space does nothing, not even the click sound
			}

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
		int background = Theme.mix(Theme.SURFACE, Theme.SURFACE_HOVER, hover);
		Draw.round(graphics, x, y, this.width, this.height, background, 3);
		Icons.of(this.module).draw(graphics, x + 5, y + (this.height - 16) / 2);
		boolean locked = this.module.locked();
		if (locked) {
			// Fade the icon into the tile so the whole thing reads as unavailable.
			graphics.fill(x + 5, y + (this.height - 16) / 2, x + 21, y + (this.height - 16) / 2 + 16, background & 0x00FFFFFF | 0xA0000000);
		}

		int textX = x + 27;
		int textWidth = this.width - 27 - SWITCH_AREA;
		boolean on = this.module.shownOn() || !this.module.hasToggle();
		this.nameClipped = this.font.width(this.getMessage()) > textWidth;
		int nameColor = locked ? Theme.TEXT_DISABLED : on ? Theme.TEXT : Theme.mix(Theme.TEXT_MUTED, Theme.TEXT, hover * 0.6F);
		if (this.subtitle == null) {
			Draw.clipped(graphics, this.font, this.getMessage(), textX, y + (this.height - 8) / 2, textWidth, nameColor);
		} else {
			Draw.clipped(graphics, this.font, this.getMessage(), textX, y + 4, textWidth, nameColor);
			Draw.clipped(graphics, this.font, this.subtitle, textX, y + 14, textWidth, locked ? Theme.TEXT_DISABLED : Theme.TEXT_MUTED);
		}

		if (this.module.hasToggle()) {
			boolean switchDisabled = this.switchLocked();
			this.knob.target(this.module.shownOn());
			boolean switchHovered = !switchDisabled && this.isHovered() && this.overSwitch(graphics.mouseX());
			SwitchWidget.drawSwitch(graphics, x + this.width - 24, y + (this.height - 10) / 2, this.knob.get(), switchHovered ? 1.0F : 0.0F, !switchDisabled);
		} else {
			Glyph.CHEVRON.drawCentered(graphics, x + this.width - 18, y, 10, this.height, Theme.mix(Theme.TEXT_MUTED, Theme.TEXT, hover));
		}
	}

	@Override
	protected void updateWidgetNarration(final NarrationElementOutput output) {
		Component name = this.module.hasToggle() ? CommonComponents.optionStatus(this.getMessage(), this.module.shownOn()) : this.getMessage();
		output.add(NarratedElementType.TITLE, name);
		CheatAccess.Restriction restriction = this.module.restriction();
		if (restriction != null) {
			output.add(NarratedElementType.USAGE, restriction.message());
		}

		Component description = this.module.description();
		if (description != null) {
			output.add(NarratedElementType.HINT, description);
		}
	}
}
