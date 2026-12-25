package dev.sprayart;

import static org.junit.jupiter.api.Assertions.assertFalse;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/** Keeps loaders, client code and Luminel where they belong, imported or named in full. */
final class BoundariesTest {
    private static final Pattern LOADER = Pattern.compile("net\\.(fabricmc|minecraftforge|neoforged)\\.");
    private static final Pattern CLIENT = Pattern.compile("(net\\.minecraft\\.client|com\\.mojang\\.blaze3d)\\.");
    private static final Pattern LUMINEL = Pattern.compile("dev\\.luminel\\.");
    private static final Path SRC = Path.of(System.getProperty("sprayart.project"), "src");

    @Test
    void codeStaysWhereItBelongs() throws IOException {
        try (var files = Files.walk(SRC)) {
            for (Path file : files.filter(path -> path.toString().endsWith(".java")).toList()) {
                check(SRC.relativize(file).toString().replace('\\', '/'), Files.readString(file));
            }
        }
    }

    private static void check(String path, String code) {
        if (path.startsWith("test/")) {
            return;
        }
        assertFalse(!path.contains("/platform/") && LOADER.matcher(code).find(), path + " names a loader");
        assertFalse(!path.contains("/client/") && CLIENT.matcher(code).find(), path + " names client code");
        assertFalse(!path.contains("/compat/luminel/") && LUMINEL.matcher(code).find(), path + " names Luminel");
    }
}
