package dev.sprayart.platform.neoforge;

import dev.sprayart.SprayArt;
import dev.sprayart.gametest.SprayArtTests;
import net.minecraft.gametest.framework.GameTestHelper;
//? if <1.21.5 {
import net.minecraft.gametest.framework.GameTest;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.registration.NetworkRegistry;
//?} else {
/*import java.util.function.Consumer;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;
*///?}

/** Runs the shared checks on this loader. */
//? if <1.21.5 {
@GameTestHolder(SprayArt.MOD_ID)
@PrefixGameTestTemplate(false)
//?} else
/*@EventBusSubscriber(modid = SprayArt.MOD_ID)*/
public final class SprayArtGameTests {
    private SprayArtGameTests() {
    }

    //? if <1.21.5 {
    @GameTest(template = SprayArtTests.SITE, timeoutTicks = SprayArtTests.MAX_TICKS)
    public static void all(GameTestHelper helper) {
        // Sable sends something to whoever joins, which a connection that takes nothing makes an error.
        SprayArtTests.all(helper, NetworkRegistry::configureMockConnection);
    }
    //?} else {
    /*/^* The test's name, and its function's. ^/
    private static final ResourceLocation ALL_NAME = ResourceLocation.fromNamespaceAndPath(SprayArt.MOD_ID, "all");
    private static final ResourceKey<Consumer<GameTestHelper>> ALL =
        ResourceKey.create(Registries.TEST_FUNCTION, ALL_NAME);

    /^* Registers the test functions. ^/
    @SubscribeEvent
    static void registerFunctions(RegisterEvent event) {
        event.register(Registries.TEST_FUNCTION, functions -> functions.register(ALL_NAME, SprayArtGameTests::all));
    }

    /^* Plays every test. ^/
    private static void all(GameTestHelper helper) {
        SprayArtTests.all(helper);
    }

    /^* Registers a test for each function, in an environment that changes nothing, on the empty site. ^/
    @SubscribeEvent
    static void registerTests(RegisterGameTestsEvent event) {
        var environment = event.registerEnvironment(
            ResourceLocation.fromNamespaceAndPath(SprayArt.MOD_ID, "plain"));
        var site = ResourceLocation.fromNamespaceAndPath(SprayArt.MOD_ID, SprayArtTests.SITE);
        event.registerTest(ALL_NAME, data -> new FunctionGameTestInstance(ALL, data),
            new TestData<>(environment, site, SprayArtTests.MAX_TICKS, 0, true));
    }
    *///?}
}
