package dev.yotgun.imtweakin.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.yotgun.imtweakin.client.config.Choices.F3Layout;
import dev.yotgun.imtweakin.client.config.Modules;
import dev.yotgun.imtweakin.client.feature.BetterF3;
import java.util.Collection;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.DebugScreenOverlay;
import net.minecraft.client.gui.components.debug.DebugColumn;
import net.minecraft.client.gui.components.debug.DebugGroup;
import net.minecraft.client.gui.components.debug.DebugGroupContents;
import net.minecraft.client.gui.components.debug.DebugScreenDisplayer;
import net.minecraft.client.gui.components.debug.DebugScreenEntry;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** #75 Better F3: which sections are shown and which side of the screen they go on. Untouched while the module is off. */
@Mixin(DebugScreenOverlay.class)
abstract class DebugScreenOverlayMixin {
	@Shadow
	@Final
	private Minecraft minecraft;

	@Shadow
	@Final
	private DebugColumn leftColumn;

	@Shadow
	@Final
	private DebugColumn rightColumn;

	@Unique
	private boolean imtweakin$extrasAdded;

	@Inject(method = "extractRenderState", at = @At("HEAD"))
	private void imtweakin$newFrame(final GuiGraphicsExtractor graphics, final CallbackInfo ci) {
		this.imtweakin$extrasAdded = false;
	}

	@WrapOperation(
		method = "extractRenderState",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/gui/components/debug/DebugScreenEntry;display(Lnet/minecraft/client/gui/components/debug/DebugScreenDisplayer;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/level/chunk/LevelChunk;Lnet/minecraft/world/level/chunk/LevelChunk;)V"
		)
	)
	private void imtweakin$filterEntry(
		final DebugScreenEntry entry, final DebugScreenDisplayer displayer, final @Nullable Level level, final @Nullable LevelChunk clientChunk,
		final @Nullable LevelChunk serverChunk, final Operation<Void> original
	) {
		if (!BetterF3.active()) {
			original.call(entry, displayer, level, clientChunk, serverChunk);
			return;
		}

		DebugScreenDisplayer filtered = BetterF3.filter(displayer);
		original.call(entry, filtered, level, clientChunk, serverChunk);
		if (!this.imtweakin$extrasAdded) {
			this.imtweakin$extrasAdded = true;
			BetterF3.addExtras(filtered, this.minecraft);
		}
	}

	/** The key help at the bottom is added straight to the displayer, not by an entry. */
	@WrapOperation(
		method = "extractRenderState",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/debug/DebugScreenDisplayer;addToGroup(Lnet/minecraft/client/gui/components/debug/DebugGroup;Ljava/util/Collection;)V")
	)
	private void imtweakin$filterHelpLines(final DebugScreenDisplayer displayer, final DebugGroup group, final Collection<String> lines, final Operation<Void> original) {
		if (BetterF3.shows(group)) {
			original.call(displayer, group, lines);
		}
	}

	@WrapOperation(
		method = "extractRenderState",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/debug/DebugScreenDisplayer;addToGroup(Lnet/minecraft/client/gui/components/debug/DebugGroup;Ljava/lang/String;)V")
	)
	private void imtweakin$filterHelpLine(final DebugScreenDisplayer displayer, final DebugGroup group, final String line, final Operation<Void> original) {
		if (BetterF3.shows(group)) {
			original.call(displayer, group, line);
		}
	}

	/** One-column layouts put every section in the chosen column. */
	@WrapOperation(
		method = "extractRenderState",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/gui/components/debug/DebugColumn;add(Lnet/minecraft/client/gui/components/debug/DebugGroupContents;Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/gui/Font;I)V"
		)
	)
	private void imtweakin$column(
		final DebugColumn column, final DebugGroupContents contents, final GuiGraphicsExtractor graphics, final Font font, final int width,
		final Operation<Void> original
	) {
		DebugColumn target = column;
		if (BetterF3.active()) {
			F3Layout layout = Modules.BETTER_F3_LAYOUT.get();
			if (layout == F3Layout.LEFT_SIDE) {
				target = this.leftColumn;
			} else if (layout == F3Layout.RIGHT_SIDE) {
				target = this.rightColumn;
			}
		}

		original.call(target, contents, graphics, font, width);
	}
}
