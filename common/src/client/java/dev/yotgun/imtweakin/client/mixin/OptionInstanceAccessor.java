package dev.yotgun.imtweakin.client.mixin;

import java.util.function.Function;
import net.minecraft.client.OptionInstance;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Lets the menu show vanilla options (FOV Effects, Clouds, ...) with its own controls instead of vanilla buttons. */
@Mixin(OptionInstance.class)
public interface OptionInstanceAccessor {
	/** The value's display text, e.g. "FOV Effects: 50%" for a slider or "Fancy" for clouds. */
	@Accessor("toString")
	Function<Object, Component> imtweakin$valueText();

	@Accessor("caption")
	Component imtweakin$caption();
}
