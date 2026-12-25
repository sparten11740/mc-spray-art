package dev.sprayart.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Bans must hold over a restart, and a file that someone edited must lose nothing. */
final class BansTest {
    private static final UUID ANNA = new UUID(1, 2);
    private static final UUID BEN = new UUID(3, 4);
    @TempDir
    private Path folder;

    @Test
    void bansHoldUntilPardoned() throws IOException {
        Path file = folder.resolve("world/banned.txt");
        Bans bans = Bans.read(file);
        assertTrue(bans.ban(ANNA, "Anna"));
        assertFalse(bans.ban(ANNA, "Anna"));
        assertTrue(bans.ban(BEN, "Ben"));
        Bans later = Bans.read(file);
        assertTrue(later.contains(ANNA) && later.contains(BEN));
        assertTrue(later.pardon(ANNA));
        assertFalse(later.pardon(ANNA));
        Bans last = Bans.read(file);
        assertFalse(last.contains(ANNA));
        assertTrue(last.contains(BEN));
    }

    @Test
    void whatIsNoPlayerStays() throws IOException {
        Path file = folder.resolve("banned.txt");
        Files.write(file, List.of("# painted over the town hall", "", ANNA + "   Anna", "Ben"));
        Bans bans = Bans.read(file);
        assertTrue(bans.contains(ANNA));
        bans.ban(BEN, "Ben");
        assertEquals(List.of("# painted over the town hall", "Ben", ANNA + " Anna", BEN + " Ben"),
            Files.readAllLines(file));
    }
}
