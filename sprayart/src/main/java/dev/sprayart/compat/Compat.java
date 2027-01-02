package dev.sprayart.compat;

import dev.sprayart.BuildInfo;
import dev.sprayart.SprayArt;
import java.util.Optional;
import java.util.function.Function;

/**
 * Enters what Spray Art does with other mods, each where a version that fits is installed. That is named by its class's
 * name, so a game without the other mod never loads a class that needs it. Another version is left be and never stops
 * the game.
 */
public final class Compat {
    /** The light of neon paint. */
    private static final Integration LUMINEL = new Integration("Luminel", "luminel", BuildInfo.oldestLuminel(),
        "dev.sprayart.compat.luminel.client.LuminelIntegration");
    /** Paint on ships. Sable brings a small mod along that is made for others to ask. */
    private static final Integration SABLE = new Integration("Sable", "sablecompanion", BuildInfo.oldestSable(),
        "dev.sprayart.compat.sable.SableIntegration");

    /**
     * What Spray Art does with one other mod.
     *
     * @param oldest the oldest version that it works with, or nothing where that mod is not there for this Minecraft
     */
    private record Integration(String name, String mod, String oldest, String entry) {
        void enter(Function<String, Optional<String>> versions) {
            if (oldest.isEmpty()) {
                return;
            }
            Optional<String> loaded = versions.apply(mod);
            if (loaded.isEmpty()) {
                SprayArt.LOG.info("Spray Art runs without {}", name);
            } else if (VersionFit.fits(oldest, loaded.get())) {
                enter();
            } else {
                SprayArt.LOG.warn("Spray Art works with {} ({}) from {} up to its next major version and leaves the {}"
                    + " here be", name, mod, oldest, loaded.get());
            }
        }

        private void enter() {
            try {
                Class.forName(entry).asSubclass(Runnable.class).getConstructor().newInstance().run();
                SprayArt.LOG.info("Spray Art works with {}", name);
            } catch (ReflectiveOperationException | LinkageError e) {
                SprayArt.LOG.warn("Spray Art could not work with {} as it is here", name, e);
            }
        }
    }

    private Compat() {
    }

    /**
     * Called on both sides, as the mod starts.
     *
     * @param versions the version of a mod that is loaded, by its id
     */
    public static void init(Function<String, Optional<String>> versions) {
        SABLE.enter(versions);
    }

    /** Called on a client only, as the mod starts. */
    public static void initClient(Function<String, Optional<String>> versions) {
        LUMINEL.enter(versions);
    }
}
