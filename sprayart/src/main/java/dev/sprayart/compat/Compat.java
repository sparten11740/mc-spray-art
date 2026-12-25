package dev.sprayart.compat;

import dev.sprayart.BuildInfo;
import dev.sprayart.SprayArt;
import java.util.Optional;
import java.util.function.Function;

/**
 * Enters the integration with Luminel where a version that fits is installed. It is named by its class's name, so a
 * game without Luminel never loads a class that needs it. Another version is left be and never stops the game.
 */
public final class Compat {
    private static final String LUMINEL = "luminel";
    private static final String INTEGRATION = "dev.sprayart.compat.luminel.client.LuminelIntegration";

    private Compat() {
    }

    /**
     * Called on a client only, as the mod starts.
     *
     * @param versions the version of a mod that is loaded, by its id
     */
    public static void initClient(Function<String, Optional<String>> versions) {
        Optional<String> loaded = versions.apply(LUMINEL);
        if (loaded.isEmpty()) {
            SprayArt.LOG.info("Spray Art runs without Luminel");
        } else if (VersionFit.fits(BuildInfo.oldestLuminel(), loaded.get())) {
            enter();
        } else {
            SprayArt.LOG.warn("Spray Art needs Luminel 1.x from {} for its light and leaves the {} here be",
                BuildInfo.oldestLuminel(), loaded.get());
        }
    }

    private static void enter() {
        try {
            Class.forName(INTEGRATION).asSubclass(Runnable.class).getConstructor().newInstance().run();
            SprayArt.LOG.info("Spray Art works with Luminel");
        } catch (ReflectiveOperationException | LinkageError e) {
            SprayArt.LOG.warn("Spray Art could not work with Luminel as it is here", e);
        }
    }
}
