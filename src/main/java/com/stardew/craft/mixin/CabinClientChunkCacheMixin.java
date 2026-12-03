package com.stardew.craft.mixin;

import com.stardew.craft.core.ModDimensions;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import net.minecraft.client.multiplayer.ClientChunkCache;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundLevelChunkPacketData;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.level.ChunkEvent;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** This dimension can have several disjoint server watches; a camera-centred ring aliases them. */
@Mixin(ClientChunkCache.class)
abstract class CabinClientChunkCacheMixin {
    @Shadow @Final private ClientLevel level;
    @Shadow @Final private LevelChunk emptyChunk;
    @Unique private final Map<Long,LevelChunk> stardewcraft$watched = new ConcurrentHashMap<>();

    @Inject(method = "getChunk(IILnet/minecraft/world/level/chunk/ChunkStatus;Z)Lnet/minecraft/world/level/chunk/LevelChunk;",
            at = @At("HEAD"), cancellable = true)
    private void stardewcraft$findWatched(int x, int z, ChunkStatus status, boolean required, CallbackInfoReturnable<LevelChunk> cir) {
        if (level.dimension()!=ModDimensions.STARDEW_VALLEY) return;
        var chunk = stardewcraft$watched.get(ChunkPos.asLong(x,z));
        cir.setReturnValue(chunk==null && required ? emptyChunk : chunk);
    }

    @Inject(method = "replaceWithPacketData", at = @At("HEAD"), cancellable = true)
    private void stardewcraft$receiveWatched(int x, int z, FriendlyByteBuf buffer, CompoundTag heightmaps,
            Consumer<ClientboundLevelChunkPacketData.BlockEntityTagOutput> blockEntities, CallbackInfoReturnable<LevelChunk> cir) {
        if (level.dimension()!=ModDimensions.STARDEW_VALLEY) return;
        var pos = new ChunkPos(x,z);
        var chunk = stardewcraft$watched.get(pos.toLong());
        if (chunk==null) {
            chunk = new LevelChunk(level,pos);
            chunk.replaceWithPacketData(buffer,heightmaps,blockEntities);
            stardewcraft$watched.put(pos.toLong(),chunk);
        } else {
            chunk.replaceWithPacketData(buffer,heightmaps,blockEntities);
        }
        level.onChunkLoaded(pos);
        com.stardew.craft.client.interior.CabinChunkRenderHooks.status(level,pos,true);
        MinecraftForge.EVENT_BUS.post(new ChunkEvent.Load(chunk,false));
        cir.setReturnValue(chunk);
    }

    @Inject(method = "replaceBiomes", at = @At("HEAD"), cancellable = true)
    private void stardewcraft$receiveWatchedBiomes(int x, int z, FriendlyByteBuf buffer, CallbackInfo ci) {
        if (level.dimension()!=ModDimensions.STARDEW_VALLEY) return;
        var chunk = stardewcraft$watched.get(ChunkPos.asLong(x,z));
        if (chunk!=null) chunk.replaceBiomes(buffer);
        ci.cancel();
    }

    @Inject(method = "drop", at = @At("HEAD"), cancellable = true)
    private void stardewcraft$dropWatched(int x, int z, CallbackInfo ci) {
        if (level.dimension()!=ModDimensions.STARDEW_VALLEY) return;
        var pos = new ChunkPos(x, z);
        var chunk = stardewcraft$watched.get(pos.toLong());
        if (chunk!=null) {
            MinecraftForge.EVENT_BUS.post(new ChunkEvent.Unload(chunk));
            stardewcraft$watched.remove(pos.toLong());
            level.unload(chunk);
            com.stardew.craft.client.interior.CabinChunkRenderHooks.status(level,pos,false);
        }
        ci.cancel();
    }

    @Inject(method = "getLoadedChunksCount", at = @At("HEAD"), cancellable = true)
    private void stardewcraft$countWatched(CallbackInfoReturnable<Integer> cir) {
        if (level.dimension()==ModDimensions.STARDEW_VALLEY) cir.setReturnValue(stardewcraft$watched.size());
    }
}
