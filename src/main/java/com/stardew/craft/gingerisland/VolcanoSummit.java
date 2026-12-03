package com.stardew.craft.gingerisland;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;

/** Caldera routes, progression, and entry points for both generations of the summit. */
final class VolcanoSummit {
    static final BlockPos NINTH_EXIT = new BlockPos(21,94,40);
    static final BlockPos SHORTCUT_EXIT = new BlockPos(11,92,37);
    static final BlockPos FORGE = new BlockPos(24,95,21);
    static final BlockPos CHEST = new BlockPos(25,95,28);
    // Expanded crater in the playable dimension. The former two stairs remain usable
    // for players who last saved in the earlier summit or return to their builds.
    static final BlockPos MAIN_STAIR = new BlockPos(21,94,60);
    static final BlockPos UPPER_MAIN_STAIR = MAIN_STAIR.above(4);
    static final BlockPos RIDGE_STAIR = new BlockPos(19,103,73);
    static final BlockPos WEST_STAIR = new BlockPos(0,92,56);
    static final BlockPos HIGH_FORGE = new BlockPos(26,95,22);
    static final BlockPos REWARD = new BlockPos(28,95,35);
    private static final net.minecraft.world.phys.AABB BASIN = new net.minecraft.world.phys.AABB(-48,84,-22,100,150,84);

    static BlockPos mainStair(ServerLevel level) {
        if (VolcanoPassages.hasRidgeLanding(level)) return RIDGE_STAIR;
        return VolcanoPassages.hasRaisedLanding(level) ? UPPER_MAIN_STAIR : MAIN_STAIR;
    }

    static boolean atExit(BlockPos feet, BlockPos bottom) {
        boolean upper = bottom.equals(UPPER_MAIN_STAIR) || bottom.equals(RIDGE_STAIR);
        // Include the recessed final tread while floor nine finishes preparing.
        // A player standing on the lip above it stays at the summit.
        return feet.getX() >= bottom.getX() && feet.getX() <= bottom.getX()+1
                && feet.getZ() >= bottom.getZ() && feet.getZ() <= bottom.getZ() + (upper ? 3 : 1)
                && feet.getY() >= bottom.getY() && feet.getY() <= bottom.getY() + (upper ? 1 : 2);
    }

    static net.minecraft.world.phys.AABB bounds(net.minecraft.world.level.Level level) {
        return level.dimension().equals(com.stardew.craft.core.ModDimensions.LEGACY_CALDERA) ? OLD_BASIN : BASIN;
    }

    private static final net.minecraft.world.phys.AABB OLD_BASIN = new net.minecraft.world.phys.AABB(0,85,0,48,320,48);

    static boolean contains(net.minecraft.world.level.Level level, BlockPos at) {
        if (level.dimension() == IslandInstanceSlots.DIMENSION) at = at.subtract(IslandInstanceSlots.summitOffset(at));
        return bounds(level).contains(net.minecraft.world.phys.Vec3.atCenterOf(at));
    }

    static void visit(ServerLevel level, BlockPos at) {
        VolcanoPassages.owner(level, at).ifPresent(id -> {
            var farm = FarmInstanceRegistry.get(level.getServer()).getFarmByInstanceId(id);
            if (farm == null) return;
            var recipients = new java.util.HashSet<>(farm.getMembers());
            recipients.add(farm.getOwnerUUID());
            int today = StardewTimeManager.get().getAbsoluteDay();
            for (var member : recipients) {
                var data = PlayerDataManager.getPlayerData(member);
                if (!data.hasMailFlag("reachedCaldera")) data.addMailFlagForTomorrow("reachedCaldera", today);
            }
        });
    }

    static boolean shortcutScheduled(ServerLevel level, BlockPos pos) {
        return VolcanoPassages.owner(level, pos)
                .map(id->FarmInstanceRegistry.get(level.getServer()).getFarmByInstanceId(id))
                .map(farm->PlayerDataManager.getPlayerData(farm.getOwnerUUID()))
                .map(data->data.hasMailFlag("volcanoShortcutUnlocked") || data.hasMailFlagForTomorrow("volcanoShortcutUnlocked"))
                .orElse(false);
    }

    static boolean shortcutDue(ServerLevel level, BlockPos at) {
        return VolcanoPassages.owner(level, at)
                .map(id -> FarmInstanceRegistry.get(level.getServer()).getFarmByInstanceId(id))
                .map(farm -> PlayerDataManager.getPlayerData(farm.getOwnerUUID()))
                .map(data -> data.hasMailFlag("reachedCaldera")
                        || data.isQueuedMailFlagDue("reachedCaldera", StardewTimeManager.get().getAbsoluteDay()))
                .orElse(false);
    }

