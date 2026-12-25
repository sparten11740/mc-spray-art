package dev.sprayart.platform.forge;

import dev.sprayart.SprayArt;
import dev.sprayart.gametest.SprayArtTests;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Runs the shared checks on this loader. */
@GameTestHolder(SprayArt.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SprayArtGameTests {
    private SprayArtGameTests() {
    }

    @GameTest(template = SprayArtTests.SITE, timeoutTicks = SprayArtTests.MAX_TICKS)
    public static void all(GameTestHelper helper) {
        SprayArtTests.all(helper);
    }
}
