package com.stardew.craft.block.decor;

import net.minecraft.core.BlockPos;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Farm map fixture. The authored model is drawn once, facing west like spousePatios. */
public final class PatioMotorcycleBlock extends Block {
    public enum Part implements StringRepresentable {
        BODY("body", 0, 0, box(0,0,3,16,16,13)),
        FRONT("front", -1, 0, box(5,0,5,16,16,11)),
        REAR("rear", 1, 0, box(0,0,5,11,13,11)),
        HANDLEBAR("handlebar", 0, 1, box(0,0,2,9,5.5,13.5)),
        LAMP("lamp", -1, 1, box(13.5,0,5,16,3,11));

        private final String id;
        private final int dx, dy;
        private final VoxelShape shape;
        Part(String id, int dx, int dy, VoxelShape shape) {
            this.id = id;
            this.dx = dx;
            this.dy = dy;
            this.shape = shape;
        }
        public BlockPos at(BlockPos body) { return body.offset(dx, dy, 0); }
        @Override public String getSerializedName() { return id; }
    }

    public static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class);

    public PatioMotorcycleBlock() {
        super(Properties.of().mapColor(MapColor.COLOR_BLUE).sound(SoundType.METAL)
                .strength(-1, 3600000).pushReaction(PushReaction.BLOCK).noOcclusion().noLootTable());
        registerDefaultState(stateDefinition.any().setValue(PART, Part.BODY));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PART);
    }
    @Override protected VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext ctx) {
        return state.getValue(PART).shape;
    }
}
