package dev.yotgun.imtweakin.client.gui.ui;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.function.Consumer;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.jspecify.annotations.Nullable;

/**
 * Shows and changes a key bind. Click it, then press a key (or click it again with any mouse button).
 * Esc cancels, Backspace removes the bind. If another bind uses the same key the name turns yellow and the
 * tooltip says which one.
 */
public final class KeyBindWidget extends UiWidget {
	public static final int HEIGHT = 14;

	private final KeyMapping mapping;
	private final Consumer<KeyBindWidget> startListening;
	private boolean listening;

	/** @param startListening tells the screen that this widget now wants the next key press */
	public KeyBindWidget(final KeyMapping mapping, final int width, final Consumer<KeyBindWidget> startListening) {
		super(width, HEIGHT, Component.translatable(mapping.getName()));
		this.mapping = mapping;
		this.startListening = startListening;
		this.setDescription(this::tooltip);
	}

	public KeyMapping mapping() {
		return this.mapping;
	}

	public boolean isListening() {
		return this.listening;
	}

	public void setListening(final boolean listening) {
		this.listening = listening;
	}

	@Override
	protected void onPress() {
		this.listening = true;
		this.startListening.accept(this);
	}

	/** Binds the key and stops listening. */
	public void bind(final InputConstants.Key key) {
		this.mapping.setKey(key);
		KeyMapping.resetMapping();
		this.minecraft.options.save();
		this.listening = false;
	}

	public void resetToDefault() {
		this.bind(this.mapping.getDefaultKey());
	}

	private boolean hasConflict() {
		if (this.mapping.isUnbound()) {
			return false;
		}

		for (KeyMapping other : this.minecraft.options.keyMappings) {
			if (other != this.mapping && this.mapping.same(other)) {
				return true;
			}
		}

		return false;
	}

	/** The other binds on the same key, like vanilla's Controls screen reports them; empty if none. */
	public @Nullable Component conflicts() {
		if (this.mapping.isUnbound()) {
			return null;
		}

		MutableComponent names = null;
		for (KeyMapping other : this.minecraft.options.keyMappings) {
			if (other != this.mapping && this.mapping.same(other)) {
				if (names == null) {
					names = Component.translatable(other.getName());
				} else {
					names.append(", ").append(Component.translatable(other.getName()));
				}
			}
		}

		return names;
	}

	private @Nullable Component tooltip() {
		if (this.listening) {
			return Component.translatable("imtweakin.gui.key.listening.help");
		}

		Component conflicts = this.conflicts();
		return conflicts == null ? null : Component.translatable("controls.keybinds.duplicateKeybinds", conflicts);
	}

	@Override
	protected boolean drawFocusRing() {
		return !this.listening;
	}

	@Override
	protected boolean showTooltip() {
		return this.listening || super.showTooltip();
	}

	@Override
	protected void draw(final GuiGraphicsExtractor graphics, final float hover) {
		int x = this.getX();
		int y = this.getY();
		Draw.round(graphics, x, y, this.width, this.height, Theme.mix(Theme.FIELD, Theme.SURFACE, this.listening ? 0.0F : hover * 0.6F), 2);
		Component text;
		int color;
		if (this.listening) {
			Draw.outline(graphics, x, y, this.width, this.height, Theme.fade(Theme.accent(), 0.8F), 2);
			text = Component.translatable("imtweakin.gui.key.listening");
			color = Theme.accentText();
		} else if (this.mapping.isUnbound()) {
			text = this.mapping.getTranslatedKeyMessage();
			color = Theme.TEXT_DISABLED;
		} else {
			text = this.mapping.getTranslatedKeyMessage();
			color = this.hasConflict() ? Theme.WARNING : Theme.TEXT;
		}

		int maxWidth = this.width - 8;
		int textWidth = Math.min(this.font.width(text), maxWidth);
		Draw.text(graphics, this.font, Draw.ellipsize(this.font, text, maxWidth), x + (this.width - textWidth) / 2, y + (this.height - 8) / 2, color);
	}

	@Override
	protected void updateWidgetNarration(final NarrationElementOutput output) {
		output.add(NarratedElementType.TITLE, CommonComponents.optionNameValue(this.getMessage(), this.mapping.getTranslatedKeyMessage()));
	}
}
