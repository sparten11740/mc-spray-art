package dev.sprayart.platform.fabric;

import dev.sprayart.SprayArt;
import dev.sprayart.gametest.SprayArtTests;
import net.minecraft.gametest.framework.GameTestHelper;
//? if <1.21.5 {
import net.minecraft.gametest.framework.GameTest;
//?} else
/*import net.fabricmc.fabric.api.gametest.v1.GameTest;*/

/** Runs the shared checks on this loader. */
public final class SprayArtGameTests {
    //? if <1.21.5 {
    @GameTest(template = SprayArt.MOD_ID + ":" + SprayArtTests.SITE, timeoutTicks = SprayArtTests.MAX_TICKS)
    //?} else
    /*@GameTest(structure=SprayArt.MOD_ID + ":" + SprayArtTests.SITE, maxTicks = SprayArtTests.MAX_TICKS)*/
    public void all(GameTestHelper helper) {
        SprayArtTests.all(helper);
    }
}
