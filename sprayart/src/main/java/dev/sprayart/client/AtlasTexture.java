package dev.sprayart.client;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
//? if >=26.4 {
/*import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTexture;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
*///?} else if >=26.3 {
/*import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.textures.FilterMode;
import net.minecraft.client.renderer.texture.AbstractTexture;
*///?} else if >=26.2 {
/*import com.mojang.blaze3d.GpuFormat;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import net.minecraft.client.renderer.texture.AbstractTexture;
*///?} else if >=1.21.11 {
/*import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.TextureFormat;
import net.minecraft.client.renderer.texture.AbstractTexture;
*///?} else {
import com.mojang.blaze3d.platform.TextureUtil;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.server.packs.resources.ResourceManager;
//?}

//? if >=26.4 {
/*/^* A square texture that lives on the graphics card alone and is written a tile at a time. ^/
final class AtlasTexture {
    private final GpuTexture texture;

    AtlasTexture(ResourceLocation id, int side) {
        var device = RenderSystem.getDevice();
        texture = device.createTexture(id::toString, GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING,
            GpuFormat.RGBA8_UNORM, side, side, 1, 1);
        Minecraft.getInstance().getTextureManager().registerProvider(id, new ExternalTextureProvider(
            new TextureResources(texture, device.createTextureView(texture),
                RenderSystem.getSamplerCache().getRepeat(FilterMode.NEAREST))));
    }
*///?} else {
/** A square texture that lives on the graphics card alone and is written a tile at a time. */
final class AtlasTexture extends AbstractTexture {
    AtlasTexture(ResourceLocation id, int side) {
        //? if >=1.21.11 {
        /*var device = RenderSystem.getDevice();
        texture = device.createTexture(id::toString, 5,
            //? if >=26.2 {
            /^GpuFormat.RGBA8_UNORM,
            ^///?} else
            TextureFormat.RGBA8,
            side, side, 1, 1);
        textureView = device.createTextureView(texture);
        sampler = RenderSystem.getSamplerCache().getRepeat(FilterMode.NEAREST);
        *///?} else {
        TextureUtil.prepareImage(getId(), side, side);
        // Pixels stay sharp on the screen too, where nothing else says so.
        setFilter(false, false);
        //?}
        Minecraft.getInstance().getTextureManager().register(id, this);
    }
//?}

    //? if <1.21.4 {
    /** There is no file to load it from. */
    @Override
    public void load(ResourceManager resources) {
    }
    //?}

    /** Sets a pixel of an image to alpha, red, green and blue. */
    static void set(NativeImage image, int x, int y, int argb) {
        //? if >=1.21.4 {
        /*image.setPixel(x, y, argb);
        *///?} else
        image.setPixelRGBA(x, y, argb & 0xFF00FF00 | (argb & 0xFF) << 16 | argb >> 16 & 0xFF);
    }

    /** A pixel of an image, as {@link #set} takes it. */
    static int get(NativeImage image, int x, int y) {
        //? if >=1.21.4 {
        /*return image.getPixel(x, y);
        *///?} else {
        int abgr = image.getPixelRGBA(x, y);
        return abgr & 0xFF00FF00 | (abgr & 0xFF) << 16 | abgr >> 16 & 0xFF;
        //?}
    }

    /** Writes a tile where its left upper corner is given. */
    void write(NativeImage tile, int left, int top) {
        //? if >=26.4 {
        /*tile.writeToGpuTexture(RenderSystem.getDevice().createCommandEncoder(), texture, 0, 0, left, top);
        *///?} else if >=26.2 {
        /*RenderSystem.getDevice().createCommandEncoder().writeToTexture(texture, tile, 0, 0, left, top);
        *///?} else if >=1.21.11 {
        /*RenderSystem.getDevice().createCommandEncoder().writeToTexture(texture, tile, 0, 0, left, top,
            tile.getWidth(), tile.getHeight(), 0, 0);
        *///?} else {
        bind();
        tile.upload(0, left, top, 0, 0, tile.getWidth(), tile.getHeight(), false, false);
        //?}
    }
}
