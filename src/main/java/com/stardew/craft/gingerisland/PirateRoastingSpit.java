package com.stardew.craft.gingerisland;

import com.stardew.craft.block.decor.MapDecorStaticBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import com.stardew.craft.weather.ModParticles;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Party-only spit at the edge of the purple rug in IslandSouthEastCave_pirates. */
public final class PirateRoastingSpit extends MapDecorStaticBlock {
    private static final BlockPos WEST = new BlockPos(258, 51, 1891);
    private static final BlockPos EAST = WEST.east();
    private static final VoxelShape SHAPE = Shapes.or(
            box(4, 0, 1, 28, 3, 15), box(2, 0, 6.5, 4, 16, 10), box(28, 0, 6.5, 30, 16, 10),
            box(1, 12.5, 7.5, 31, 13.5, 8.5), box(6, 9, 4, 25, 16, 12));

    public PirateRoastingSpit() {
        super(Properties.of().noOcclusion().sound(SoundType.STONE).strength(-1, 3600000)
                        .lightLevel(state -> 12).noLootTable().pushReaction(PushReaction.BLOCK),
                "stardewcraft:block/ginger_island/pirate_roasting_spit");
    }

    @Override protected VoxelShape canonicalShape() { return SHAPE; }
    @Override public String getDescriptionId() { return Blocks.CAMPFIRE.getDescriptionId(); }

    void updateRoom(ServerLevel level, boolean party) {
        if (!level.isPositionEntityTicking(WEST) || !level.isPositionEntityTicking(EAST)) return;
        var root = level.getBlockState(WEST);
        var end = level.getBlockState(EAST);
        if (!party || !supported(level, WEST) || !supported(level, EAST)) {
            if (root.is(this)) level.removeBlock(WEST, false);
            if (level.getBlockState(EAST).is(this)) level.removeBlock(EAST, false);
            return;
        }
        var main = defaultBlockState();
        var extension = main.setValue(PART, Part.EXTENSION);
        if ((!root.isAir() && !root.equals(main)) || (!end.isAir() && !end.equals(extension))) return;
        if (root.isAir() && !level.setBlockAndUpdate(WEST, main)) return;
        if (!end.equals(extension) && !placeExtensions(level, WEST, main)) {
            level.removeBlock(WEST, false);
            return;
        }
        level.sendParticles(ModParticles.COVE_SMOKE_PUFF.get(), WEST.getX() + 1, WEST.getY() + .46,
                WEST.getZ() + .73, 1, 0, 0, 0, 0);
    }

    private static boolean supported(ServerLevel level, BlockPos foot) {
        var below = foot.below();
        return level.getBlockState(below).isFaceSturdy(level, below, Direction.UP);
    }
}
