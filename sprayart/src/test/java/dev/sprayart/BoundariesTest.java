package dev.sprayart;

import static org.junit.jupiter.api.Assertions.assertFalse;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/** Keeps loaders, client code, other mods and special blocks where they belong, imported or named in full. */
final class BoundariesTest {
    private static final Pattern LOADER = Pattern.compile("net\\.(fabricmc|minecraftforge|neoforged)\\.");
    private static final Pattern CLIENT = Pattern.compile("(net\\.minecraft\\.client|com\\.mojang\\.blaze3d)\\.");
    private static final Pattern LUMINEL = Pattern.compile("dev\\.luminel\\.");
    private static final Pattern SABLE = Pattern.compile("dev\\.ryanhcode\\.");
    /** Any class of blocks, all of the game's blocks and their tags, and what in mc/block/ is not for others. */
    private static final Pattern KIND = Pattern.compile("net\\.minecraft\\.(world\\.level\\.block\\."
        + "(?!Block;|RenderShape;|state\\.|entity\\.)|tags\\.BlockTags)|mc\\.block\\.(?!(BlockKinds?|Wells);)\\w+");
    /**
     * Water puts out what burns, any block will do to tell that the game has loaded its models anew, and the bench is a
     * block of the mod's own.
     */
    private static final Set<String> KINDS_ELSEWHERE = Set.of("main/java/dev/sprayart/mc/MixingBench.java",
        "main/java/dev/sprayart/server/Water.java",
        "main/java/dev/sprayart/client/Models.java");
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
        assertFalse(!path.contains("/compat/sable/") && !path.contains("/mixin/sable/") && SABLE.matcher(code).find(),
            path + " names Sable");
        boolean mayAsk = !path.startsWith("main/") || path.contains("/mc/block/") || KINDS_ELSEWHERE.contains(path);
        assertFalse(!mayAsk && KIND.matcher(code).find(),
            path + " asks for a kind of block, which a class in mc/block/ is for");
    }
}
