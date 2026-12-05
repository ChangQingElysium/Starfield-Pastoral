package com.stardew.craft.communitycenter.block;

import com.stardew.craft.port.PortBlockProperties;
import com.stardew.craft.block.shape.ModelVoxelShapeCache;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class CinemaFoyerDoorBlock extends DoorBlock {
    private static final String MODEL = "stardewcraft:block/cinema/foyer_door/";
    private static final Map<BlockState,VoxelShape> SHAPES = new ConcurrentHashMap<>();

    private static final Map<BlockState,VoxelShape> OPEN_COLLISIONS = new ConcurrentHashMap<>();

    public CinemaFoyerDoorBlock() {
        super(PortBlockProperties.ofFullCopy(Blocks.DARK_OAK_DOOR)
                .strength(-1, 3600000).noLootTable().noOcclusion(), BlockSetType.DARK_OAK);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.computeIfAbsent(state, CinemaFoyerDoorBlock::shape);
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (!state.getValue(OPEN)) return getShape(state, level, pos, context);
        return OPEN_COLLISIONS.computeIfAbsent(state, key -> {
            int facing = (key.getValue(FACING).get2DDataValue()+2)%4;
            var hinge = key.getValue(HINGE);
            var casing = ModelVoxelShapeCache.requiredShape(MODEL + hinge.getSerializedName() + "_"
                    + key.getValue(HALF).getSerializedName() + "_casing");
            // The handles still accept clicks. A walking player's shoulder slides past the open leaf.
            var leaf = hinge == DoorHingeSide.LEFT ? box(0,0,2,14,16,5) : box(2,0,2,16,16,5);
            return Shapes.or(ModelVoxelShapeCache.rotateY(casing, facing),
                    ModelVoxelShapeCache.rotateY(leaf, facing + (hinge == DoorHingeSide.LEFT ? -1 : 1))).optimize();
        });
    }

    private static VoxelShape shape(BlockState state) {
        var hinge = state.getValue(HINGE);
        String prefix = MODEL + hinge.getSerializedName() + "_" + state.getValue(HALF).getSerializedName() + "_";
        int facing = (state.getValue(FACING).get2DDataValue()+2)%4;
        boolean open = state.getValue(OPEN);
        int swing = open ? (hinge == DoorHingeSide.LEFT ? -1 : 1) : 0;
        var casing = ModelVoxelShapeCache.requiredShape(prefix+"casing");
        var leaf = ModelVoxelShapeCache.requiredShape(prefix+(open ? "open" : "shut"));
        return Shapes.or(ModelVoxelShapeCache.rotateY(casing, facing),
                ModelVoxelShapeCache.rotateY(leaf, facing+swing)).optimize();
    }
}
