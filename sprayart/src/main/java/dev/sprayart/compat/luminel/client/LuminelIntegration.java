package dev.sprayart.compat.luminel.client;

import dev.luminel.api.LightOwner;
import dev.luminel.api.LuminelApi;
import dev.sprayart.SprayArt;

/** Everything Spray Art does with Luminel belongs in this package. For now it only claims its lights' owner. */
public final class LuminelIntegration implements Runnable {
    private final LightOwner owner = LuminelApi.owner(SprayArt.MOD_ID);

    @Override
    public void run() {
        SprayArt.LOG.debug("Spray Art's lights belong to {}", owner);
    }
}
