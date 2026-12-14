package com.stardew.craft.gingerisland;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Temporary party rigging between two solid supports. Each segment is a baked chunk model. */
public final class PirateWallGlow extends Block {
    private static final List<BlockPos> OLD_WALL_MOUNTS = List.of(
            new BlockPos(243, 53, 1891),
            new BlockPos(245, 54, 1891),
            new BlockPos(248, 54, 1892),
            new BlockPos(250, 54, 1892),
            new BlockPos(251, 54, 1894),
            new BlockPos(253, 53, 1893),
            new BlockPos(255, 54, 1894),
            new BlockPos(257, 53, 1893),
            new BlockPos(258, 53, 1889),
            new BlockPos(260, 53, 1889),
            new BlockPos(262, 54, 1889),
            new BlockPos(264, 54, 1890),
            new BlockPos(265, 54, 1890),
            new BlockPos(267, 53, 1889),
            new BlockPos(268, 53, 1891));
    public static final IntegerProperty SECTION = IntegerProperty.create("section", 0, 14);

    public PirateWallGlow() {
        super(Properties.of().noCollission().noOcclusion().replaceable().strength(-1, 3600000)
                .noLootTable().lightLevel(s -> switch (s.getValue(SECTION)) {
                    case 1, 6, 11, 12, 13 -> 0; // bare cord
                    default -> 13;
                }).pushReaction(PushReaction.BLOCK));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SECTION);
    }

    @Override public String getDescriptionId() { return Blocks.LIGHT.getDescriptionId(); }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    private record Strand(BlockPos first, Direction along, int firstSection, int length) {
        BlockPos at(int index) { return first.relative(along, index); }

        boolean supported(ServerLevel level, int index, Direction face) {
            BlockPos pos = at(index);
            return level.getBlockState(pos).isFaceSturdy(level, pos, face);
        }
    }

    private static final List<Strand> STRANDS = List.of(
            new Strand(new BlockPos(244, 54, 1891), Direction.SOUTH, 0, 4),
            new Strand(new BlockPos(261, 54, 1890), Direction.SOUTH, 4, 6),
            new Strand(new BlockPos(251, 52, 1898), Direction.EAST, 10, 5));

    void updateRoom(ServerLevel level, boolean party) {
        updateRoom(level, BlockPos.ZERO, party);
    }

    void updateRoom(ServerLevel level, BlockPos offset, boolean party) {
        for (BlockPos authored : OLD_WALL_MOUNTS) {
            var old = authored.offset(offset);
            if (level.hasChunkAt(old) && level.isPositionEntityTicking(old) && level.getBlockState(old).is(this)) level.removeBlock(old, false);
        }
        for (Strand authored : STRANDS) {
            var strand = new Strand(authored.first().offset(offset), authored.along(), authored.firstSection(), authored.length());
            if (!level.hasChunkAt(strand.at(-1)) || !level.hasChunkAt(strand.at(strand.length))) continue;
            if (!level.isPositionEntityTicking(strand.at(-1)) || !level.isPositionEntityTicking(strand.at(strand.length))) continue;
            boolean hang = party && strand.supported(level, -1, strand.along)
                    && strand.supported(level, strand.length, strand.along.getOpposite());
            for (int i = 0; hang && i < strand.length; i++) {
                var state = level.getBlockState(strand.at(i));
                hang = state.isAir() || state.is(this);
            }
            for (int i = 0; i < strand.length; i++) {
                BlockPos pos = strand.at(i);
                var state = level.getBlockState(pos);
                if (hang) {
                    var next = defaultBlockState().setValue(SECTION, strand.firstSection + i);
                    if (state != next) level.setBlockAndUpdate(pos, next);
                } else if (state.is(this)) {
                    level.removeBlock(pos, false);
                }
            }
        }
    }
}
