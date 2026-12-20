package dev.qewzdl.throughchunks.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.ArgumentType;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.Commands;
import dev.qewzdl.throughchunks.Messages;
import dev.qewzdl.throughchunks.chunk.ChunkBounds;
import dev.qewzdl.throughchunks.session.GameSession;
import dev.qewzdl.throughchunks.session.GameTimer;
import dev.qewzdl.throughchunks.session.WorldState;

public final class ThroughChunksCommand {
    private ThroughChunksCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        for (String alias : new String[]{"throughchunks", "tc"}) {
            dispatcher.register(Commands.literal(alias)
                    .executes(ctx -> info(ctx.getSource()))
                    .then(Commands.literal("info").executes(ctx -> info(ctx.getSource())))
                    .then(ConfigCommand.build())
                    .then(Commands.literal("stats").executes(ctx -> {
                        var source = ctx.getSource();
                        var stats = session(source).statistics();
                        source.sendSuccess(() -> Messages.text("throughchunks.stats",
                                GameTimer.format(stats.nanos() / 1_000_000_000L), stats.random(), stats.total()), false);
                        return info(source);
                    }))
                    .then(Commands.literal("help").executes(ctx -> {
                        var source = ctx.getSource();
                        source.sendSuccess(() -> Messages.text("throughchunks.help"), false);
                        if (Commands.hasPermission(CommandPermissionLevels.LEVEL_ADMINS).test(source)) {
                            source.sendSuccess(() -> Messages.text("throughchunks.help.admin"), false);
                        }
                        return 1;
                    }))
                    .then(Commands.literal("vote").executes(ctx -> session(ctx.getSource()).transfers
                            .random(ctx.getSource().getPlayerOrException()) ? 1 : 0)
                            .then(Commands.literal("cancel").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_ADMINS))
                                    .executes(ctx -> {
                                        var source = ctx.getSource();
                                        if (!session(source).cancelVote()) {
                                            source.sendFailure(Messages.text("throughchunks.vote.none"));
                                            return 0;
                                        }
                                        source.sendSuccess(() -> Messages.text("throughchunks.vote.ended"), true);
                                        return 1;
                                    })))
                    .then(Commands.literal("random").executes(ctx -> {
                        var player = ctx.getSource().getPlayerOrException();
                        return session(ctx.getSource()).transfers.random(player) ? 1 : 0;
                    }))
                    .then(Commands.literal("reload").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_ADMINS))
                            .executes(ctx -> {
                                session(ctx.getSource()).reload();
                                ctx.getSource().sendSuccess(() -> Messages.text("throughchunks.reload"), true);
                                return 1;
                            }))
                    .then(Commands.literal("set").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_ADMINS))
                            .then(Commands.argument("chunkX", coordinate()).then(Commands.argument("chunkZ", coordinate())
                                    .executes(ctx -> {
                                        var source = ctx.getSource();
                                        var game = session(source);
                                        var chunk = new ChunkBounds(IntegerArgument.getInteger(ctx, "chunkX"),
                                                IntegerArgument.getInteger(ctx, "chunkZ"));
                                        if ((source.getPlayer() == null || game.participates(source.getPlayer()))
                                                && game.transfers.set(chunk)) {
                                            source.sendSuccess(() -> Messages.text("throughchunks.search"), true);
                                            return 1;
                                        }
                                        source.sendFailure(Messages.text("throughchunks.unavailable"));
                                        return 0;
                                    })))));
        }
    }

    private static ArgumentType<Integer> coordinate() {
        return IntegerArgument.integer(-ChunkBounds.LIMIT, ChunkBounds.LIMIT - 1);
    }

    private static GameSession session(CommandSourceStack source) {
        return WorldState.session(source.getServer());
    }

    private static int info(CommandSourceStack source) {
        var game = session(source);
        var current = game.active();
        source.sendSuccess(() -> current == null ? Messages.text("throughchunks.pending")
                : Messages.text("throughchunks.info", current.dimension().identifier().toString(),
                current.bounds().x(), current.bounds().z(), game.team().size(), (game.remaining() + 999) / 1000,
                Messages.text(game.searching() ? "throughchunks.search" : "throughchunks.idle")), false);
        return 1;
    }
}
