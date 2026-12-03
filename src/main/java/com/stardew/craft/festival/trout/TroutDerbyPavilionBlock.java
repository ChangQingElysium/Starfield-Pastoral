package com.stardew.craft.festival.trout;

import com.google.gson.Gson;
import com.stardew.craft.festival.FishingFestivalBooths;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.InteractionHand;
import com.stardew.craft.port.PortBlockInteraction;

/** Map-owned pieces. Each grid cell can draw several adjacent props using their native block models. */
public final class TroutDerbyPavilionBlock extends Block implements PortBlockInteraction {
    private record Cell(double[][] boxes, double[][] outline, int light) {}
    private static final Cell[] CELLS = readCells();
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, CELLS.length - 1);
    private static final VoxelShape[] SHAPES = new VoxelShape[CELLS.length];

    private static final VoxelShape[] OUTLINES = new VoxelShape[CELLS.length];

    private static Cell[] readCells() {
        try (var stream = TroutDerbyPavilionBlock.class.getResourceAsStream("/data/stardewcraft/trout_derby/pavilion.json");
             var reader = new InputStreamReader(Objects.requireNonNull(stream), StandardCharsets.UTF_8)) {
            return new Gson().fromJson(reader, Cell[].class);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to load trout derby pavilion", e);
        }
    }

    static {
        for (int i = 0; i < CELLS.length; i++) {
            SHAPES[i] = combine(CELLS[i].boxes());
            OUTLINES[i] = combine(CELLS[i].outline());
        }
    }

    private static VoxelShape combine(double[][] boxes) {
        VoxelShape shape = Shapes.empty();
        for (var b : boxes)
            shape = Shapes.joinUnoptimized(shape, box(b[0], b[1], b[2], b[3], b[4], b[5]), BooleanOp.OR);
        return shape.optimize();
    }

    public TroutDerbyPavilionBlock() {
        super(Properties.of().noOcclusion().noLootTable().strength(-1, 3600000).sound(SoundType.WOOD)
                .pushReaction(PushReaction.BLOCK).lightLevel(s -> CELLS[s.getValue(PART)].light()));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PART);
    }

    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return OUTLINES[state.getValue(PART)];
    }

    @Override public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(PART)];
    }

    @Override public boolean isPathfindable(BlockState state, BlockGetter pathLevel, BlockPos pathPos, net.minecraft.world.level.pathfinder.PathComputationType type) {
        return type == net.minecraft.world.level.pathfinder.PathComputationType.LAND && SHAPES[state.getValue(PART)].isEmpty();
    }

    // PORT(1.20.1): replay the 1.21 useItemOn/useWithoutItem dispatch.
    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        return PortBlockInteraction.dispatch(this, state, level, pos, player, hand, hit);
    }

    @Override
    public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        // Tabletop props can intercept a click aimed across the four connected counter blocks.
        if (pos.getX() < -143 || pos.getX() > -140 || pos.getY() > 65 || pos.getZ() < 86 || player.getZ() < 87) return InteractionResult.PASS;
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (player instanceof ServerPlayer serverPlayer && FishingFestivalBooths.TROUT.canUse(serverPlayer)) {
            TroutDerbyService.openBoothQuestion(serverPlayer);
            return InteractionResult.CONSUME;
        }
        return InteractionResult.PASS;
    }

    @Override public String getDescriptionId() { return "stardewcraft.festival.calendar.troutderby"; }
}
