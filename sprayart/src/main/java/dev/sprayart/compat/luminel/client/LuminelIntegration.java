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
    /** How bright a block's face full of neon is. */
    private static final double INTENSITY = 0.5;
    /** How far it shines, in blocks, and how far before the wall the light is. */
    private static final float REACH = 6;
    private static final double BEFORE = 0.3;
    private final LightOwner owner = LuminelApi.owner(SprayArt.MOD_ID);

    @Override
    public void run() {
        NeonLight.castThrough(this);
    }

    @Override
    public void cast(ClientLevel level, Map<Glow.Cell, Glow> glows) {
        Map<Glow.Cell, Light> lights = new HashMap<>();
        glows.forEach((cell, glow) -> lights.put(cell, light(cell, glow)));
        // Where there are too many lights, those of lamps and signs go first.
        owner.<Glow.Cell>keyedGroupFor(this, level).priority(LightPriority.LOW).set(lights);
    }

    /** One light that stands for many counts as so many, as Luminel's guide has it. */
    private static Light light(Glow.Cell cell, Glow glow) {
        Direction side = Direction.from3DDataValue(cell.face().ordinal());
        double strength = glow.strength();
        double shown = INTENSITY * Math.min(1, strength) * glow.brightness();
        return PointLight.at(glow.x() / strength + BEFORE * side.getStepX(),
                glow.y() / strength + BEFORE * side.getStepY(), glow.z() / strength + BEFORE * side.getStepZ())
            .color(glow.rgb()).intensity((float) shown).countsAs((float) Math.max(1, strength))
            .reach(REACH + cell.size() - 1);
    }
}
