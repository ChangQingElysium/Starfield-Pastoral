package com.stardew.craft.gingerisland;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.blockentity.ModBlockEntities;
import com.stardew.craft.core.ModDimensions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.minecraft.world.InteractionHand;
import com.stardew.craft.port.PortBlockInteraction;

@EventBusSubscriber(modid = "stardewcraft")
public final class QiRoomFixtures {
    static final BlockPos SHOP = new BlockPos(87, 53, 1864);
    static final BlockPos CAT = new BlockPos(88, 53, 1866);
    static final BlockPos BOX = new BlockPos(78, 53, 1866);

    private QiRoomFixtures() {}

    public static final class WalnutDoor extends DoorBlock implements EntityBlock, PortBlockInteraction {
        public WalnutDoor(Properties props) { super(props, BlockSetType.OAK); }

        @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return state.getValue(HALF) == DoubleBlockHalf.LOWER ? new Display(pos, state) : null;
        }
    }

    public static final class GemShop extends MapDecorStaticBlock implements EntityBlock {
        public GemShop(Properties props) {
            super(props, "stardewcraft:block/ginger_island/qi_gem_shop", 0, 0, 0, 32, 55, 16);
        }

        @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return state.getValue(PART) == Part.MAIN ? new Display(pos, state) : null;
        }

        // PORT(1.20.1): replay the 1.21 useItemOn/useWithoutItem dispatch.
        @Override
        public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                InteractionHand hand, BlockHitResult hit) {
            return PortBlockInteraction.dispatch(this, state, level, pos, player, hand, hit);
        }

        @Override public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                                            Player player, BlockHitResult hit) {
            var main = findMainPos(level, pos, state);
            if (main == null || !QiWalnutRoom.island(level)
                    || !SHOP.equals(main.subtract(IslandInstanceSlots.translation(level, main)))) return InteractionResult.PASS;
            if (player instanceof ServerPlayer server) QiGemShop.open(server);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
    }

    public static final class Display extends BlockEntity {
        public Display(BlockPos pos, BlockState state) { super(ModBlockEntities.QI_ROOM_FIXTURE.get(), pos, state); }
    }

    @SubscribeEvent public static void install(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !QiWalnutRoom.island(level)
                || level.getGameTime() % 20 != 0) return;
        // Each island copy with a player near its room is fitted with that site's offset.
        var seen = new java.util.HashSet<BlockPos>();
        for (var player : level.players()) {
            var offset = IslandInstanceSlots.translation(level, player.blockPosition());
            if (player.distanceToSqr(83.5 + offset.getX(), 57, 1871.5 + offset.getZ()) < 32 * 32 && seen.add(offset))
                install(level, offset);
        }
    }

    private static void install(ServerLevel level, BlockPos offset) {
        if (!level.isPositionEntityTicking(QiWalnutRoom.INSIDE_DOOR.offset(offset))) return;
        // Only adapt the authored room with its two original pieces in place.
        if (!level.getBlockState(QiWalnutRoom.COMPUTER.offset(offset)).is(GingerIslandBlocks.get("ginger_qi_computer_desk"))
                || !level.getBlockState(QiWalnutRoom.CHALLENGE_BOARD.offset(offset)).is(GingerIslandBlocks.get("ginger_qi_challenge_board"))) return;
        fitDoor(level, QiWalnutRoom.OUTSIDE_DOOR.offset(offset));
        fitDoor(level, QiWalnutRoom.INSIDE_DOOR.offset(offset));
        fit(level, SHOP.offset(offset), ModBlocks.QI_GEM_SHOP.get(), Direction.SOUTH);
        fit(level, CAT.offset(offset), (MapDecorStaticBlock) GingerIslandBlocks.get(PerfectionTracker.CAT), Direction.SOUTH);
        fit(level, BOX.offset(offset), (MapDecorStaticBlock) GingerIslandBlocks.get("ginger_qi_dropbox"), Direction.SOUTH);
    }

    private static void fitDoor(ServerLevel level, BlockPos pos) {
        var lower = level.getBlockState(pos);
        var upper = level.getBlockState(pos.above());
        if (!lower.is(ModBlocks.BLUE_GLASS_DOOR.get()) || !upper.is(lower.getBlock())
                || lower.getValue(DoorBlock.HALF) != DoubleBlockHalf.LOWER
                || upper.getValue(DoorBlock.HALF) != DoubleBlockHalf.UPPER) return;
        var door = ModBlocks.QI_WALNUT_DOOR.get();
        level.setBlock(pos, door.withPropertiesOf(lower), Block.UPDATE_CLIENTS);
        level.setBlock(pos.above(), door.withPropertiesOf(upper), Block.UPDATE_CLIENTS);
    }

    private static void fit(ServerLevel level, BlockPos pos, MapDecorStaticBlock block, Direction facing) {
        if (!level.isEmptyBlock(pos) || !level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)) return;
        for (var cell : block.placementPositions(pos, facing)) {
            if (!level.hasChunkAt(cell) || (!level.isEmptyBlock(cell) && !level.getBlockState(cell).is(Blocks.LIGHT))
                    || level.getBlockEntity(cell) != null) return;
        }
        var main = block.defaultBlockState().setValue(MapDecorStaticBlock.FACING, facing);
        if (level.setBlock(pos, main, Block.UPDATE_ALL) && !block.placeExtensions(level, pos, main))
            level.removeBlock(pos, false);
    }
}
