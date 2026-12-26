package dev.sprayart.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.sprayart.SprayArt;
import dev.sprayart.mc.Aim;
import dev.sprayart.mc.CanLoad;
import dev.sprayart.mc.CanPaint;
import dev.sprayart.mc.ClientLink;
import dev.sprayart.mc.Mixing;
import dev.sprayart.mc.Overlay;
import dev.sprayart.mc.PaintItem;
import dev.sprayart.mc.Sponge;
import dev.sprayart.mc.SprayTool;
import dev.sprayart.mc.ToolWidth;
import dev.sprayart.net.DoneMessage;
import dev.sprayart.net.HandsMessage;
import dev.sprayart.net.PaintMessage;
import dev.sprayart.net.ServerMessage;
import dev.sprayart.net.StainMessage;
import dev.sprayart.net.ToolMessage;
import dev.sprayart.paint.Paint;
import dev.sprayart.paint.Texel;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
//? if <26.1
import net.minecraft.client.renderer.MultiBufferSource;
//? if >=1.21.11 {
/*import net.minecraft.client.renderer.rendertype.RenderType;
*///?} else
import net.minecraft.client.renderer.RenderType;
//? if <1.21.4
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** The client's half: it keeps and draws the paint the server tells of, and sends the keys for the tool in hand. */
public final class PaintClient {
    //? if >=1.21.9 {
    /*private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(PaintItem.SPRAY_CAN.id());
    *///?} else
    private static final String CATEGORY = "key.categories.sprayart";
    /** As far as the game lets a player in Creative pick blocks. A can picks paint as far as it sprays. */
    private static final double PICK_REACH = 5;
    private final PaintAtlas atlas = new PaintAtlas();
    private final ClientPaint paint = new ClientPaint();
    private final PaintRenderer renderer = new PaintRenderer(paint, atlas);
    private final NeonLight neonLight = new NeonLight(paint);
    private final Sprays sprays = new Sprays(paint);
    private final Consumer<byte[]> toServer;
    private final Guesses guesses;
    private final KeyMapping undo = key("undo", InputConstants.KEY_Z);
    private final KeyMapping color = key("color", InputConstants.KEY_V);
    private ClientLevel level;
    private long ticks;

    /** @param toServer sends the bytes of a tool message */
    public PaintClient(Consumer<byte[]> toServer) {
        this.toServer = toServer;
        guesses = new Guesses(paint, atlas, message -> toServer.accept(message.encode()));
        ClientLink.receiveWith(this::received);
        ClientLink.lookWith(aim -> paint.isPainted(level, aim));
        ClientLink.mixWith(this::mix);
    }

    private static KeyMapping key(String name, int key) {
        return new KeyMapping("key.sprayart." + name, key, CATEGORY);
    }

    //? if <1.21.4 {
    /** Tells the models of tools when they are in use, once there are items. Later the game does by itself. */
    public static void showUse() {
        for (PaintItem tool : PaintItem.ALL) {
            ItemProperties.register(tool.item(), PaintItem.id("in_use"),
                (stack, level, user, seed) -> Grip.isInUse(user, stack) ? 1 : 0);
        }
    }
    //?}

    /** The keys, for the loader to register. */
    public List<KeyMapping> keys() {
        return List.of(undo, color);
    }

    private void received(byte[] bytes) {
        enter(Minecraft.getInstance().level);
        ServerMessage message;
        try {
            message = ServerMessage.decode(bytes);
        } catch (IllegalArgumentException e) {
            SprayArt.LOG.warn("The server sent paint that can't be read", e);
            return;
        }
        if (message instanceof PaintMessage painted) {
            paint.apply(painted, atlas);
        } else if (message instanceof DoneMessage done) {
            guesses.done(done);
        } else if (message instanceof StainMessage stain) {
            StainedPlayers.tell(stain);
        } else if (message instanceof HandsMessage hands) {
            StainedHands.tell(hands);
        }
    }

    /** Paint of another level, or another server, is not this one's. */
    private void enter(ClientLevel now) {
        if (level != now) {
            level = now;
            paint.clear();
            atlas.clear();
            StainedPlayers.clear();
            StainedHands.clear();
            guesses.clear();
            if (now != null) {
                StainLook.ready();
            }
        }
    }

    /** Runs at the end of every client tick. */
    public void tick() {
        Minecraft game = Minecraft.getInstance();
        enter(game.level);
        if (level != null) {
            renderer.tick(level, ticks);
            neonLight.tick(level, ticks++);
            // Before the guesses, as paint falls off the wall in its color.
            sprays.tick(level);
            if (!game.isPaused()) {
                guesses.tick(game.player);
                StainedPlayers.tick();
            }
        }
        LocalPlayer player = game.player;
        ItemStack held = player == null ? null : SprayTool.held(player).orElse(null);
        if (player != null && !game.options.keyUse.isDown() && Sponge.takeUsed()) {
            Sponge.letGo(player);
            toServer.accept(new ToolMessage(ToolMessage.Kind.LET_GO, 0).encode());
        }
        while (undo.consumeClick()) {
            if (held != null) {
                toServer.accept(new ToolMessage(ToolMessage.Kind.UNDO, 0).encode());
            }
        }
        while (color.consumeClick()) {
            if (held != null) {
                choose(player, held);
            }
        }
    }

