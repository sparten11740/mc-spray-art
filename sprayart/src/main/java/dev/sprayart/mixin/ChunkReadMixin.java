package dev.sprayart.mixin;

import dev.sprayart.mc.OtherLoaders;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
//? if >=1.21.4 {
/*import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.chunk.PalettedContainerFactory;
import net.minecraft.world.level.chunk.storage.SerializableChunkData;
*///?} else {
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.storage.ChunkSerializer;
//?}
//? if >=1.21 <1.21.4
import net.minecraft.world.level.chunk.storage.RegionStorageInfo;

//? if >=1.21.4 {
/*/^* Comes before the loader itself reads what mods saved with a chunk, as no loader tells of it that early. ^/
@Mixin(SerializableChunkData.class)
*///?} else {
/** Comes before the loader itself reads what mods saved with a chunk, as no loader tells of it that early. */
@Mixin(ChunkSerializer.class)
//?}
abstract class ChunkReadMixin {
    //? if >=1.21.4 {
    /*@Inject(method = "parse", at = @At("HEAD"))
    private static void sprayart$reading(LevelHeightAccessor level, PalettedContainerFactory containers,
        CompoundTag chunk, CallbackInfoReturnable<SerializableChunkData> result) {
        OtherLoaders.adopt(chunk);
    }
    *///?} else if >=1.21 {
    @Inject(method = "read", at = @At("HEAD"))
    private static void sprayart$reading(ServerLevel level, PoiManager points, RegionStorageInfo info, ChunkPos pos,
        CompoundTag chunk, CallbackInfoReturnable<ProtoChunk> result) {
        OtherLoaders.adopt(chunk);
    }
    //?} else {
    /*@Inject(method = "read", at = @At("HEAD"))
    private static void sprayart$reading(ServerLevel level, PoiManager points, ChunkPos pos, CompoundTag chunk,
        CallbackInfoReturnable<ProtoChunk> result) {
        OtherLoaders.adopt(chunk);
    }
    *///?}
}
