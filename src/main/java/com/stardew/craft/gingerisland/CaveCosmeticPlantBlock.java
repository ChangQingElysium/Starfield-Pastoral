package com.stardew.craft.gingerisland;

import com.mojang.serialization.MapCodec;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.core.ModMiningDimensions;
import com.stardew.craft.mining.DangerousMines;
import com.stardew.craft.mining.MineFloorAddress;
import com.stardew.craft.mining.OrdinaryMineLayout;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.util.StardewDeterministicRandom;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Cuttable CosmeticPlant terrain features from volcano fungus rooms and prehistoric mine floors. */
public final class CaveCosmeticPlantBlock extends Block {
    public static final MapCodec<CaveCosmeticPlantBlock> CODEC = simpleCodec(CaveCosmeticPlantBlock::new);
    public static final IntegerProperty VARIANT = IntegerProperty.create("variant", 0, 2);
    private static final VoxelShape[] OUTLINES = {box(2,0,3,14,13,13), box(2,0,3,14,20,13), box(2,0,3,14,15,13)};
    private static final VoxelShape[] SIDE_OUTLINES = {box(3,0,2,13,13,14), box(3,0,2,13,20,14), box(3,0,2,13,15,14)};

    private static final VoxelShape[] HERB_OUTLINES = {
            box(3,0,3,16,19,13), box(2,0,5,13,16,14), box(2,0,3,14,22,14)
    };
    private static final VoxelShape[][] HERB_FACING = new VoxelShape[4][3];
    static {
        for (int i = 0; i < HERB_OUTLINES.length; i++) {
            var bounds = HERB_OUTLINES[i].bounds();
            for (Direction face : java.util.List.of(Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST)) {
                HERB_FACING[face.get2DDataValue()][i] = net.minecraft.world.phys.shapes.Shapes.create(bounds);
                // Horizontal enumeration runs north, east, south, west.
                bounds = new net.minecraft.world.phys.AABB(1-bounds.maxZ, 0, bounds.minX,
                        1-bounds.minZ, bounds.maxY, bounds.maxX);
            }
        }
    }

    public CaveCosmeticPlantBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(VARIANT,0).setValue(BlockStateProperties.HORIZONTAL_FACING,Direction.NORTH));
    }

    @Override public MapCodec<CaveCosmeticPlantBlock> codec() { return CODEC; }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder) {
        builder.add(VARIANT, BlockStateProperties.HORIZONTAL_FACING);
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (state.is(ModBlocks.PREHISTORIC_PLANT.get()))
            return HERB_FACING[state.getValue(BlockStateProperties.HORIZONTAL_FACING).get2DDataValue()][state.getValue(VARIANT)];
        var outlines = state.getValue(BlockStateProperties.HORIZONTAL_FACING).getAxis() == Direction.Axis.X ? SIDE_OUTLINES : OUTLINES;
        return outlines[state.getValue(VARIANT)];
    }

    public static boolean cut(ServerLevel level, BlockPos pos, ServerPlayer player) {
        var state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof CaveCosmeticPlantBlock)) return false;
        BlockPos tile;
        int floor;
        if (state.is(ModBlocks.PREHISTORIC_PLANT.get())) {
            if (level.dimension() != ModMiningDimensions.STARDEW_MINING) return false;
            var room = MineFloorAddress.at(pos);
            if (player != null && !DangerousMines.canUseRoom(player,room)) return false;
            var layout = OrdinaryMineLayout.load(level,room);
            tile = pos.subtract(layout.position(room,0,0));
            floor = room.number();
        } else {
            var room = VolcanoFloorRooms.at(pos);
            tile = room == null ? pos : pos.subtract(room.origin());
            floor = VolcanoPassages.floorAt(level,pos);
        }
        if (!level.destroyBlock(pos,false,player)) return false;
        if (player != null && player.isCreative()) return true;
        // CosmeticPlant.performToolAction: independent, ordered rolls at the original map tile.
        int visits = player == null ? 0 : com.stardew.craft.mining.MiningDataManager
                .getPlayerData(player).timesReachedMineBottom();
        var roll = StardewDeterministicRandom.createFromDoubles(level.getSeed(), tile.getX()*7.0, tile.getZ()*11.0,
                floor, visits);
        if (roll.nextDouble() < .005) popResource(level,pos,new ItemStack(ModItems.ANCIENT_SEED.get()));
        else if (roll.nextDouble() < .01) popResource(level,pos,new ItemStack(ModItems.COAL.get()));
        else if (roll.nextDouble() < .02) popResource(level,pos,new ItemStack(ModItems.SAP.get(),2 + roll.nextInt(2)));
        return true;
    }
}
