package dev.yotgun.imtweakin.server;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.tree.LiteralCommandNode;
import dev.yotgun.imtweakin.CheatModules;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * {@code /imtweakin} (also {@code /tweakin}): lets operators allow the mod's cheat modules on this server.
 * <ul>
 *   <li>{@code list}: every cheat module and whether it's allowed</li>
 *   <li>{@code enable <module | all>} / {@code disable <module | all>}</li>
 * </ul>
 * Needs the same permission level as {@code /gamerule}.
 */
public final class TweakinCommands {
	private TweakinCommands() {
	}

	public static void register(final CommandDispatcher<CommandSourceStack> dispatcher) {
		LiteralCommandNode<CommandSourceStack> root = dispatcher.register(Commands.literal("imtweakin")
			.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
			.executes(context -> list(context.getSource()))
			.then(Commands.literal("list").executes(context -> list(context.getSource())))
			.then(toggle("enable", true))
			.then(toggle("disable", false)));
		dispatcher.register(Commands.literal("tweakin")
			.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
			.executes(context -> list(context.getSource()))
			.redirect(root));
	}

	/** One literal per module (so the client can tab-complete them without asking the server), plus {@code all}. */
	private static LiteralArgumentBuilder<CommandSourceStack> toggle(final String name, final boolean allow) {
		LiteralArgumentBuilder<CommandSourceStack> node = Commands.literal(name);
		node.then(Commands.literal("all").executes(context -> set(context.getSource(), CheatModules.IDS, allow, true)));
		for (String id : CheatModules.IDS) {
			node.then(Commands.literal(id).executes(context -> set(context.getSource(), List.of(id), allow, false)));
		}

		return node;
	}

	private static int set(final CommandSourceStack source, final List<String> ids, final boolean allow, final boolean all) {
		var result = CheatPermissions.set(source.getServer(), ids, allow);
		String state = allow ? "enabled" : "disabled";
		Component what = all ? Component.translatableWithFallback("commands.imtweakin.all", "All cheat modules") : Component.literal(ids.getFirst());
		if (result.status() == CheatPermissions.Status.FAILED) {
			source.sendFailure(Component.literal(allow ? "Save failed. No new approvals granted."
				: "Revoked in memory only. Restart may restore approvals. Check storage and retry."));
			return 0;
		}
		if (result.status() == CheatPermissions.Status.UNCHANGED) {
			source.sendFailure(Component.translatableWithFallback("commands.imtweakin.unchanged." + state, "%s already " + state, what));
			return 0;
		}
		if (result.status() == CheatPermissions.Status.FLUSHED) {
			source.sendSuccess(() -> Component.translatableWithFallback("commands.imtweakin.flushed",
				"Saved pending revocations (%s already " + state + ")", what), true);
			return 1;
		}

		source.sendSuccess(() -> Component.translatableWithFallback("commands.imtweakin." + state, "%s " + state + " for everyone on this server", what), true);
		return Math.max(1, result.changed());
	}

	private static int list(final CommandSourceStack source) {
		MutableComponent text = Component.translatableWithFallback("commands.imtweakin.list", "I'm Tweakin cheat modules:");
		if (CheatPermissions.pending()) {
			text.append(Component.literal("\nUnsaved revocations! Restart may restore approvals.").withStyle(ChatFormatting.RED));
		}
		int allowed = 0;
		for (String id : CheatModules.IDS) {
			boolean on = CheatPermissions.isAllowed(id);
			if (on) {
				allowed++;
			}

			text.append("\n ").append(Component.literal(on ? "✔ " : "✘ ").withStyle(on ? ChatFormatting.GREEN : ChatFormatting.RED))
				.append(Component.literal(id));
		}

		text.append("\n").append(Component.translatableWithFallback("commands.imtweakin.list.usage", "Use /tweakin enable <module | all> or /tweakin disable <module | all>")
			.withStyle(ChatFormatting.GRAY));
		source.sendSuccess(() -> text, false);
		return allowed;
	}
}
