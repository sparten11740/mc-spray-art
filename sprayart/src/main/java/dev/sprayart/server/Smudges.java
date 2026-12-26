package dev.sprayart.server;

import dev.sprayart.SprayArt;
import dev.sprayart.mc.block.Wells;
import dev.sprayart.net.HandsMessage;
import dev.sprayart.paint.Hands;
import dev.sprayart.paint.Paint;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * The paint on the hands of those who spray. It stays on them while they are away, and in a file while the server is
 * stopped.
 */
final class Smudges {
    /** How often water takes some and it is looked what is left, in ticks. */
    private static final int PULSE = 5;
    /** What water takes in that time, in ticks of spraying: all of it in two seconds, and rain in 30. */
    private static final int IN_WATER = Hands.FULL * PULSE / 40;
    private static final int IN_RAIN = Hands.FULL * PULSE / 600;
    /** How often it is looked who is near those with paint on their hands, in ticks, and how near, in blocks. */
    private static final int LOOK_EVERY = 20;
    private static final double CAUGHT_WITHIN = 5;
    private final Path file;
    private final Map<UUID, Smudged> smudged = new HashMap<>();

    /** A player with paint on their hands. */
    private static final class Smudged {
        private Hands hands = Hands.CLEAN;
        /** As the clients have it by now. */
        private List<Hands.Look> told = List.of();
        private final Audience audience = new Audience();
    }

    private Smudges(Path file) {
        this.file = file;
    }

    /** As the world was left. What can't be read is no loss, as it would fade soon. */
    static Smudges read(Path file) {
        Smudges smudges = new Smudges(file);
        try {
            Lines.read(file).forEach(smudges::add);
        } catch (IOException e) {
            SprayArt.LOG.warn("Could not read who has paint on their hands", e);
        }
        return smudges;
    }

    /** A line has the player, when they sprayed last, and each paint with its amount. */
    private void add(String line) {
        String[] parts = line.strip().split("[ =]");
        try {
            List<Hands.Smear> smears = new ArrayList<>();
            for (int at = 2; at + 1 < parts.length; at += 2) {
                Paint paint = Paint.of(parts[at], null);
                int amount = Integer.parseInt(parts[at + 1]);
                if (paint != null && amount > 0 && amount <= Hands.FULL && smears.size() < Hands.MOST) {
                    smears.add(new Hands.Smear(paint, amount));
                }
            }
            on(UUID.fromString(parts[0])).hands = new Hands(smears, Long.parseLong(parts[1]));
        } catch (IllegalArgumentException | ArrayIndexOutOfBoundsException e) {
            SprayArt.LOG.warn("This is no paint on hands: {}", line);
        }
    }

    /** As the server stops. There is no file in a world where nobody ever sprayed. */
    void save() {
        if (smudged.isEmpty() && !Files.exists(file)) {
            return;
        }
        List<String> lines = new ArrayList<>();
        smudged.forEach((player, on) -> lines.add(player + " " + on.hands.sprayed() + on.hands.smears().stream()
            .map(smear -> " " + smear.paint().id() + "=" + smear.amount()).collect(Collectors.joining())));
        try {
            Lines.write(file, lines);
        } catch (IOException e) {
            SprayArt.LOG.warn("Could not save who has paint on their hands", e);
        }
    }

    private Smudged on(UUID player) {
        return smudged.computeIfAbsent(player, id -> new Smudged());
    }

    /** The player sprays for a tick. */
    void spray(ServerPlayer player, Paint paint) {
        Smudged on = on(player.getUUID());
        on.hands = on.hands.sprayed(paint, now(player.level().getServer()));
    }

    /** Takes it all off. Whether there was any. */
    boolean wash(ServerPlayer player) {
        Smudged on = smudged.get(player.getUUID());
        boolean stained = on != null && !on.hands.isClean(now(player.level().getServer()));
        if (stained) {
            on.hands = Hands.CLEAN;
        }
        return stained;
    }

    boolean isOn(ServerPlayer player) {
        Smudged on = smudged.get(player.getUUID());
        return on != null && !on.hands.isClean(now(player.level().getServer()));
    }

    /** The same in every level, and it goes on where it was once the server runs again. */
    private static long now(MinecraftServer server) {
        return server.overworld().getGameTime();
    }

    void arrived(ServerPlayer viewer) {
        smudged.values().forEach(on -> on.audience.arrived(viewer));
    }

    void tick(MinecraftServer server) {
        smudged.forEach((id, on) -> watch(server.getPlayerList().getPlayer(id), on));
        if (server.getTickCount() % PULSE == 0) {
            smudged.entrySet().removeIf(each -> !pulse(server, each.getKey(), each.getValue()));
        }
    }

    /** What can't wait: a player may be alive again soon. */
    private static void watch(ServerPlayer player, Smudged on) {
        if (player == null) {
            return;
        }
        if (player.isDeadOrDying()) {
            on.hands = Hands.CLEAN;
        }
        boolean stained = !on.hands.isClean(now(player.level().getServer()));
        if (stained && player.tickCount % LOOK_EVERY == 0 && isCaught(player)) {
            Awards.give(player, "caught_red_handed");
        }
    }

    /** Whether someone is near enough to see the paint on the player's hands. One who is hidden gives away nothing. */
    private static boolean isCaught(ServerPlayer player) {
        return player.level().players().stream().anyMatch(other -> other != player && !other.isSpectator()
            && !other.isInvisible() && other.closerThan(player, CAUGHT_WITHIN));
    }

    /** Whether there is any left. */
    private static boolean pulse(MinecraftServer server, UUID id, Smudged on) {
        ServerPlayer player = server.getPlayerList().getPlayer(id);
        if (player != null) {
            on.hands = rinsed(player, on.hands);
        }
        List<Hands.Look> looks = player == null ? List.of() : on.hands.looks(now(server));
        if (!looks.isEmpty()) {
            if (on.audience.tell(player, !looks.equals(on.told), () -> new HandsMessage(id, looks))) {
                on.told = looks;
            }
        } else if (!on.told.isEmpty()) {
            on.audience.end(server, new HandsMessage(id, looks));
            on.told = looks;
        }
        return !on.hands.isClean(now(server));
    }

    private static Hands rinsed(ServerPlayer player, Hands hands) {
        if (player.isInWater() || Wells.isFilledCauldron(player.level(), player.blockPosition())) {
            return hands.washed(IN_WATER);
        }
        return player.isInWaterOrRain() ? hands.washed(IN_RAIN) : hands;
    }
}
