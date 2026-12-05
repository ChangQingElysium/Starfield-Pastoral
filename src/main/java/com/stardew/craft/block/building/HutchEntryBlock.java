package com.stardew.craft.block.building;

import com.stardew.craft.block.shape.ModelVoxelShapeCache;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class HutchEntryBlock extends BuildingDetailBlock {
    private enum Part implements StringRepresentable {
        WEST0, WEST1, WEST2, WEST3, EAST0, EAST1, EAST2, EAST3, LOWER, UPPER;

        boolean window() {
            return this == LOWER || this == UPPER;
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    private static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class);

    public HutchEntryBlock(Properties properties) {
        super(properties, state -> entryShape(state.getValue(PART)));
    }

    private static VoxelShape entryShape(Part part) {
        String suffix = part.getSerializedName();
        VoxelShape wood = ModelVoxelShapeCache.requiredShape("stardewcraft:block/hutch_entry_wood_" + suffix);
        if (part.window()) {
            return wood;
        }
        return Shapes.or(wood, ModelVoxelShapeCache.requiredShape("stardewcraft:block/hutch_jamb_" + suffix));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(PART);
    }

    @Override
    public SoundType getSoundType(BlockState state, LevelReader level, BlockPos pos, Entity entity) {
        return state.getValue(PART).window() ? SoundType.WOOD : SoundType.STONE;
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        Part part = state.getValue(PART);
        BlockState mirrored = super.mirror(state, mirror);
        if (mirror == Mirror.NONE || part.window()) {
            return mirrored;
        }
        String name = part.name();
        String opposite = name.startsWith("WEST") ? "EAST" : "WEST";
        return mirrored.setValue(PART, Part.valueOf(opposite + name.substring(4)));
    }
}
