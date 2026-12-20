package dev.yotgun.imtweakin.client.gui.ui;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/**
 * Shows the chosen value of a long list (like the enchantments); clicking it opens a searchable list. In
 * {@linkplain #multi multi mode} several values can be picked (like the sounds to block): the list stays open and
 * each click picks or unpicks a value.
 */
public final class DropdownWidget extends UiWidget {
	public static final int HEIGHT = 14;
	private static final Component ARROW = Component.literal("▼");

	private final Supplier<List<String>> values;
	private final Supplier<String> getter;
	private final Consumer<String> setter;
	private final Function<String, Component> names;
	private final Consumer<DropdownWidget> open;
	private final @Nullable Supplier<List<String>> picked;
	private java.util.function.Predicate<String> contains;

	public DropdownWidget(final Component name, final Supplier<List<String>> values, final Supplier<String> getter, final Consumer<String> setter,
		final Function<String, Component> names, final int width, final Consumer<DropdownWidget> open) {
		this(name, values, getter, setter, names, width, open, null);
	}

	private DropdownWidget(final Component name, final Supplier<List<String>> values, final Supplier<String> getter, final Consumer<String> setter,
		final Function<String, Component> names, final int width, final Consumer<DropdownWidget> open, final @Nullable Supplier<List<String>> picked) {
		super(width, HEIGHT, name);
		this.values = values;
		this.getter = getter;
		this.setter = setter;
		this.names = names;
		this.open = open;
		this.picked = picked;
	}

	/** A dropdown where several values can be picked; {@code toggle} picks or unpicks one. */
	public static DropdownWidget multi(final Component name, final Supplier<List<String>> values, final Supplier<List<String>> picked,
		final java.util.function.Predicate<String> contains, final Consumer<String> toggle, final Function<String, Component> names, final int width, final Consumer<DropdownWidget> open) {
		DropdownWidget widget = new DropdownWidget(name, values, () -> "", toggle, names, width, open, picked);
		widget.contains = contains;
		return widget;
	}

	public boolean isMulti() {
		return this.picked != null;
	}

	public List<String> values() {
		return this.values.get();
	}

	/** The chosen value; empty in multi mode, see {@link #picked()}. */
	public String value() {
		return this.getter.get();
	}

	/** The picked values in multi mode, or just the chosen value. */
	public List<String> picked() {
		return this.picked != null ? this.picked.get() : List.of(this.getter.get());
	}

	public boolean isPicked(final String value) {
		return this.contains != null ? this.contains.test(value) : value.equals(this.getter.get());
	}

	/** Chooses {@code value}, or in multi mode picks or unpicks it. */
	public void select(final String value) {
		this.setter.accept(value);
	}

	public Component name(final String value) {
		return this.names.apply(value);
	}

	private Component shownValue() {
		if (this.picked == null) {
			return this.names.apply(this.getter.get());
		}

		List<String> picked = this.picked.get();
		return switch (picked.size()) {
			case 0 -> Component.translatable("imtweakin.gui.none_picked");
			case 1 -> this.names.apply(picked.getFirst());
			default -> Component.translatable("imtweakin.gui.picked", picked.size());
		};
	}

	@Override
	protected void onPress() {
		this.open.accept(this);
	}

	@Override
	protected void draw(final GuiGraphicsExtractor graphics, final float hover) {
		int x = this.getX();
		int y = this.getY();
		Draw.round(graphics, x, y, this.width, this.height, Theme.mix(Theme.FIELD, Theme.SURFACE, hover * 0.6F), 2);
		int textY = y + (this.height - 8) / 2;
		boolean nothing = this.picked != null && this.picked.get().isEmpty();
		int color = !this.active ? Theme.TEXT_DISABLED : nothing ? Theme.TEXT_MUTED : Theme.TEXT;
		Draw.clipped(graphics, this.font, this.shownValue(), x + 5, textY, this.width - 18, color);
		graphics.pose().pushMatrix();
		graphics.pose().translate(x + this.width - 10, textY + 1);
		graphics.pose().scale(0.75F, 0.75F);
		Draw.text(graphics, this.font, ARROW, 0, 0, this.labelColor(hover));
		graphics.pose().popMatrix();
	}

	@Override
	protected void updateWidgetNarration(final NarrationElementOutput output) {
		output.add(NarratedElementType.TITLE, CommonComponents.optionNameValue(this.getMessage(), this.shownValue()));
	}
}
