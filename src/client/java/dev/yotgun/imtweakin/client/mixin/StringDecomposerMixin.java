package dev.yotgun.imtweakin.client.mixin;

import dev.yotgun.imtweakin.client.feature.misc.NameProtect;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSink;
import net.minecraft.util.StringDecomposer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Name Protect: every piece of text the font draws or measures passes through one of these. */
@Mixin(StringDecomposer.class)
abstract class StringDecomposerMixin {
	@ModifyVariable(method = {"iterate", "iterateBackwards"}, at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private static String imtweakin$protect(final String string) {
		return NameProtect.apply(string);
	}

	/** With an offset the caller points into the original text, so only whole strings are changed. */
	@ModifyVariable(
		method = "iterateFormatted(Ljava/lang/String;ILnet/minecraft/network/chat/Style;Lnet/minecraft/network/chat/Style;Lnet/minecraft/util/FormattedCharSink;)Z",
		at = @At("HEAD"),
		argsOnly = true,
		ordinal = 0
	)
	private static String imtweakin$protectFormatted(
		final String string, final String original, final int offset, final Style currentStyle, final Style resetStyle, final FormattedCharSink output
	) {
		return offset == 0 ? NameProtect.apply(string) : string;
	}
}
