package dev.sprayart.compat.luminel.client;

import dev.luminel.api.Light;
import dev.luminel.api.LightOwner;
import dev.luminel.api.LightPriority;
import dev.luminel.api.LuminelApi;
import dev.luminel.api.PointLight;
import dev.sprayart.SprayArt;
import dev.sprayart.client.NeonLight;
import dev.sprayart.paint.Glow;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.Direction;

/** Everything Spray Art does with Luminel belongs in this package: neon paint casts its color on what is around it. */
public final class LuminelIntegration implements Runnable, NeonLight.Lamps {
    /**
     * How bright the light of one block's face full of neon is. That of four is twice as bright, so that a small tag
     * glows too and a mural doesn't dazzle.
     */
    private static final double INTENSITY = 0.7;
    /** How far it shines, in blocks, and how far before the wall it is, which it lights too. */
    private static final float REACH = 6;
    private static final double BEFORE = 0.05;
    private final LightOwner owner = LuminelApi.owner(SprayArt.MOD_ID);

    @Override
    public void run() {
        NeonLight.castThrough(this);
    }

    @Override
    public boolean areOn() {
        return LuminelApi.drawing();
    }

    @Override
    public void cast(ClientLevel level, Map<Glow.Cell, Glow> glows) {
        Map<Glow.Cell, Light> lights = new HashMap<>();
        glows.forEach((cell, glow) -> lights.put(cell, light(cell, glow)));
        // Where there are too many lights, those of lamps and signs go first.
        owner.<Glow.Cell>keyedGroupFor(this, level).priority(LightPriority.LOW).set(lights);
    }

    /** One light can't be brighter than 1, but it can count as several, as Luminel's guide has it. */
    private static Light light(Glow.Cell cell, Glow glow) {
        Direction side = Direction.from3DDataValue(cell.face().ordinal());
        double shine = INTENSITY * Math.sqrt(glow.strength());
        double intensity = Math.min(1, shine) * glow.brightness();
        return PointLight.at(glow.x() + BEFORE * side.getStepX(), glow.y() + BEFORE * side.getStepY(),
                glow.z() + BEFORE * side.getStepZ())
            .facing(side.getStepX(), side.getStepY(), side.getStepZ()).color(glow.rgb()).intensity((float) intensity)
            .countsAs((float) Math.max(1, shine)).reach(REACH);
    }
}
