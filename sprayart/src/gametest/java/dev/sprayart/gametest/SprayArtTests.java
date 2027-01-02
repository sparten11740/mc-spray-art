package dev.sprayart.gametest;

import dev.sprayart.SprayArt;
import dev.sprayart.mc.PaintItem;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Consumer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;

/** Runs in a real server without any client classes or Luminel installed. */
public final class SprayArtTests {
    public static final String SITE = "empty";
    public static final int MAX_TICKS = 100;

    private SprayArtTests() {
    }

    public static void all(GameTestHelper helper) {
        all(helper, connection -> { });
    }

    /**
     * Logs what goes wrong in full, as the game's own report leaves out where it did.
     *
     * @param opened has what the loader needs to do with a player's connection before they join
     */
    public static void all(GameTestHelper helper, Consumer<Connection> opened) {
        try {
            check(helper, opened);
        } catch (RuntimeException e) {
            SprayArt.LOG.error("A GameTest failed", e);
            throw e;
        }
    }

    private static void check(GameTestHelper helper, Consumer<Connection> opened) {
        for (PaintItem item : PaintItem.ALL) {
            if (!item.id().equals(BuiltInRegistries.ITEM.getKey(item.item()))) {
                throw new IllegalStateException(item + " is not registered");
            }
        }
        StorageChecks.all(helper);
        SprayChecks.all(helper, opened);
        SableChecks.all(helper, opened, () -> end(helper));
    }

    private static void end(GameTestHelper helper) {
        markPlayed();
        helper.succeed();
    }

    private static void markPlayed() {
        Path file = Path.of(System.getProperty("sprayart.played"));
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, "1");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
