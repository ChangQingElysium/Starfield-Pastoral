package com.stardew.craft.sewer;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.ManholeBlock;
import com.stardew.craft.blockentity.PortalTriggerBlockEntity;
import net.minecraft.core.Direction;
import net.minecraft.server.TickTask;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FaceAttachedHorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.level.ChunkEvent;
import com.stardew.craft.interior.InteriorSubspaceManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import javax.annotation.Nonnull;

@EventBusSubscriber(modid = StardewCraft.MODID)
@SuppressWarnings("null")
public class SewerAccessManager extends SavedData {
    private static final String DATA_NAME = "stardew_sewer_access";
    private static final String TAG_SEWER = "sdv_portal_marker:sewer_access";
    private static final int CURRENT_VERSION = 3;

    public static final String TOWN_ENTRY_TARGET = "sewer_enter";
    public static final String TOWN_EXIT_TARGET = "sewer_exit";
    public static final String FOREST_ENTRY_TARGET = "sewer_forest_enter";
    public static final String FOREST_EXIT_TARGET = "sewer_forest_exit";

    public static final BlockPos TOWN_COVER = new BlockPos(14, 64, 49);

    private static final int FOREST_TRIGGER_X_MIN = -102;
    private static final int FOREST_TRIGGER_X_MAX = -100;
    private static final int FOREST_TRIGGER_Y = 62;
    private static final int FOREST_TRIGGER_Z = 132;

    public static final BlockPos TOWN_INSIDE_LANDING = new BlockPos(14, 51, 50);
    public static final BlockPos TOWN_OUTSIDE_LANDING = new BlockPos(14, 64, 50);
    // The forest tunnel runs south along the west bank. Land on the dry ledge beside its channel.
    public static final BlockPos FOREST_INSIDE_LANDING = new BlockPos(1, 51, 76);
    public static final BlockPos FOREST_OUTSIDE_LANDING = new BlockPos(-100, 62, 133);

    private int placedVersion = 0;

    public SewerAccessManager() {
    }

    public static SewerAccessManager get(ServerLevel level) {
        ServerLevel overworld = level.getServer().getLevel(net.minecraft.world.level.Level.OVERWORLD);
        if (overworld == null) return new SewerAccessManager();
        return overworld.getDataStorage().computeIfAbsent(com.stardew.craft.port.PortSavedData.loader(factory()), com.stardew.craft.port.PortSavedData.constructor(factory()), DATA_NAME);
    }

    public void resetForMigration() {
        placedVersion = 0;
        setDirty();
    }

    public void ensurePlaced(ServerLevel stardewLevel) {
        if (!ModDimensions.STARDEW_VALLEY.equals(stardewLevel.dimension())) return;
        if (stardewLevel.hasChunkAt(TOWN_COVER)) installTownCover(stardewLevel);
        if (placedVersion >= CURRENT_VERSION) return;

        StardewCraft.LOGGER.info("[SEWER] Placing sewer access triggers (oldVersion={}, newVersion={})",
                placedVersion, CURRENT_VERSION);

        placeTrigger(stardewLevel,
                FOREST_TRIGGER_X_MIN, FOREST_TRIGGER_Y, FOREST_TRIGGER_Z,
                FOREST_TRIGGER_X_MAX, FOREST_TRIGGER_Y, FOREST_TRIGGER_Z,
                FOREST_ENTRY_TARGET);
        placeTrigger(stardewLevel, 14, 51, 49, 14, 52, 49, TOWN_EXIT_TARGET);
        placeTrigger(stardewLevel, -1, 51, 78, 1, 52, 78, FOREST_EXIT_TARGET);

        placedVersion = CURRENT_VERSION;
        setDirty();
        StardewCraft.LOGGER.info("[SEWER] Sewer access setup complete.");
    }

