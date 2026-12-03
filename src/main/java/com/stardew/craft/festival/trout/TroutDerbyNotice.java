package com.stardew.craft.festival.trout;

import com.stardew.craft.block.shape.ModelVoxelShapeCache;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import com.stardew.craft.festival.*;
import com.stardew.craft.network.payload.OpenMailPayload;
import com.stardew.craft.time.StardewTimeManager;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;
import net.minecraft.world.InteractionHand;
import com.stardew.craft.port.PortBlockInteraction;

/** Forest.MakeMapModifications places a separate two-post notice before the derby. */
public final class TroutDerbyNotice extends Block implements PortBlockInteraction {
    public static final String OVERLAY = "Forest-TroutDerbySign";
    private static final FestivalDefinition NOTICE = new FestivalDefinition(
            new ResourceLocation("stardewcraft", "trout_derby_notice"), OVERLAY,
            FestivalType.PASSIVE, null, null, null, List.of(), 1, 17, 19, 600, 2600,
            false, false, "", "", "", "Forest", OVERLAY, Map.of(), List.of(), "");

    private static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    private static final IntegerProperty PART = IntegerProperty.create("part", 0, 5);
    private static final VoxelShape[][] SHAPES = new VoxelShape[6][4];

    static {
        for (int part = 0; part < 6; part++) {
            int row = part / 2;
            int x = part % 2 == 0 ? 2 : 10;
            var post = box(x, 0, 9, x + 4, row == 2 ? 4 : 16, 12);
            var frame = box(0, row == 0 ? 14 : 0, 5, 16, row == 2 ? 8 : 16, 9);
            for (int turn = 0; turn < 4; turn++)
                SHAPES[part][turn] = ModelVoxelShapeCache.rotateY(Shapes.or(post, frame), turn);
        }
    }

    public TroutDerbyNotice(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(PART, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PART);
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(PART)][ModelVoxelShapeCache.horizontalIndex(state.getValue(FACING))];
    }

    @Override
    public boolean canBeReplaced(BlockState state, Fluid fluid) { return false; }

    public static boolean scheduled(StardewTimeManager clock) {
        return NOTICE.isDate(clock.getCurrentSeason(), clock.getCurrentDay());
    }

    public static void prepare(ServerLevel level, StardewTimeManager clock) {
        if (scheduled(clock) && FestivalRegistry.get(TroutDerbyService.FESTIVAL_ID).isPresent()) {
            // A single backup covers the three notice days, including saves opened mid-week.
            FestivalMapOverlayManager.beginApply(level, NOTICE, clock.getCurrentYear(), NOTICE.season(), NOTICE.startDay());
        }
    }

    // PORT(1.20.1): replay the 1.21 useItemOn/useWithoutItem dispatch.
    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        return PortBlockInteraction.dispatch(this, state, level, pos, player, hand, hit);
    }

    @Override
    public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer reader && scheduled(StardewTimeManager.get())) {
            String key = "stardewcraft.trout_derby.sign";
            PacketDistributor.sendToPlayer(reader, new OpenMailPayload(key, key, "", 0, "", List.of(), 0, "", "", false, 0));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
