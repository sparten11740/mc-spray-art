package dev.sprayart.server;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.sprayart.SprayArt;
import dev.sprayart.mc.Aim;
import dev.sprayart.mc.PlayerNames;
import java.io.IOException;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.GameProfileArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.server.level.ServerPlayer;
//? if >=1.21.11 {
/*import net.minecraft.server.permissions.PermissionCheck;
import net.minecraft.server.permissions.Permissions;
*///?}

/** What operators can do about paint: ask whose it is, take it off, and keep a player from painting. */
public final class PaintCommands {
    private static final String RADIUS = "radius";
    private static final String PLAYER = "player";
    /** Who runs a command. The game refuses it where a player may be one who is offline, so it is a word of its own. */
    private static final String SELF = "@s";
    private static final int FARTHEST = 512;
    private static final double LOOK_REACH = 64;
    private static final int WHOLE = 100;

    private PaintCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal(SprayArt.MOD_ID);
        root.requires(gameMasters());
        root.then(Commands.literal("who").executes(PaintCommands::who));
        root.then(Commands.literal("clean").then(Commands.argument(RADIUS, IntegerArgumentType.integer(1, FARTHEST))
            .executes(command -> clean(command, null))
            .then(Commands.literal(SELF)
                .executes(command -> clean(command, command.getSource().getPlayerOrException().getUUID())))
            .then(Commands.argument(PLAYER, GameProfileArgument.gameProfile()).executes(PaintCommands::cleanOf))));
        root.then(Commands.literal("ban").requires(admins())
            .then(Commands.argument(PLAYER, GameProfileArgument.gameProfile())
                .executes(command -> each(command, "ban", (bans, id, name) -> bans.ban(id, name)))));
        root.then(Commands.literal("pardon").requires(admins())
            .then(Commands.argument(PLAYER, GameProfileArgument.gameProfile())
                .executes(command -> each(command, "pardon", (bans, id, name) -> bans.pardon(id)))));
        dispatcher.register(root);
    }

    /** Those who may use the game's own commands that change the world, a command block among them. */
    private static Predicate<CommandSourceStack> gameMasters() {
        //? if >=1.21.11 {
        /*return Commands.hasPermission(new PermissionCheck.Require(Permissions.COMMANDS_GAMEMASTER));
        *///?} else
        return source -> source.hasPermission(Commands.LEVEL_GAMEMASTERS);
    }

    /** Those who may use the game's own bans. */
    private static Predicate<CommandSourceStack> admins() {
        //? if >=1.21.11 {
        /*return Commands.hasPermission(new PermissionCheck.Require(Permissions.COMMANDS_ADMIN));
        *///?} else
        return source -> source.hasPermission(Commands.LEVEL_ADMINS);
    }

    /** Names the painters of the canvas the operator looks at, each with a share of what is painted there. */
    private static int who(CommandContext<CommandSourceStack> command) throws CommandSyntaxException {
        CommandSourceStack source = command.getSource();
        ServerPlayer player = source.getPlayerOrException();
        Map<UUID, Integer> painters = Aim.of(player, LOOK_REACH)
            .map(aim -> Graffiti.of(source.getServer()).painters(source.getLevel(), aim)).orElse(Map.of());
        if (painters.isEmpty()) {
            source.sendFailure(text("who.none"));
            return 0;
        }
        int all = painters.values().stream().mapToInt(Integer::intValue).sum();
        source.sendSuccess(() -> text("who", ComponentUtils.formatList(painters.entrySet(), painter ->
            text("who.share", painter.getKey() == null ? text("who.unknown")
                : PlayerNames.of(source.getServer(), painter.getKey()), painter.getValue() * WHOLE / all))), false);
        return painters.size();
    }

    private static int cleanOf(CommandContext<CommandSourceStack> command) throws CommandSyntaxException {
        int faces = 0;
        for (UUID painter : PlayerNames.asked(command, PLAYER).keySet()) {
            faces += clean(command, painter);
        }
        return faces;
    }

    /** @param painter whose paint to take off, and everyone's where that is null */
    private static int clean(CommandContext<CommandSourceStack> command, UUID painter) {
        CommandSourceStack source = command.getSource();
        int radius = IntegerArgumentType.getInteger(command, RADIUS);
        int faces = Graffiti.of(source.getServer()).clean(source.getLevel(), BlockPos.containing(source.getPosition()),
            radius, painter, source.getPlayer());
        if (faces == 0) {
            source.sendFailure(text("clean.none", radius));
        } else {
            source.sendSuccess(() -> text("clean", faces), true);
        }
        return faces;
    }

    /** Changes the bans for every player named. */
    private static int each(CommandContext<CommandSourceStack> command, String what, Change change)
        throws CommandSyntaxException {
        CommandSourceStack source = command.getSource();
        Bans bans = Graffiti.of(source.getServer()).bans();
        int changed = 0;
        for (Map.Entry<UUID, String> player : PlayerNames.asked(command, PLAYER).entrySet()) {
            boolean done = true;
            try {
                done = change.make(bans, player.getKey(), player.getValue());
            } catch (IOException e) {
                SprayArt.LOG.error("Could not save who may not paint", e);
                source.sendFailure(text("unsaved"));
            }
            if (done) {
                changed++;
                source.sendSuccess(() -> text(what, player.getValue()), true);
            } else {
                source.sendFailure(text(what + ".already", player.getValue()));
            }
        }
        return changed;
    }

    private static Component text(String key, Object... with) {
        return Component.translatable("commands.sprayart." + key, with);
    }

    /** A change to the bans. It says whether it did anything. */
    @FunctionalInterface
    private interface Change {
        boolean make(Bans bans, UUID player, String name) throws IOException;
    }
}
