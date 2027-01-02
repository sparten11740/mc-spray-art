package dev.sprayart;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Properties;

/** What the code needs to know of its own build, from the file common.gradle.kts writes beside this class. */
public final class BuildInfo {
    private static final Properties PROPERTIES = read();

    private BuildInfo() {
    }

    /** The oldest Luminel the integration works with on this jar's Minecraft. */
    public static String oldestLuminel() {
        return PROPERTIES.getProperty("luminel_min_version", "");
    }

    /** The oldest companion of Sable the integration works with, or nothing where there is no Sable for it. */
    public static String oldestSable() {
        return PROPERTIES.getProperty("sable_companion_version", "");
    }

    private static Properties read() {
        Properties properties = new Properties();
        try (InputStream in = BuildInfo.class.getResourceAsStream("build.properties")) {
            if (in != null) {
                properties.load(in);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return properties;
    }
}
