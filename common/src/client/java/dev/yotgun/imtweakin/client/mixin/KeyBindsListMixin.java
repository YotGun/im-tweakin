package dev.yotgun.imtweakin.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import java.util.Arrays;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.options.controls.KeyBindsList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Keeps vanilla's Controls list short: of this mod's keys only "Open I'm Tweakin" is listed there. The rest stay
 * registered (so they work, save to options.txt and still show conflicts) and are bound in each module's Key Binds.
 */
@Mixin(KeyBindsList.class)
abstract class KeyBindsListMixin {
	@ModifyExpressionValue(method = "<init>", at = @At(value = "FIELD", target = "Lnet/minecraft/client/Options;keyMappings:[Lnet/minecraft/client/KeyMapping;", ordinal = 0))
	private KeyMapping[] imtweakin$hideModuleKeys(final KeyMapping[] keys) {
		return Arrays.stream(keys)
			.filter(key -> !key.getName().startsWith("key.imtweakin.") || key.getName().equals("key.imtweakin.open_menu"))
			.toArray(KeyMapping[]::new);
	}
}
