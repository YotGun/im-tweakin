package dev.yotgun.imtweakin.neoforge.mixin;

import dev.yotgun.imtweakin.neoforge.client.ScreenHooks;
import net.minecraft.client.gui.screens.Screen;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** NeoForge only: keeps each screen's own hooks on the screen. */
@Mixin(Screen.class)
public abstract class ScreenMixin implements ScreenHooks.Holder {
	@Unique
	private @Nullable ScreenHooks imtweakin$hooks;

	@Override
	public @Nullable ScreenHooks imtweakin$hooks() {
		return this.imtweakin$hooks;
	}

	@Override
	public void imtweakin$hooks(final @Nullable ScreenHooks hooks) {
		this.imtweakin$hooks = hooks;
	}
}
