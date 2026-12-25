package dev.sprayart.server;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** The players who may not paint in a world. A file has a line for each, with the name for people who read it. */
final class Bans {
    private final Path file;
    private final Map<UUID, String> banned = new LinkedHashMap<>();
    /** Lines that name no player. They are kept as they are. */
    private final List<String> others = new ArrayList<>();

    /** With nobody banned yet. */
    Bans(Path file) {
        this.file = file;
    }

    /** The bans in a file, none where there is no such file yet. */
    static Bans read(Path file) throws IOException {
        Bans bans = new Bans(file);
        if (Files.exists(file)) {
            // Never fails on an odd letter, as reading the lines would.
            new String(Files.readAllBytes(file), StandardCharsets.UTF_8).lines().filter(line -> !line.isBlank())
                .forEach(bans::add);
        }
        return bans;
    }

    private void add(String line) {
        String[] parts = line.strip().split("\\s+", 2);
        try {
            banned.put(UUID.fromString(parts[0]), parts.length > 1 ? parts[1] : "");
        } catch (IllegalArgumentException e) {
            others.add(line);
        }
    }

    boolean contains(UUID player) {
        return banned.containsKey(player);
    }

    /** Whether the player wasn't banned yet. The ban holds even where it can't be saved. */
    boolean ban(UUID player, String name) throws IOException {
        if (banned.putIfAbsent(player, name) != null) {
            return false;
        }
        save();
        return true;
    }

    /** Whether the player was banned. */
    boolean pardon(UUID player) throws IOException {
        if (banned.remove(player) == null) {
            return false;
        }
        save();
        return true;
    }

    /** The file is replaced as a whole, so that a crash leaves the old one or the new one. */
    private void save() throws IOException {
        List<String> lines = new ArrayList<>(others);
        banned.forEach((player, name) -> lines.add((player + " " + name).strip()));
        Files.createDirectories(file.getParent());
        Path written = file.resolveSibling(file.getFileName() + ".new");
        Files.write(written, lines);
        Files.move(written, file, StandardCopyOption.REPLACE_EXISTING);
    }
}
