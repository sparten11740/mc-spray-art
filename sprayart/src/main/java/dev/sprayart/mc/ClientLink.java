package dev.sprayart.mc;

import java.util.function.Consumer;

/** What the client's half gives the loader's code, which both sides load. On a server nobody ever sets it. */
public final class ClientLink {
    private static Consumer<byte[]> receiver = bytes -> { };

    private ClientLink() {
    }

    /** The client's half takes the paint messages from here on. */
    public static void receiveWith(Consumer<byte[]> client) {
        receiver = client;
    }

    /** A paint message came in, on the client's main thread. */
    public static void received(byte[] bytes) {
        receiver.accept(bytes);
    }
}
