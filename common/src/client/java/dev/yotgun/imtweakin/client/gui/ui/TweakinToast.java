package dev.yotgun.imtweakin.client.gui.ui;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastManager;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.jspecify.annotations.Nullable;

/** A notification in the menu's style (same surface, logo and accent), e.g. after applying a preset. */
public final class TweakinToast implements Toast {
	private static final int MAX_WIDTH = 220;

	private final Object token;
	private Component title;
	private List<FormattedCharSequence> lines;
	private final long duration;
	private final int width;
	private boolean restart = true;
	private boolean dismissed;
	private long shownSince;
	private Toast.Visibility visibility = Toast.Visibility.SHOW;

	private TweakinToast(final Object token, final Component title, final @Nullable Component message, final long duration) {
		Font font = Minecraft.getInstance().font;
		this.token = token;
		this.title = title;
		this.duration = duration;
		int textWidth = Math.max(font.width(title), message == null ? 0 : Math.min(font.width(message), MAX_WIDTH - 36));
		this.width = Math.clamp(textWidth + 36, 160, MAX_WIDTH);
		this.lines = message == null ? List.of() : font.split(message, this.width - 36);
		if (this.lines.size() > 2) {
			this.lines = this.lines.subList(0, 2);
		}
	}

	/** Shows a toast, replacing the one with the same {@code token} if it's still on screen. */
	public static void show(final Object token, final Component title, final @Nullable Component message, final long durationMs) {
		ToastManager manager = Minecraft.getInstance().gui.toastManager();
		TweakinToast existing = manager.getToast(TweakinToast.class, token);
		if (existing != null) {
			existing.title = title;
			List<FormattedCharSequence> wrapped = message == null ? List.of() : Minecraft.getInstance().font.split(message, existing.width - 36);
			existing.lines = wrapped.size() > 2 ? wrapped.subList(0, 2) : wrapped;
			existing.dismissed = false;
			existing.restart = true;
		} else {
			manager.addToast(new TweakinToast(token, title, message, durationMs));
		}
	}

	/** Slides the toast with this {@code token} out early, if it's showing. */
	public static void dismiss(final Object token) {
		TweakinToast existing = Minecraft.getInstance().gui.toastManager().getToast(TweakinToast.class, token);
		if (existing != null) {
			existing.dismissed = true;
		}
	}

	@Override
	public Object getToken() {
		return this.token;
	}

	@Override
	public Toast.Visibility getWantedVisibility() {
		return this.visibility;
	}

	@Override
	public void update(final ToastManager manager, final long fullyVisibleForMs) {
		if (this.restart) {
			this.shownSince = fullyVisibleForMs;
			this.restart = false;
		}

		long visibleFor = fullyVisibleForMs - this.shownSince;
		boolean showing = !this.dismissed && visibleFor < this.duration * manager.getNotificationDisplayTimeMultiplier();
		this.visibility = showing ? Toast.Visibility.SHOW : Toast.Visibility.HIDE;
	}

	@Override
	public void extractRenderState(final GuiGraphicsExtractor graphics, final Font font, final long fullyVisibleForMs) {
		int w = this.width();
		int h = this.height();
		Draw.round(graphics, 2, 2, w - 4, h - 4, 0xF2141519, 4);
		Draw.outline(graphics, 2, 2, w - 4, h - 4, Theme.HAIRLINE, 4);
		Glyph.logo(graphics, 10, h / 2 - 5, Theme.TEXT_MUTED, Theme.accent());
		int textBlock = 9 + this.lines.size() * 10;
		int y = (h - textBlock) / 2 + 1;
		Draw.text(graphics, font, Draw.ellipsize(font, this.title, w - 36), 28, y, Theme.TEXT);
		for (int i = 0; i < this.lines.size(); i++) {
			Draw.text(graphics, font, this.lines.get(i), 28, y + 11 + i * 10, Theme.TEXT_MUTED);
		}
	}

	@Override
	public int width() {
		return this.width;
	}

	@Override
	public int height() {
		return this.lines.size() > 1 ? 42 : 32;
	}
}
