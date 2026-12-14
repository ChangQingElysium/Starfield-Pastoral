package com.stardew.craft.gingerisland;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The lantern painted onto the round table in IslandSouthEastCave_pirates. */
public final class PirateTableLantern extends Block {
    private static final BlockPos LANTERN = PirateCoveParty.TABLE.offset(1, 1, 1);
    private static final VoxelShape SHAPE = box(5, 0, 5, 11, 12, 11);

    public PirateTableLantern() {
        super(Properties.of().sound(SoundType.LANTERN).noOcclusion().lightLevel(state -> 12)
                .strength(-1, 3600000).noLootTable().pushReaction(PushReaction.BLOCK));
    }

    @Override
    public String getDescriptionId() {
        return ModBlocks.TABLE_LANTERN.get().getDescriptionId();
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    static void updateTable(ServerLevel level, boolean show) {
        updateTable(level, BlockPos.ZERO, show);
    }

    static void updateTable(ServerLevel level, BlockPos offset, boolean show) {
        var lantern = LANTERN.offset(offset);
        var existing = level.getBlockState(lantern);
        var lamp = ModBlocks.PIRATE_TABLE_LANTERN.get();
        if (!existing.isAir() && !existing.is(lamp)) return;
        if (show) {
            var support = level.getBlockState(lantern.below());
            show = support.is(GingerIslandBlocks.get("ginger_pirate_round_table"))
                    && support.getValue(MapDecorStaticBlock.FACING) == Direction.NORTH
                    && PirateCoveParty.TABLE.offset(offset).equals(((MapDecorStaticBlock) support.getBlock())
                            .findMainPos(level, lantern.below(), support));
        }
        if (show != existing.is(lamp)) {
            level.setBlockAndUpdate(lantern, show ? lamp.defaultBlockState() : Blocks.AIR.defaultBlockState());
        }
    }
}
