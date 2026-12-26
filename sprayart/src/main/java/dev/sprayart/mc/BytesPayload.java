package dev.sprayart.mc;

import dev.sprayart.SprayArt;
import net.minecraft.resources.ResourceLocation;
//? if >=1.21 {
import java.util.function.Function;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
//?}

/** How the game carries the bytes of our messages. What is in them is read later, on the main thread. */
public final class BytesPayload {
    /** Above any message of ours, and well below what the game takes from a server. */
    public static final int MOST_TO_CLIENT = 512 * 1024;
    public static final int MOST_TO_SERVER = 64;
    /** What the server and the client must have alike. It changes with the form of any message. */
    public static final String PROTOCOL = "5";
    /** What a server sends. */
    public static final ResourceLocation PAINT = id("paint");
    /** What a client sends. */
    public static final ResourceLocation TOOL = id("tool");

    private BytesPayload() {
    }

    /** Fabric doesn't compare numbers, so its messages have theirs in the name, and other ones aren't sent at all. */
    private static ResourceLocation id(String path) {
        //? if fabric {
        /*String name = path + "/" + PROTOCOL;
        *///?} else
        String name = path;
        //? if <1.21 {
        /*return new ResourceLocation(SprayArt.MOD_ID, name);
        *///?} else
        return ResourceLocation.fromNamespaceAndPath(SprayArt.MOD_ID, name);
    }

    //? if >=1.21 {
    /** From the server. */
    public record Paint(byte[] bytes) implements CustomPacketPayload {
        public static final Type<Paint> TYPE = new Type<>(PAINT);
        public static final StreamCodec<FriendlyByteBuf, Paint> CODEC =
            codec(Paint::bytes, Paint::new, MOST_TO_CLIENT);

        @Override
        public Type<Paint> type() {
            return TYPE;
        }
    }

    /** From a client. */
    public record Tool(byte[] bytes) implements CustomPacketPayload {
        public static final Type<Tool> TYPE = new Type<>(TOOL);
        public static final StreamCodec<FriendlyByteBuf, Tool> CODEC = codec(Tool::bytes, Tool::new, MOST_TO_SERVER);

        @Override
        public Type<Tool> type() {
            return TYPE;
        }
    }

    private static <T> StreamCodec<FriendlyByteBuf, T> codec(Function<T, byte[]> bytes, Function<byte[], T> make,
        int most) {
        return StreamCodec.of((buffer, payload) -> buffer.writeByteArray(bytes.apply(payload)),
            buffer -> make.apply(buffer.readByteArray(most)));
    }
    //?}
}
