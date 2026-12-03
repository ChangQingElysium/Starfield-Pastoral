package com.stardew.craft.gingerisland;

import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.core.ModDimensions;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.LevelTickEvent;
import com.stardew.craft.mining.GoldenWalnutData;
import java.util.LinkedHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** West beach wreck, entered through the break in the landward hull. */
@EventBusSubscriber(modid = "stardewcraft")
public final class CaptainRoom {
    static final String SOURCE = "Bush_CaptainRoom_2_4";
    static final BlockPos BUSH = new BlockPos(119, 60, 1932);
    private static final BlockPos ORIGIN = new BlockPos(110, 47, 1920);
    private static final BlockPos UNDERGROUND_BUSH = BUSH.below(12);
    private static final BlockPos WINDOW_LIGHT = new BlockPos(119, 50, 1933);
    private static final ResourceLocation MARKER = id("captain_room");
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    private static ResourceLocation id(String path) {
        return new ResourceLocation("stardewcraft", path);
    }

    static boolean indoors(BlockPos pos) {
        return pos.getX() >= 118 && pos.getX() <= 120 && pos.getY() >= 60 && pos.getY() <= 61
                && pos.getZ() >= 1932 && pos.getZ() <= 1934;
    }

    @SubscribeEvent
    public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != ModDimensions.STARDEW_VALLEY
                || level.getGameTime() % 20 != 0 || !level.hasNearbyAlivePlayer(119, 60, 1932, 48)) return;
        var marker = level.getServer().getCommandStorage().get(MARKER);
        if (!marker.getBoolean("fitted") && !marker.getBoolean("builderHull")) return;
        // A member who logged out in the retired room can return even after the first visitor migrated it.
        for (var player : level.players()) {
            var pos = player.blockPosition();
            if (pos.getY() < 48 || pos.getY() > 51 || pos.getX() < 116 || pos.getX() > 120
                    || pos.getZ() < 1930 || pos.getZ() > 1935) continue;
            if (marker.getBoolean("authoredCabin") && level.noCollision(player,player.getBoundingBox())) continue;
            var landing = BUSH.west().south();
            if (level.getBlockState(landing.below()).isFaceSturdy(level, landing.below(), Direction.UP)
                    && level.noCollision(player, player.getBoundingBox().move(net.minecraft.world.phys.Vec3.atBottomCenterOf(landing).subtract(player.position()))))
                player.teleportTo(landing.getX()+.5, landing.getY(), landing.getZ()+.5);
        }
        if (!marker.getBoolean("authoredCabin")) fit(level);
    }

    private static BlockState builderHull(BlockPos pos, BlockState authored) {
        if (pos.equals(BUSH) || pos.getX() == 118 && pos.getZ() == 1931 && (pos.getY() == 60 || pos.getY() == 61))
            return Blocks.AIR.defaultBlockState();
        if (pos.getY() == 59 && pos.getX() >= 118 && pos.getX() <= 119 && pos.getZ() >= 1928 && pos.getZ() <= 1930)
            return Blocks.STRIPPED_JUNGLE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z);
        return authored;
    }

    static boolean fit(ServerLevel level) {
        var storage = level.getServer().getCommandStorage();
        var marker = storage.get(MARKER);
        if (marker.getBoolean("authoredCabin") || !marker.getBoolean("builderHull") && !marker.getBoolean("fitted")) return true;
        if (!level.hasChunksAt(ORIGIN, new BlockPos(137, 68, 1941))) return false;
        var before = level.getStructureManager().get(id("ginger_island/captain_before"));
        var after = level.getStructureManager().get(id("ginger_island/captain_fitted"));
        if (before.isEmpty() || after.isEmpty()) return false;
        var original = ResortRestoration.states(level, before.get());
        var fitted = ResortRestoration.states(level, after.get());
        if (original.isEmpty() || !original.keySet().equals(fitted.keySet())) return false;
        var occupants = level.getEntities((net.minecraft.world.entity.Entity)null,
                new AABB(114,47,1926,139,69,1942), e -> e.isAlive() && !e.isSpectator());
        var ripe = GingerIslandBlocks.get("ginger_golden_walnut_bush_rework");
        var oldBush = level.getBlockState(UNDERGROUND_BUSH);
        boolean harvested = oldBush.is(ripe) && oldBush.getValue(GingerIslandStateDecorBlock.VARIANT) == 1;
        var host = IslandParrotWorks.WEST.farm(level);
        if (host.isEmpty()) return false;
        var ledger = GoldenWalnutData.get(level.getServer(), host.get().getInstanceId());
        var changes = new LinkedHashMap<BlockPos,BlockState>();
        for (var entry : fitted.entrySet()) {
            var pos = ORIGIN.offset(entry.getKey());
            var originalState = original.get(entry.getKey());
            var actual = level.getBlockState(pos);
            var fittedState = entry.getValue();
            var lastState = pos.getY() >= 57 && marker.getBoolean("builderHull")
                    ? builderHull(pos, originalState) : fittedState;
            if (originalState == lastState && originalState == fittedState) continue;
            if (actual == originalState || actual != lastState && actual != fittedState
                    && !(pos.equals(UNDERGROUND_BUSH) && actual.is(ripe))
                    && !(pos.equals(WINDOW_LIGHT) && actual.is(Blocks.LIGHT))
                    && !(fittedState.hasProperty(GingerIslandStateDecorBlock.NIGHT)
                        && actual.is(fittedState.getBlock())
                        && actual.setValue(GingerIslandStateDecorBlock.NIGHT, fittedState.getValue(GingerIslandStateDecorBlock.NIGHT)) == fittedState)) continue;
            if (level.getBlockEntity(pos) != null) continue;
            if (!originalState.getCollisionShape(level,pos).isEmpty()
                    && occupants.stream().anyMatch(e -> e.getBoundingBox().intersects(new AABB(pos)))) return false;
            changes.put(pos, originalState);
        }
        if (harvested) ledger.markCollectedNut(SOURCE);
        var surface = changes.getOrDefault(BUSH,level.getBlockState(BUSH));
        if (ledger.isCollected(SOURCE) && surface.is(ripe))
            changes.put(BUSH,surface.setValue(GingerIslandStateDecorBlock.VARIANT,1));
        MapDecorStaticBlock.runWithDropsSuppressed(() -> changes.forEach((pos,state) ->
                MapDecorStaticBlock.replaceStructureCell(level,pos,state,FLAGS)));
        var complete = marker.copy();
        complete.putBoolean("authoredCabin", true);
        storage.set(MARKER, complete);
        return true;
    }

    private CaptainRoom() {}
}
