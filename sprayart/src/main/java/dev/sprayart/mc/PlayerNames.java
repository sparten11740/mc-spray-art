package dev.sprayart.mc;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.GameProfileArgument;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/** Players by name and by id, online or not. */
public final class PlayerNames {
    private PlayerNames() {
    }

    /** The players that a command names. */
    public static Map<UUID, String> asked(CommandContext<CommandSourceStack> command, String argument)
        throws CommandSyntaxException {
        Map<UUID, String> players = new LinkedHashMap<>();
        //? if >=1.21.11 {
        /*GameProfileArgument.getGameProfiles(command, argument).forEach(one -> players.put(one.id(), one.name()));
        *///?} else
        GameProfileArgument.getGameProfiles(command, argument).forEach(one -> players.put(one.getId(), one.getName()));
        return players;
    }

    /** The name the server last knew a player by, or the id where it knows none. */
    public static String of(MinecraftServer server, UUID player) {
        ServerPlayer online = server.getPlayerList().getPlayer(player);
        return online != null ? online.getScoreboardName() : known(server, player).orElse(player.toString());
    }

    private static Optional<String> known(MinecraftServer server, UUID player) {
        //? if >=1.21.11 {
        /*return server.services().nameToIdCache().get(player).map(one -> one.name());
        *///?} else
        return Optional.ofNullable(server.getProfileCache()).flatMap(all -> all.get(player)).map(one -> one.getName());
    }
}
