package com.stardew.craft.client.interior;

import java.lang.reflect.Method;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.ViewArea;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.ChunkPos;

public final class CabinChunkRenderHooks {
    private static ViewArea remote;
    private static ChunkPos center;
    private static LevelRenderer renderer;
    private static SodiumHooks sodium;
    private static final java.util.Set<net.minecraft.client.renderer.chunk.ChunkRenderDispatcher.RenderChunk> ISOLATED =
            java.util.Collections.synchronizedSet(java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>()));

    private CabinChunkRenderHooks() {}

    static ViewArea remoteView(ClientLevel level, ViewArea main, LevelRenderer current, SectionPos start) {
        var local = ((com.stardew.craft.mixin.TownDoorViewAreaAccessor)main)
                .stardewcraft$getRenderSectionAt(start.origin());
        if (local != null && local.getOrigin().equals(start.origin())) return main;
        if (level.getChunkSource().getChunk(start.x(),start.z(),false)==null) return main;
        var chunk = new ChunkPos(start.x(),start.z());
        if (remote == null || renderer != current || !chunk.equals(center)) {
            release();
            remote = new ViewArea(current.getChunkRenderDispatcher(),level,
                    com.stardew.craft.interior.door.CabinDoorViews.RADIUS,current);
            remote.repositionCamera(chunk.getMiddleBlockX(),chunk.getMiddleBlockZ());
            java.util.Collections.addAll(ISOLATED,remote.chunks);
            center = chunk;
            renderer = current;
        }
        return remote;
    }

    public static boolean isolated(net.minecraft.client.renderer.chunk.ChunkRenderDispatcher.RenderChunk section) {
        return ISOLATED.contains(section);
    }

    public static void dirty(int x, int y, int z, boolean important) {
        if (remote == null || Math.abs(center.x-x)>com.stardew.craft.interior.door.CabinDoorViews.RADIUS || Math.abs(center.z-z)>com.stardew.craft.interior.door.CabinDoorViews.RADIUS) return;
        remote.setDirty(x,y,z,important);
    }

    static void release() {
        if (remote != null) {
            remote.releaseAllBuffers();
            for (var section : remote.chunks)
                ((com.stardew.craft.mixin.CabinRenderSectionAccessor)(Object)section)
                        .stardewcraft$releaseGlobalEntities(java.util.List.of());
        }
        remote = null;
        center = null;
        renderer = null;
    }

    /** Mirror Sodium's native cache hooks because the sparse path also accepts off-screen packets. */
    public static void status(ClientLevel level, ChunkPos chunk, boolean added) {
        if (!com.stardew.craft.mixin.StardewCraftMixinPlugin.supportsDoorHooks("TownDoorSodiumViewportMixin")) return;
        try {
            if (sodium == null) sodium = SodiumHooks.create();
            var tracker = sodium.tracker().invoke(null,level);
            (added ? sodium.add() : sodium.remove()).invoke(tracker,chunk.x,chunk.z,1);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Sodium chunk tracker unavailable",e);
        }
    }

    private record SodiumHooks(Method tracker, Method add, Method remove) {
        static SodiumHooks create() throws ReflectiveOperationException {
            var holder = Class.forName("me.jellysquid.mods.sodium.client.render.chunk.map.ChunkTrackerHolder");
            var getter = holder.getMethod("get",ClientLevel.class);
            var tracker = getter.getReturnType();
            return new SodiumHooks(getter,tracker.getMethod("onChunkStatusAdded",int.class,int.class,int.class),
                    tracker.getMethod("onChunkStatusRemoved",int.class,int.class,int.class));
        }
    }
}
