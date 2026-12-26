package dev.sprayart.server;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;

/** Files beside a world's own, with a line for each thing, to be read by people too. */
final class Lines {
    private Lines() {
    }

    /** The lines that aren't blank, none where there is no such file yet. */
    static List<String> read(Path file) throws IOException {
        // Never fails on an odd letter, as reading the lines would.
        return Files.exists(file) ? new String(Files.readAllBytes(file), StandardCharsets.UTF_8).lines()
            .filter(line -> !line.isBlank()).toList() : List.of();
    }

    /** The file is replaced as a whole, so that a crash leaves the old one or the new one. */
    static void write(Path file, List<String> lines) throws IOException {
        Files.createDirectories(file.getParent());
        Path written = file.resolveSibling(file.getFileName() + ".new");
        Files.write(written, lines);
        Files.move(written, file, StandardCopyOption.REPLACE_EXISTING);
    }
}