    /** Revert only a complete, untouched copy of the old fixtures on the builder's exterior mountain. */
    static boolean retireExteriorFixtures(ServerLevel level) {
        var forgePos = new BlockPos(175,94,1783);
        var chestPos = new BlockPos(176,94,1788);
        var steps = java.util.List.of(new BlockPos(169,93,1792),new BlockPos(174,93,1793));
        if (!level.hasChunkAt(forgePos.west(5).north()) || !level.hasChunkAt(chestPos)
                || !level.hasChunkAt(steps.get(0)) || !level.hasChunkAt(steps.get(1))) return false;
        var forge = (MapDecorStaticBlock) GingerIslandBlocks.get("ginger_caldera_forge");
        var main = forge.defaultBlockState().setValue(MapDecorStaticBlock.FACING, Direction.SOUTH);
        var extension = main.setValue(MapDecorStaticBlock.PART, MapDecorStaticBlock.Part.EXTENSION);
        for (var pos : forge.placementPositions(forgePos, Direction.SOUTH)) {
            if (level.getBlockState(pos) != (pos.equals(forgePos) ? main : extension)
                    || level.getBlockEntity(pos) != null) return true;
        }
        var treasure = ModBlocks.VOLCANO_TREASURE.get().defaultBlockState()
                .setValue(VolcanoTreasureBlock.RARE,true).setValue(VolcanoTreasureBlock.SUMMIT,true);
        if (level.getBlockState(chestPos) != treasure || !(level.getBlockEntity(chestPos) instanceof VolcanoTreasureBlock.Treasure chest)) return true;
        var contents = chest.saveWithoutMetadata(level.registryAccess());
        if (contents.getBoolean("Prepared") || !contents.getList("Items",10).isEmpty()
                || !java.util.Set.of("Prepared","Items").containsAll(contents.getAllKeys())) return true;
        var threshold = ModBlocks.VOLCANO_RETURN_GATE.get().defaultBlockState().setValue(VolcanoGatePartBlock.PART,5);
        var deck = GingerIslandBlocks.get("ginger_volcano_bridge_deck").defaultBlockState();
        for (var pos : steps) {
            if (level.getBlockState(pos) != threshold || level.getBlockState(pos.north()) != deck
                    || level.getBlockEntity(pos) != null || level.getBlockEntity(pos.north()) != null) return true;
        }
        // Removing MAIN also removes its checked extension cells, without producing a furnishing drop.
        level.removeBlock(forgePos,false);
        level.removeBlock(chestPos,false);
        var original = GingerIslandBlocks.get("ginger_north_cliff_block").defaultBlockState();
        for (var pos : steps) {
            level.setBlockAndUpdate(pos,original);
            level.setBlockAndUpdate(pos.north(),original);
        }
        return true;
    }

    static boolean enter(net.minecraft.server.level.ServerPlayer player, BlockPos stair) {
        var host = player.serverLevel();
        boolean instanced = host.dimension() == IslandInstanceSlots.DIMENSION;
        var offset = instanced ? IslandInstanceSlots.summitOffset(player.blockPosition()) : BlockPos.ZERO;
        var summit = instanced ? host : host.getServer().getLevel(com.stardew.craft.core.ModDimensions.GINGER_CALDERA);
        if (summit == null) return false;
        if (!instanced) VolcanoPassages.prepareHighSummit(summit);
        if (stair.equals(MAIN_STAIR)) stair = instanced ? RIDGE_STAIR : mainStair(summit);
        var arrival = stair.offset(offset).north(2).above(3);
        // Make the personal chest available before the first visitor receives its chunk.
        var chest = REWARD.offset(offset);
        summit.getChunkAt(chest).getBlockEntity(chest,net.minecraft.world.level.chunk.LevelChunk.EntityCreationType.IMMEDIATE);
        float pitch = stair.equals(RIDGE_STAIR) ? 10 : stair.equals(UPPER_MAIN_STAIR) ? 7 : 0;
        // Accept either a full landing or a recessed top tread.
        if (!VolcanoPassages.land(player, summit, arrival, Direction.NORTH, pitch)
                && !VolcanoPassages.land(player, summit, arrival.below(), Direction.NORTH, pitch)) return false;
        if (!instanced) player.getPersistentData().putBoolean("CalderaReturnToOverworld", host.dimension().equals(net.minecraft.world.level.Level.OVERWORLD));
        return true;
    }

    static ServerLevel returnLevel(net.minecraft.server.level.ServerPlayer player) {
        if (player.level().dimension() == IslandInstanceSlots.DIMENSION) return player.serverLevel();
        return player.server.getLevel(player.getPersistentData().getBoolean("CalderaReturnToOverworld")
                ? net.minecraft.world.level.Level.OVERWORLD : com.stardew.craft.core.ModDimensions.STARDEW_VALLEY);
    }
    private VolcanoSummit() {}
}
