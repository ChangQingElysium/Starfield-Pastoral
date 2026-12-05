package com.stardew.craft.communitycenter.block;

import com.stardew.craft.port.PortEntities;
import com.stardew.craft.block.shape.ModelVoxelShapeCache;
import com.stardew.craft.communitycenter.AbandonedJojaMart;
import com.stardew.craft.communitycenter.CinemaAdmission;
import com.stardew.craft.communitycenter.CinemaBoxOfficeSite;
import com.stardew.craft.communitycenter.CinemaBoxOfficeView;
import com.stardew.craft.communitycenter.state.CommunityCenterOwnership;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.interior.InteriorSubspaceManager;
import com.stardew.craft.network.payload.OpenShopScreenPayload;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.shop.ShopRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.world.InteractionHand;
import com.stardew.craft.port.PortBlockInteraction;

/** Structure-owned parts of the exterior box office. The template faces north. */
public final class CinemaTicketWindowBlock extends Block implements PortBlockInteraction {
    private static final VoxelShape[][] SHAPES = shapes();
    public static final IntegerProperty PIECE = IntegerProperty.create("piece", 0, SHAPES.length - 1);

    public static final String SHOP = "stardewcraft:cinema_tickets";
    private record Visit(BlockPos counter, UUID farm) {}
    private static final Map<ServerPlayer, Visit> visits = new WeakHashMap<>();

    private static boolean customerWindow(BlockState state) {
        // Serve both at street level and on the raised porch, from the front counter and its panes.
        int piece = state.getValue(PIECE);
        return piece <= 2 || (piece >= 6 && piece <= 8);
    }

    public static boolean serving(ServerPlayer player, BlockPos counter) {
        if (!player.isAlive() || player.isSpectator() || player.level().dimension() != ModDimensions.STARDEW_VALLEY
                || !PortEntities.canInteractWithBlock(player, counter, 0)) return false;
        var state = player.level().getBlockState(counter);
        var porch = CinemaBoxOfficeSite.at(counter);
        if (porch != null && porch.isCounter(counter))
            return porch.site == CinemaBoxOfficeView.openSite(player) && player.getZ() >= counter.getZ() + .5;

        if (!(state.getBlock() instanceof CinemaTicketWindowBlock) || !customerWindow(state)) return false;
        var facing = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
        var offset = player.position().subtract(counter.getCenter());
        if (offset.x * facing.getStepX() + offset.z * facing.getStepZ() <= 0) return false;
        // Both box offices share one design. Only the porch of this farm's open venue serves it.
        return switch (CinemaBoxOfficeView.openSite(player)) {
            case FORMER_STORE -> counter.getCenter().closerThan(AbandonedJojaMart.DOOR.outside(), 12);
            case FORMER_COMMUNITY_CENTER -> counter.closerThan(InteriorSubspaceManager.CC_OUTDOOR_EXIT_POS, 12);
            case NONE -> false;
        };
    }

    public static boolean canBuy(ServerPlayer player) {
        var visit = visits.get(player);
        return visit != null && visit.farm().equals(CommunityCenterOwnership.progressKey(player.getUUID()))
                && CinemaAdmission.boxOfficeClosure(player) == null && serving(player, visit.counter());
    }

    // PORT(1.20.1): replay the 1.21 useItemOn/useWithoutItem dispatch.
    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        return PortBlockInteraction.dispatch(this, state, level, pos, player, hand, hit);
    }

    @Override public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                                         Player player, BlockHitResult hit) {
        if (!customerWindow(state)) return InteractionResult.PASS;
        if (level.isClientSide) return InteractionResult.SUCCESS;
        return player instanceof ServerPlayer buyer && open(buyer, pos) ? InteractionResult.CONSUME : InteractionResult.PASS;
    }

    public static boolean open(ServerPlayer buyer, BlockPos pos) {
        if (!serving(buyer, pos)) return false;
        var closed = CinemaAdmission.boxOfficeClosure(buyer);
        if (closed != null) {
            com.stardew.craft.network.ObjectDialogueService.show(buyer, closed);
            return true;
        }
        var shop = ShopRegistry.get(SHOP);
        if (shop == null) return false;
        visits.put(buyer, new Visit(pos.immutable(), CommunityCenterOwnership.progressKey(buyer.getUUID())));
        PacketDistributor.sendToPlayer(buyer, new OpenShopScreenPayload(SHOP, PlayerStardewDataAPI.getMoney(buyer),
                ShopRegistry.getFilteredItemsForPlayer(SHOP, shop, buyer), "", "", List.of()));
        return true;
    }

    public CinemaTicketWindowBlock() {
        super(Properties.of().noOcclusion().noLootTable().strength(-1, 3600000)
                .sound(SoundType.WOOD).pushReaction(PushReaction.BLOCK));
        registerDefaultState(defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
    }

    private static VoxelShape[][] shapes() {
        var source = JojaWarehouseSceneryBlock.readShapes("cinema_booth_shapes");
        var result = new VoxelShape[source.length][4];
        for (int i = 0; i < source.length; i++) {
            var facing = Direction.NORTH;
            for (int turn = 0; turn < 4; turn++) {
                result[i][facing.get2DDataValue()] = ModelVoxelShapeCache.rotateY(source[i], turn);
                facing = facing.getClockWise();
            }
        }
        return result;
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PIECE, BlockStateProperties.HORIZONTAL_FACING);
    }

    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(PIECE)][state.getValue(BlockStateProperties.HORIZONTAL_FACING).get2DDataValue()];
    }

    @Override public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(BlockStateProperties.HORIZONTAL_FACING,
                rotation.rotate(state.getValue(BlockStateProperties.HORIZONTAL_FACING)));
    }
}