    @SubscribeEvent
    public static void townChunkLoaded(ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !ModDimensions.STARDEW_VALLEY.equals(level.dimension())
                || !event.getChunk().getPos().equals(new ChunkPos(TOWN_COVER))) return;
        level.getServer().tell(new TickTask(level.getServer().getTickCount() + 1, () -> {
            if (level.hasChunkAt(TOWN_COVER)) installTownCover(level);
        }));
    }

    private static void installTownCover(ServerLevel level) {
        var block = ModBlocks.MANHOLE.get();
        var main = block.defaultBlockState();
        var before = level.getBlockState(TOWN_COVER);
        boolean oldTrigger = level.getBlockEntity(TOWN_COVER) instanceof PortalTriggerBlockEntity marker
                && TOWN_ENTRY_TARGET.equals(marker.getTargetId());
        if (!before.equals(main) && !oldTrigger
                && !(before.isAir() && legacyButton(level,TOWN_COVER.north()) && legacyButton(level,TOWN_COVER.south()))) return;

        // The shipped town has a 3x3 stone pad with blackstone floor buttons on its north and south edges.
        // Check the whole footprint before writing so an edited legacy entrance remains usable as it was.
        boolean wholeCoverFits = true;
        for (int cell = 0; cell < ManholeBlock.CELL_COUNT; cell++) {
            var offset = ManholeBlock.offset(cell, Direction.NORTH);
            var pos = TOWN_COVER.offset(offset);
            var state = level.getBlockState(pos);
            if (!level.getBlockState(pos.below()).is(Blocks.STONE)) {
                wholeCoverFits = false;
                break;
            }
            if (state.isAir() || state.equals(block.displayStateAt(main, offset)) || cell == 0 && oldTrigger) continue;
            if (offset.getX() == 0 && Math.abs(offset.getZ()) == 1 && legacyButton(level,pos)) continue;
            wholeCoverFits = false;
            break;
        }
        if (!wholeCoverFits) {
            if (before.isAir() && level.getBlockState(TOWN_COVER.below()).is(Blocks.STONE)) {
                level.setBlock(TOWN_COVER, ModBlocks.PORTAL_TRIGGER.get().defaultBlockState(), Block.UPDATE_CLIENTS);
                if (level.getBlockEntity(TOWN_COVER) instanceof PortalTriggerBlockEntity portal)
                    portal.configure(TOWN_ENTRY_TARGET, TAG_SEWER);
            }
            return;
        }
        for (int cell = 0; cell < ManholeBlock.CELL_COUNT; cell++) {
            var offset = ManholeBlock.offset(cell, Direction.NORTH);
            var pos = TOWN_COVER.offset(offset);
            var next = block.displayStateAt(main, offset);
            if (!level.getBlockState(pos).equals(next)) level.setBlock(pos, next, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
    }

    private static boolean legacyButton(ServerLevel level, BlockPos pos) {
        var state = level.getBlockState(pos);
        return state.is(Blocks.POLISHED_BLACKSTONE_BUTTON)
                && state.getValue(FaceAttachedHorizontalDirectionalBlock.FACE) == AttachFace.FLOOR
                && state.getValue(FaceAttachedHorizontalDirectionalBlock.FACING) == Direction.NORTH;
    }

    private void placeTrigger(ServerLevel level,
                              int minX, int minY, int minZ,
                              int maxX, int maxY, int maxZ,
                              String targetId) {
        int lx = Math.min(minX, maxX);
        int ly = Math.min(minY, maxY);
        int lz = Math.min(minZ, maxZ);
        int hx = Math.max(minX, maxX);
        int hy = Math.max(minY, maxY);
        int hz = Math.max(minZ, maxZ);
        int xBlocks = hx - lx + 1;
        int yBlocks = hy - ly + 1;
        int zBlocks = hz - lz + 1;
        InteriorSubspaceManager.placePortalTriggerArea(
                level, new BlockPos(lx, ly, lz),
                yBlocks, xBlocks, zBlocks,
                TAG_SEWER, "sdv_portal_target:" + targetId);
    }

    @Override
    @Nonnull
    public CompoundTag save(@Nonnull CompoundTag tag) { net.minecraft.core.HolderLookup.Provider registries = com.stardew.craft.port.PortRegistries.lookup();
        tag.putInt("PlacedVersion", placedVersion);
        return tag;
    }

    private static SewerAccessManager load(CompoundTag tag, HolderLookup.Provider provider) {
        SewerAccessManager manager = new SewerAccessManager();
        if (tag.contains("PlacedVersion")) {
            manager.placedVersion = tag.getInt("PlacedVersion");
        }
        return manager;
    }

    public static com.stardew.craft.port.PortSavedData.Factory<SewerAccessManager> factory() {
        return new com.stardew.craft.port.PortSavedData.Factory<>(SewerAccessManager::new, SewerAccessManager::load);
    }
}
