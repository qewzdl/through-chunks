package dev.qewzdl.throughchunks.command;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import dev.qewzdl.throughchunks.config.ConfigFile;
import dev.qewzdl.throughchunks.config.ServerConfig;
import dev.qewzdl.throughchunks.session.WorldState;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.BooleanArgument;
import net.minecraft.commands.arguments.IntegerArgument;
import dev.qewzdl.throughchunks.Messages;
import org.slf4j.LoggerFactory;
import java.io.IOException;

final class ConfigCommand {
    private record Option(String name, String field, int min, int max) {
        Option(String name, String field) { this(name, field, 0, 0); }

        Object read(ServerConfig config) {
            var value = ConfigFile.properties(config).getAsJsonPrimitive(field);
            if (max == 0) return value.getAsBoolean();
            return value.getAsInt();
        }
    }

    private static final Option[] OPTIONS = {
            new Option("cooldown", "teleportCooldownSeconds", 0, 86400),
            new Option("minDistance", "minimumTeleportDistanceChunks", 1, 1_875_000),
            new Option("maxDistance", "maximumTeleportDistanceChunks", 1, 1_875_000),
            new Option("searchAttempts", "maximumSearchAttempts", 1, 1024),
            new Option("voting", "enableTeleportVoting"),
            new Option("voteDuration", "teleportVoteDurationSeconds", 1, 3600),
            new Option("randomTeleport", "allowRandomTeleport"),
            new Option("pearlTeleport", "allowEnderPearlTeleport"),
            new Option("preload", "enableTeleportPreloading"),
            new Option("preloadRadius", "teleportPreloadRadius", 0, 2),
            new Option("preloadDelay", "teleportPreloadDelaySeconds", 0, 86400)
    };

    private ConfigCommand() {}

    static LiteralArgumentBuilder<CommandSourceStack> build() {
        java.util.function.Predicate<CommandSourceStack> admin = Commands.hasPermission(CommandPermissionLevels.LEVEL_ADMINS);
        var get = Commands.literal("get");
        var set = Commands.literal("set").requires(admin);
        var reset = Commands.literal("reset").requires(admin)
                .then(Commands.literal("all").executes(ctx -> save(ctx.getSource(), null, null)));
        for (var option : OPTIONS) {
            get.then(Commands.literal(option.name).executes(ctx -> show(ctx.getSource(), option)));
            reset.then(Commands.literal(option.name).executes(ctx ->
                    save(ctx.getSource(), option, option.read(ServerConfig.DEFAULT))));
            var command = Commands.literal(option.name);
            if (option.max == 0) {
                command.then(Commands.argument("value", BooleanArgument.bool()).executes(ctx ->
                        save(ctx.getSource(), option, BooleanArgument.getBool(ctx, "value"))));
            } else {
                command.then(Commands.argument("value", IntegerArgument.integer(option.min, option.max)).executes(ctx ->
                        save(ctx.getSource(), option, IntegerArgument.getInteger(ctx, "value"))));
            }
            set.then(command);
        }
        return Commands.literal("config").then(get).then(set).then(reset).executes(ctx -> {
            for (var option : OPTIONS) show(ctx.getSource(), option);
            return 1;
        });
    }

    private static int show(CommandSourceStack source, Option option) {
        var value = option.read(WorldState.session(source.getServer()).config());
        source.sendSuccess(() -> Messages.text("throughchunks.config.value", option.name, value.toString()), false);
        return 1;
    }

    private static int save(CommandSourceStack source, Option option, Object value) {
        var session = WorldState.session(source.getServer());
        try {
            var next = option == null ? ServerConfig.DEFAULT
                    : ConfigFile.replace(session.config(), option.field, value, ServerConfig.class);
            session.configure(next);
        } catch (IOException | SecurityException error) {
            LoggerFactory.getLogger("throughchunks").error("Cannot save server settings", error);
            source.sendFailure(Messages.text("throughchunks.config.failed"));
            return 0;
        } catch (RuntimeException invalid) {
            source.sendFailure(Messages.text("throughchunks.config.invalid"));
            return 0;
        }
        source.sendSuccess(() -> Messages.text("throughchunks.config.saved"), true);
        return option == null ? 1 : show(source, option);
    }
}
