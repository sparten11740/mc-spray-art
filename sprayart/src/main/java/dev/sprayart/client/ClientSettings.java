package dev.sprayart.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.sprayart.SprayArt;
import dev.sprayart.paint.Canvas;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.client.Minecraft;

/**
 * What a player has set for their own game, on any server. It is kept in config/sprayart.json, and only read and
 * written on the game's own thread.
 */
final class ClientSettings {
    private static final String FILE = SprayArt.MOD_ID + ".json";
    private static final String PIXELATED = "pixelated";
    /** Null until it was asked for, as the game's folder is not known when the mod starts on every loader. */
    private static Boolean pixelated;

    private ClientSettings() {
    }

    /** Whether paint is shown in pixels as large as those of the game's own blocks. */
    static boolean isPixelated() {
        if (pixelated == null) {
            pixelated = read();
        }
        return pixelated;
    }

    /** The texels across a pixel of paint, as it is shown. */
    static int pixel() {
        return isPixelated() ? Canvas.PIXEL : 1;
    }

    static void setPixelated(boolean now) {
        pixelated = now;
        JsonObject json = new JsonObject();
        json.addProperty(PIXELATED, now);
        try {
            Files.createDirectories(file().getParent());
            Files.writeString(file(), json + "\n");
        } catch (IOException e) {
            SprayArt.LOG.warn("Could not save {}, so the settings hold until the game is closed", file(), e);
        }
    }

    private static boolean read() {
        if (!Files.exists(file())) {
            return false;
        }
        try {
            JsonObject json = JsonParser.parseString(Files.readString(file())).getAsJsonObject();
            return json.has(PIXELATED) && json.get(PIXELATED).getAsBoolean();
        } catch (IOException | RuntimeException e) {
            SprayArt.LOG.warn("Could not read {}, so the settings are as they were at first", file(), e);
            return false;
        }
    }

    private static Path file() {
        return Minecraft.getInstance().gameDirectory.toPath().resolve("config").resolve(FILE);
    }
}
