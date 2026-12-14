package com.stardew.craft.shop;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.cutscene.server.EventSeenData;
import com.stardew.craft.menu.TailoringMenu;
import com.stardew.craft.network.payload.OpenObjectDialoguePayload;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.LevelTickEvent;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;
import net.minecraft.world.InteractionHand;
import com.stardew.craft.port.PortBlockInteraction;

/** The two Tailoring interaction tiles in HaleyHouse share a public machine and personal access. */
@EventBusSubscriber(modid = StardewCraft.MODID)
public final class EmilySewingMachineBlock extends Block implements PortBlockInteraction {
    private static final BlockPos BASE = new BlockPos(6, 24, 40);
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, 3);
    private static final VoxelShape[] SHAPES = {
            Shapes.or(box(0, 11, 0, 16, 14, 16), box(2, 0, 1, 5, 11, 15), box(7, 14, 2, 16, 16, 14)),
            Shapes.or(box(0, 11, 0, 16, 14, 16), box(11, 0, 1, 14, 11, 15), box(0, 14, 2, 8, 15, 14)),
            Shapes.or(box(4, 1, 4, 7, 8, 12), box(7, 4, 6, 16, 7, 11), box(9, 0, 6, 14, 4, 11)),
            Shapes.or(box(0, 4, 6, 9, 7, 10), box(6, 0, 6, 9, 4, 10))
    };

    public EmilySewingMachineBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(PART, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PART);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(PART)];
    }

    private static BlockPos position(int part) {
        return BASE.offset(part % 2, part / 2, 0);
    }

    private static boolean isFloor(BlockState state) {
        return state.is(ModBlocks.FLOORING_BLOCK.get()) || state.is(ModBlocks.HALEY_HOUSE.get());
    }

    @SubscribeEvent
    public static void installInTown(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != ModDimensions.STARDEW_VALLEY
                || level.getGameTime() % 80 != 0 || !level.hasChunkAt(BASE)) return;
        Block machine = ModBlocks.EMILY_SEWING_MACHINE.get();
        for (int i = 0; i < 4; i++) {
            BlockState state = level.getBlockState(position(i));
            if (!state.isAir() && (!state.is(machine) || state.getValue(PART) != i)) return;
        }
        for (int i = 0; i < 2; i++) {
            if (!isFloor(level.getBlockState(position(i).below()))) return;
        }
        for (int i = 0; i < 4; i++) {
            if (level.isEmptyBlock(position(i))) level.setBlockAndUpdate(position(i), machine.defaultBlockState().setValue(PART, i));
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
        if (player instanceof ServerPlayer farmer) {
            if (!EventSeenData.get(farmer.serverLevel()).hasSeen(farmer.getUUID(), "992559")) {
                PacketDistributor.sendToPlayer(farmer, new OpenObjectDialoguePayload(Component.translatable("message.stardewcraft.emily_sewing_locked")));
            } else {
                farmer.openMenu(new SimpleMenuProvider((id, inv, who) -> new TailoringMenu(id, inv, pos), getName()));
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