    /**
     * Runs at the start of every client tick, before the game looks at its own keys: to pick a painted block takes the
     * same paint.
     */
    public void beforeTick() {
        Minecraft game = Minecraft.getInstance();
        LocalPlayer player = game.player;
        ItemStack can = player == null ? null : SprayTool.held(player).filter(SprayTool::isCan).orElse(null);
        if (can == null) {
            return;
        }
        // The key can't tell of a click without taking it from the game, and a quick one is up again by now.
        double reach = Math.max(PICK_REACH, ((SprayTool) can.getItem()).reach());
        int texel = Aim.of(player, reach).map(aim -> paint.texel(player.level(), aim))
            .orElse(Texel.BARE);
        if (texel != Texel.BARE && game.options.keyPickItem.consumeClick()) {
            Paint paint = Paint.of(Texel.paint(texel));
            if (CanLoad.hasPaint(player, can, paint)) {
                pick(player, can, paint);
            } else {
                Overlay.show(player, Component.translatable("message.sprayart.none", name(paint)));
            }
        }
    }

    /** Opens the wheel, or swaps to the paint before where the key is up again already. Only cans have paints. */
    private void choose(LocalPlayer player, ItemStack tool) {
        if (color.isDown()) {
            // The name of the paint chosen last would show behind the wheel.
            Overlay.show(player, Component.empty());
            open(new ColorWheel(color, tool, chosen -> pick(player, tool, chosen), step -> widen(tool, step),
                (kind, byKey) -> open(new PaletteScreen(color, tool, kind, byKey,
                    (place, paint) -> place(tool, place, paint)))));
        } else if (SprayTool.isCan(tool)) {
            pick(player, tool, CanPaint.before(tool));
        }
    }

    private void place(ItemStack can, int place, Paint paint) {
        CanLoad.place(can, place, paint);
        toServer.accept(ToolMessage.place(place, paint).encode());
    }

    /** Opens what a bench is for, where the player has a can in hand. */
    private void mix() {
        LocalPlayer player = Minecraft.getInstance().player;
        ItemStack can = SprayTool.held(player).filter(SprayTool::isCan).orElse(null);
        if (can == null) {
            Overlay.show(player, Component.translatable("message.sprayart.bench"));
        } else {
            open(new MixingScreen(color, player, can, (place, paint) -> mix(player, place, paint)));
        }
    }

    /** In Creative the can changes here at once. Else it takes dyes, which are the server's to count. */
    private void mix(LocalPlayer player, int place, Paint paint) {
        if (player.getAbilities().instabuild) {
            SprayTool.held(player).filter(SprayTool::isCan).ifPresent(can -> Mixing.fill(player, can, place, paint));
        }
        toServer.accept(ToolMessage.mix(place, paint).encode());
    }

    private void widen(ItemStack tool, int step) {
        ToolWidth.set(tool, step);
        toServer.accept(new ToolMessage(ToolMessage.Kind.WIDTH, step).encode());
    }

    static void open(Screen screen) {
        //? if >=26.2 {
        /*Minecraft.getInstance().gui.setScreen(screen);
        *///?} else
        Minecraft.getInstance().setScreen(screen);
    }

    /** Sets the can here at once, and the server's then. */
    private void pick(LocalPlayer player, ItemStack can, Paint chosen) {
        CanPaint.set(can, chosen);
        toServer.accept(new ToolMessage(ToolMessage.Kind.PAINT, chosen.index()).encode());
        MutableComponent name = name(chosen, !CanLoad.hasPaint(player, can, chosen));
        Overlay.show(player, name.withStyle(style -> style.withColor(chosen.rgb())));
    }

    /** What a paint is called, and whether it is used up. */
    static MutableComponent name(Paint paint, boolean empty) {
        return empty ? Component.translatable("paint.sprayart.empty", name(paint)) : name(paint);
    }

    /** What a paint is called. Neon has names of its own, as it has colors. A mixed one goes by its number. */
    static MutableComponent name(Paint paint) {
        MutableComponent color = paint.isMixed()
            ? Component.literal("#" + paint.digits().toUpperCase(Locale.ROOT))
            : Component.translatable("color.minecraft." + paint.color().id());
        return switch (paint.finish()) {
            case MATTE -> color;
            case GLITTER -> Component.translatable("paint.sprayart.glitter", color);
            case NEON -> paint.isMixed() ? Component.translatable("paint.sprayart.neon", color)
                : Component.translatable("paint.sprayart.neon." + paint.color().id());
        };
    }

    /**
     * Readies what the camera sees of the paint, before anything of the frame is drawn from it. Whether there is any.
     */
    public boolean prepare(Vec3 camera) {
        return level != null && renderer.prepare(level, camera);
    }

    /** How the paint is drawn: after the solid blocks and before what is translucent. */
    public static RenderType type() {
        return PaintRenderer.type();
    }

    /** Writes the squares of what was readied, for a pose that stands at the camera. */
    public void draw(PoseStack.Pose pose, VertexConsumer out, Vec3 camera) {
        renderer.draw(level, camera, pose, out);
    }

    //? if <26.1 {
    /** Readies and draws the paint at once. */
    public void drawNow(PoseStack poses, Vec3 camera) {
        if (prepare(camera)) {
            MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
            draw(poses.last(), buffers.getBuffer(type()), camera);
            buffers.endBatch(type());
        }
    }
    //?}

    static Vec3 camera() {
        //? if >=26.2 {
        /*return Minecraft.getInstance().gameRenderer.mainCamera().position();
        *///?} else if >=1.21.11 {
        /*return Minecraft.getInstance().gameRenderer.getMainCamera().position();
        *///?} else
        return Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
    }
}
