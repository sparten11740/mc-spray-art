package dev.sprayart.gametest;

import dev.sprayart.SprayArt;
import dev.sprayart.mc.PaintItem;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;

/** Runs in a real server without any client classes or Luminel installed. */
public final class SprayArtTests {
    public static final String SITE = "empty";
    public static final int MAX_TICKS = 100;

    private SprayArtTests() {
    }

    /** Logs what goes wrong in full, as the game's own report leaves out where it did. */
    public static void all(GameTestHelper helper) {
        try {
            check(helper);
        } catch (RuntimeException e) {
            SprayArt.LOG.error("A GameTest failed", e);
            throw e;
        }
    }

    private static void check(GameTestHelper helper) {
        for (PaintItem item : PaintItem.ALL) {
            if (!item.id().equals(BuiltInRegistries.ITEM.getKey(item.item()))) {
                throw new IllegalStateException(item + " is not registered");
            }
        }
        StorageChecks.all(helper);
        SprayChecks.all(helper);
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
