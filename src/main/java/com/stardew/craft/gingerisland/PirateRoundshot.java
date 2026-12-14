package com.stardew.craft.gingerisland;

import com.stardew.craft.block.shape.ModelVoxelShapeCache;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Loose iron balls painted onto the Buildings layer of the pirate gathering. */
public final class PirateRoundshot extends Block {
    public static final BooleanProperty PILE = BooleanProperty.create("pile");
    private static final String MODEL = "stardewcraft:block/ginger_island/pirate_roundshot_";
    private record Site(BlockPos pos, boolean pile) {}
    private static final List<Site> SITES = List.of(
            new Site(new BlockPos(241, 51, 1893), false), new Site(new BlockPos(248, 51, 1894), true),
            new Site(new BlockPos(249, 51, 1895), false), new Site(new BlockPos(257, 50, 1904), true),
            new Site(new BlockPos(255, 50, 1906), false));

    public PirateRoundshot() {
        super(Properties.of().sound(SoundType.METAL).noOcclusion().strength(-1, 3600000)
                .noLootTable().pushReaction(PushReaction.BLOCK));
        registerDefaultState(defaultBlockState().setValue(PILE, false));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PILE);
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return ModelVoxelShapeCache.requiredShape(MODEL + (state.getValue(PILE) ? "pile" : "pair"));
    }

    void updateRoom(ServerLevel level, boolean party) {
        updateRoom(level, BlockPos.ZERO, party);
    }

    void updateRoom(ServerLevel level, BlockPos offset, boolean party) {
        for (var site : SITES) {
            var pos = site.pos().offset(offset);
            if (!level.hasChunkAt(pos) || !level.isPositionEntityTicking(pos)) continue;
            var current = level.getBlockState(pos);
            if (!current.isAir() && !current.is(this)) continue;
            var floor = pos.below();
            boolean place = party && level.getBlockState(floor).isFaceSturdy(level, floor, Direction.UP);
            var next = place ? defaultBlockState().setValue(PILE, site.pile()) : Blocks.AIR.defaultBlockState();
            if (place ? current != next : current.is(this)) level.setBlockAndUpdate(pos, next);
        }
    }
}
