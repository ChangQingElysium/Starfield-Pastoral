package com.stardew.craft.shop;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.cutscene.server.EventSeenData;
import com.stardew.craft.menu.DyePotsMenu;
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
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.LevelTickEvent;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;
import net.minecraft.world.InteractionHand;
import com.stardew.craft.port.PortBlockInteraction;

/** East wall of the sisters’ sewing room. The contents of a dye session belong to its visitor. */
@EventBusSubscriber(modid = StardewCraft.MODID)
public final class EmilyDyePotsBlock extends Block implements PortBlockInteraction {
    private static final BlockPos CABINET = new BlockPos(8, 24, 41);
    private static final BlockPos[] POSITIONS = { CABINET, CABINET.south(), CABINET.above() };
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, 2);
    private static final VoxelShape[] SHAPES = {
            box(3, 0, 0, 15, 16, 16),
            box(3, 0, 0, 15, 8, 16),
            net.minecraft.world.phys.shapes.Shapes.or(box(3, 0, 0, 15, 2, 16), box(9, 2, 2, 11, 4, 7))
    };

    public EmilyDyePotsBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(PART, 0));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PART);
    }

    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(PART)];
    }

    private static boolean isFloor(BlockState state) {
        return state.is(ModBlocks.FLOORING_BLOCK.get()) || state.is(ModBlocks.HALEY_HOUSE.get());
    }

    @SubscribeEvent
    public static void installInTown(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != ModDimensions.STARDEW_VALLEY
                || level.getGameTime() % 80 != 0 || !level.hasChunkAt(CABINET)) return;
        var block = ModBlocks.EMILY_DYE_POTS.get();
        for (int i = 0; i < POSITIONS.length; i++) {
            var state = level.getBlockState(POSITIONS[i]);
            if (!state.isAir() && (!state.is(block) || state.getValue(PART) != i)) return;
        }
        if (!isFloor(level.getBlockState(CABINET.below()))
                || !isFloor(level.getBlockState(CABINET.south().below()))) return;
        for (int i = 0; i < POSITIONS.length; i++) {
            if (level.isEmptyBlock(POSITIONS[i])) level.setBlockAndUpdate(POSITIONS[i], block.defaultBlockState().setValue(PART, i));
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
            String hint = null;
            if (!EventSeenData.get(farmer.serverLevel()).hasSeen(farmer.getUUID(), "992559")) hint = "HaleyHouse_DyePot";
            else if (!DyePotsMenu.isWearingDyeable(farmer)) hint = "DyePot_NoDyeable";
            if (hint == null) {
                farmer.openMenu(new SimpleMenuProvider((id, inventory, who) -> new DyePotsMenu(id, inventory, pos), getName()));
            } else {
                PacketDistributor.sendToPlayer(farmer, new OpenObjectDialoguePayload(
                        Component.translatable("gui.stardewcraft.tailoring." + hint)));
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
