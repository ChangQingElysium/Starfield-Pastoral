package com.stardew.craft.block.decor;

import com.stardew.craft.StardewCraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.level.ChunkEvent;

@EventBusSubscriber(modid = StardewCraft.MODID)
public class WallBulletinNotesBlock extends MapDecorWallStaticBlock {
    private final boolean hadLowerHelpers;

    public WallBulletinNotesBlock(Properties properties, String model, boolean hadLowerHelpers) {
        super(properties, model);
        this.hadLowerHelpers = hadLowerHelpers;
    }

    @Override
    protected VoxelShape shapeForPart(Direction facing, CellOffset offset) {
        return clippedPartShape(facing, offset);
    }

    // The original Pierre interior and older player-built boards can be missing a lower corner.
    @SubscribeEvent
    public static void onChunkLoad(ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getChunk() instanceof LevelChunk chunk)) return;
        for (int i = 0; i < chunk.getSections().length; i++) {
            var section = chunk.getSections()[i];
            if (!section.maybeHas(WallBulletinNotesBlock::isRoot)) continue;
            var origin = chunk.getPos().getBlockAt(0, chunk.getMinBuildHeight() + i * 16, 0);
            for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
                var state = section.getBlockState(x, y, z);
                if (isRoot(state)) {
                    var pos = origin.offset(x, y, z);
                    // The tick container is attached after the chunk load event.
                    level.getServer().tell(new TickTask(level.getServer().getTickCount() + 1, () -> {
                        if (level.getChunkSource().getChunkNow(chunk.getPos().x, chunk.getPos().z) == chunk)
                            level.scheduleTick(pos, state.getBlock(), 1);
                    }));
                }
            }
        }
    }

    private static boolean isRoot(BlockState state) {
        return state.getBlock() instanceof WallBulletinNotesBlock && state.getValue(PART) == Part.MAIN;
    }

    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!isRoot(state)) return;
        if (!level.hasChunksAt(pos.offset(-2, -2, -2), pos.offset(2, 2, 2))) {
            level.scheduleTick(pos, this, 20);
            return;
        }
        var facing = state.getValue(FACING);
        for (var cell : placementPositions(pos, facing)) {
            if (level.isEmptyBlock(cell)) level.setBlock(cell, state.setValue(PART, Part.EXTENSION), UPDATE_CLIENTS);
        }
        if (!hadLowerHelpers) return;
        // The old notes frame extended 0.08 model units below its anchor. Remove only its unclaimed helpers.
        var side = facing.getClockWise();
        for (int dx = -1; dx <= 1; dx++) {
            var below = pos.below().relative(side, dx);
            var part = level.getBlockState(below);
            if (part.is(this) && part.getValue(PART) == Part.EXTENSION && part.getValue(FACING) == facing
                    && findMainPos(level, below, part) == null) level.removeBlock(below, false);
        }
    }
}
