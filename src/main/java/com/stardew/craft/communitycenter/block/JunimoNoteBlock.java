package com.stardew.craft.communitycenter.block;

import com.stardew.craft.communitycenter.menu.BundleMenu;
import com.stardew.craft.communitycenter.network.BundleSyncPayload;
import com.stardew.craft.communitycenter.state.CCStoryFlags;
import com.stardew.craft.mail.MailService;
import com.stardew.craft.communitycenter.state.CommunityCenterOwnership;
import com.stardew.craft.communitycenter.state.CommunityCenterProgress;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.player.PlayerDataEventHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.InteractionHand;
import com.stardew.craft.port.PortBlockInteraction;

/**
 * Junimo Note scroll block – one per Community Center area (0–6).
 * Right-click opens the corresponding BundleMenu.
 * Unbreakable in survival mode (strength -1).
 */
@SuppressWarnings("null")
public class JunimoNoteBlock extends Block implements PortBlockInteraction {

    /** 0=Pantry, 1=Crafts Room, 2=Fish Tank, 3=Boiler Room, 4=Vault, 5=Bulletin Board, 6=Abandoned Joja Mart */
    public static final IntegerProperty AREA = IntegerProperty.create("area", 0, 6);
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 2, 16);
    private static final VoxelShape BULLETIN_SHAPE = Block.box(1, 0, 1, 15, 2, 15);

    public JunimoNoteBlock(Properties properties) {
        // SDV: addJunimoNote() adds LightSource(type=4, radius=1.0f)
        // MC equivalent: light level 10 (radius ~1 → ~10 light level)
        super(properties.lightLevel(state -> 10).noCollission().pushReaction(PushReaction.BLOCK));
        registerDefaultState(defaultBlockState().setValue(AREA, 0).setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AREA, FACING);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(AREA) == 5 ? BULLETIN_SHAPE : SHAPE;
    }

    @Override
    public @javax.annotation.Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        var pos = context.getClickedPos();
        if (!context.getLevel().getFluidState(pos).isEmpty()
                || !context.getLevel().getBlockState(pos.below()).isFaceSturdy(context.getLevel(), pos.below(), Direction.UP)) return null;
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public boolean canBeReplaced(BlockState state, Fluid fluid) { return false; }

    // PORT(1.20.1): replay the 1.21 useItemOn/useWithoutItem dispatch.
    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        return PortBlockInteraction.dispatch(this, state, level, pos, player, hand, hit);
    }

    @Override
    public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                               Player player, BlockHitResult hit) {
        if (state.getValue(AREA) == 6 && !pos.equals(com.stardew.craft.communitycenter.AbandonedJojaMart.NOTE))
            return InteractionResult.PASS;
        if (state.getValue(AREA) != 6 && level instanceof net.minecraft.server.level.ServerLevel server) {
            var owner = CommunityBulletinBoardBlock.owner(server, pos);
            if (!CommunityCenterOwnership.shares(player.getUUID(), owner)
                    || !CommunityCenterProgress.shouldNoteAppearInArea(state.getValue(AREA), owner))
                return InteractionResult.PASS;
        }
        return openBundle(level, player, state.getValue(AREA));
    }

    /** Shared entry point for the floor note and the board-mounted area-five panel. */
    public static InteractionResult openBundle(Level level, Player player, int areaId) {
        if (level.isClientSide) return InteractionResult.SUCCESS;

        if (!(player instanceof ServerPlayer serverPlayer)) return InteractionResult.CONSUME;

        if (CCStoryFlags.farmHasFlag(serverPlayer, CCStoryFlags.JOJA_MEMBER)
                || CCStoryFlags.isJojaMember(serverPlayer)) return InteractionResult.CONSUME;
        if (areaId == 6 && !com.stardew.craft.communitycenter.AbandonedJojaMart.canOpenNote(serverPlayer))
            return InteractionResult.CONSUME;

        var opened = serverPlayer.openMenu(new SimpleMenuProvider(
                (menuId, inv, p) -> new BundleMenu(menuId, inv, areaId),
                Component.translatable("stardewcraft.menu.community_center")
        ));
        if (opened.isPresent() && serverPlayer.containerMenu instanceof BundleMenu menu
                && menu.containerId == opened.getAsInt() && menu.getAreaId() == areaId) {
            recordReading(serverPlayer, areaId);
            BundleSyncPayload.sendFullSync(serverPlayer);
        }
        return InteractionResult.CONSUME;
    }

    // JunimoNoteMenu.setUpMenu also runs for the abandoned store. A late farmhand
    // may encounter that scroll before ever seeing one of the six ordinary rooms.
    private static void recordReading(ServerPlayer player, int areaId) {
        var data = PlayerDataManager.getPlayerData(player);
        boolean changed = false;
        if (!MailService.hasOrWillReceiveMail(data, CCStoryFlags.SEEN_JUNIMO_NOTE)) {
            var quests = com.stardew.craft.quest.QuestManager.of(player);
            if (quests != null) quests.removeQuest("26", player);
            CCStoryFlags.addFlag(player, CCStoryFlags.SEEN_JUNIMO_NOTE);
            changed = true;
        }
        if (!MailService.hasOrWillReceiveMail(data, CCStoryFlags.WIZARD_JUNIMO_NOTE)) {
            MailService.addMailForTomorrow(player, CCStoryFlags.WIZARD_JUNIMO_NOTE,
                    com.stardew.craft.time.StardewTimeManager.get().getAbsoluteDay());
            changed = true;
        }
        if (areaId == 6 && !MailService.hasOrWillReceiveMail(data, CCStoryFlags.SEEN_ABANDONED_NOTE)) {
            CCStoryFlags.addFlag(player, CCStoryFlags.SEEN_ABANDONED_NOTE);
            changed = true;
        }
        if (changed) PlayerDataEventHandler.syncPlayerData(player, data);
    }
}
