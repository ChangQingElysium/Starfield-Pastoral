package com.stardew.craft.block.decor;

import net.minecraft.core.BlockPos;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.entity.Entity;
import javax.annotation.Nullable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.phys.shapes.Shapes;

/** The seasonal pots on the spousePatios map are scenery rather than plantable garden pots. */
public final class SpousePatioPotBlock extends Block {
    public enum Display implements StringRepresentable {
        EMPTY("empty"), LEAVES("leaves"), MUSHROOM("mushroom"), SNOW("snow"),
        PALM_BASE("palm_base"), STEM("stem"), GREEN_CROWN("green_crown"), PURPLE_CROWN("purple_crown");
        private final String name;
        Display(String name) { this.name = name; }
        @Override public String getSerializedName() { return name; }
    }

    public static final EnumProperty<Display> DISPLAY = EnumProperty.create("display", Display.class);
    private static final VoxelShape POT = box(1, 0, 2, 15, 9, 14);
    private static final VoxelShape PLANTED = box(1, 0, 2, 15, 15, 14);
    private static final VoxelShape SNOW = box(1, 0, 2, 15, 11, 14);

    private static final VoxelShape TRUNK = box(5.75, 0, 5.75, 10.25, 16, 10.25);
    private static final VoxelShape PALM_BASE = Shapes.or(POT, TRUNK);
    private static final VoxelShape BUD = box(6.5, 0, 6.5, 9.5, 10, 9.5);

    public SpousePatioPotBlock() {
        super(Properties.of().mapColor(MapColor.TERRACOTTA_ORANGE).sound(SoundType.DECORATED_POT)
                .strength(-1, 3600000).pushReaction(PushReaction.BLOCK).noOcclusion().noLootTable());
        registerDefaultState(stateDefinition.any().setValue(DISPLAY, Display.EMPTY));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(DISPLAY);
    }
    @Override public SoundType getSoundType(BlockState state, LevelReader level, BlockPos pos, @Nullable Entity entity) {
        return switch (state.getValue(DISPLAY)) {
            case STEM -> SoundType.WOOD;
            case GREEN_CROWN, PURPLE_CROWN -> SoundType.AZALEA_LEAVES;
            default -> SoundType.DECORATED_POT;
        };
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return switch (state.getValue(DISPLAY)) {
            case EMPTY -> POT;
            case SNOW -> SNOW;
            case LEAVES, MUSHROOM -> PLANTED;
            case PALM_BASE -> PALM_BASE;
            case STEM -> TRUNK;
            case GREEN_CROWN, PURPLE_CROWN -> BUD;
        };
    }
}
