package dev.sprayart;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** The mod's identity on every loader. */
public final class SprayArt {
    public static final String MOD_ID = "sprayart";
    public static final Logger LOG = LoggerFactory.getLogger(MOD_ID);

    private SprayArt() {
    }

    public static void init(String loader) {
        LOG.info("Spray Art loaded on {}", loader);
    }
}
