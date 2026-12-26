package dev.sprayart.mc;

import java.util.function.Consumer;
import java.util.function.Predicate;

/** What the client's half gives the loader's code, which both sides load. On a server nobody ever sets it. */
public final class ClientLink {
    private static Consumer<byte[]> receiver = bytes -> { };
    private static Predicate<Aim> painted = aim -> false;

    private ClientLink() {
    }

    /** The client's half takes the paint messages from here on. */
    public static void receiveWith(Consumer<byte[]> client) {
        receiver = client;
    }

    /** The client's half tells where paint is from here on. */
    public static void lookWith(Predicate<Aim> client) {
        painted = client;
    }

    /** Whether this client knows of paint there. */
    static boolean isPainted(Aim aim) {
        return painted.test(aim);
    }

    /** A paint message came in, on the client's main thread. */
    public static void received(byte[] bytes) {
        receiver.accept(bytes);
    }
}
