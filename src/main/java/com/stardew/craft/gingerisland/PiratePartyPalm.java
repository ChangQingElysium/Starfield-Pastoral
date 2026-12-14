package com.stardew.craft.gingerisland;

import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Party-map palms bordering the well-dressed pirate's stage. */
public final class PiratePartyPalm extends Block {
    public enum Section implements StringRepresentable {
        TEAL, WINE, TRUNK, CROWN, HUT_TRUNK, HUT_CROWN;
        @Override public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }
    }

    public static final EnumProperty<Section> SECTION = EnumProperty.create("section", Section.class);
    private static final VoxelShape HUT_STEM = box(4, 0, 4, 12, 16, 12);
    private static final VoxelShape HUT_FRONDS = box(-6, 1, -6, 22, 15, 22);
    private static final VoxelShape STEM = box(6, 0, 6, 10, 16, 10);
    private static final VoxelShape PLANTER = Shapes.or(box(1.5, 0, 1.5, 14.5, 6, 14.5), STEM);
    private static final VoxelShape BUD = box(6.5, 0, 6.5, 9.5, 10, 9.5);
    private static final VoxelShape FOLIAGE = Shapes.or(BUD, box(0, 2, 0, 16, 15, 16));

    private record Site(BlockPos floor, Section pot, int height) {}
    private static final List<Site> SITES = List.of(
            new Site(new BlockPos(257, 50, 1902), Section.TEAL, 2),
            new Site(new BlockPos(258, 50, 1902), Section.WINE, 3),
            new Site(new BlockPos(260, 50, 1902), Section.TEAL, 2));

    public PiratePartyPalm() {
        super(Properties.of().sound(SoundType.WOOD).noOcclusion().strength(-1, 3600000)
                .noLootTable().pushReaction(PushReaction.BLOCK));
        registerDefaultState(defaultBlockState().setValue(SECTION, Section.TEAL));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SECTION);
    }

    @Override public String getDescriptionId() {
        return "block.stardewcraft.ginger_pirate_palm_planter_teal";
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (state.getValue(SECTION) == Section.HUT_CROWN) return HUT_FRONDS;
        return state.getValue(SECTION) == Section.CROWN ? FOLIAGE : getCollisionShape(state, level, pos, context);
    }

    @Override protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(SECTION)) {
            case TEAL, WINE -> PLANTER;
            case TRUNK -> STEM;
            case HUT_TRUNK -> HUT_STEM;
            case CROWN, HUT_CROWN -> BUD;
        };
    }

    void updateRoom(ServerLevel level, boolean show) {
        updateRoom(level, BlockPos.ZERO, show);
    }

    void updateRoom(ServerLevel level, BlockPos offset, boolean show) {
        for (var site : SITES) {
            var floor = site.floor().offset(offset);
            if (!level.hasChunkAt(floor) || !level.isPositionEntityTicking(floor)) continue;
            var support = floor.below();
            boolean display = show && level.getBlockState(support).isFaceSturdy(level, support, Direction.UP);
            for (int dy = 0; display && dy < site.height(); dy++) {
                var state = level.getBlockState(floor.above(dy));
                display = state.isAir() || state.is(this);
            }
            for (int dy = 0; dy < site.height(); dy++) {
                var pos = floor.above(dy);
                var current = level.getBlockState(pos);
                if (!display && !current.is(this)) continue;
                Section part = dy == 0 ? site.pot() : dy == site.height() - 1 ? Section.CROWN : Section.TRUNK;
                var next = display ? defaultBlockState().setValue(SECTION, part) : Blocks.AIR.defaultBlockState();
                if (current != next) level.setBlockAndUpdate(pos, next);
            }
        }
    }
}
