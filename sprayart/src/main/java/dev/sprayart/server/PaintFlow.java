package dev.sprayart.server;

import dev.sprayart.mc.CanPaint;
import dev.sprayart.mc.Flow;
import dev.sprayart.mc.Jet;
import dev.sprayart.paint.Paint;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

/** Paint out of a can. It gets on the hands that hold it, and on a player who stands in its way. */
public final class PaintFlow implements Flow {
    @Override
    public boolean stopsAt(Entity entity) {
        return Jet.isPlayer(entity);
    }

    @Override
    public void act(Sprayer by, ServerPlayer player, Jet jet, double reach) {
        Paint paint = CanPaint.of(player.getUseItem());
        by.graffiti().smudges().spray(player, paint);
        if (jet.entity() instanceof ServerPlayer other) {
            by.graffiti().stains().spray(player, other, paint);
        }
    }
}
