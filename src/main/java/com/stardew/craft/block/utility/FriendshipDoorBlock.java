package com.stardew.craft.block.utility;

import com.mojang.serialization.MapCodec;
import com.stardew.craft.blockentity.FriendshipDoorBlockEntity;
import com.stardew.craft.entity.npc.StardewNpcEntity;
import com.stardew.craft.interior.SunroomService;
import com.stardew.craft.network.ObjectDialogueService;
import com.stardew.craft.item.FriendshipDoorItem;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.weather.WeatherManager;
import com.stardew.craft.npc.runtime.NpcFriendshipDataManager;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;
import net.minecraft.world.InteractionHand;
import com.stardew.craft.port.PortBlockInteraction;

@SuppressWarnings("null")
public class FriendshipDoorBlock extends DoorBlock implements EntityBlock, PortBlockInteraction {
    public static final BooleanProperty CLINIC = BooleanProperty.create("clinic");

    public FriendshipDoorBlock(Properties properties) {
        super(properties, BlockSetType.OAK); // PORT(1.20.1): 1.20.1 constructor takes Properties first
        registerDefaultState(defaultBlockState().setValue(CLINIC, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(CLINIC);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        var state = super.getStateForPlacement(context);
        return state == null ? null : state.setValue(CLINIC,
                FriendshipDoorBlockEntity.isClinicBinding(FriendshipDoorItem.getNpcIds(context.getItemInHand())));
    }

    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        BlockPos lower = mainPos(state, pos);
        if (!(level.getBlockEntity(lower) instanceof FriendshipDoorBlockEntity door)) return;
        if (darkroom(level, lower) && state.getValue(OPEN)) setOpen(null, level, state, pos, false);
        syncAppearance(level, lower, FriendshipDoorBlockEntity.isClinicBinding(door.getNpcIds()));
    }

    public void syncAppearance(ServerLevel level, BlockPos lower, boolean clinic) {
        var lowerState = level.getBlockState(lower);
        var upper = lower.above();
        var upperState = level.getBlockState(upper);
        if (!lowerState.is(this) || lowerState.getValue(HALF) != DoubleBlockHalf.LOWER
                || !upperState.is(this) || upperState.getValue(HALF) != DoubleBlockHalf.UPPER) return;
        if (lowerState.getValue(CLINIC) != clinic) {
            // DoorBlock.updateShape carries the complete lower state to its upper half.
            level.setBlock(lower, lowerState.setValue(CLINIC, clinic), Block.UPDATE_ALL);
        } else if (upperState.getValue(CLINIC) != clinic) {
            level.setBlock(upper, upperState.setValue(CLINIC, clinic), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public ItemStack getCloneItemStack(BlockGetter level, BlockPos pos, BlockState state) {
        var door = getDoorData(level, state, pos);
        return door != null && door.isBound() ? FriendshipDoorItem.create(door.getNpcIds(), door.getRequiredPoints())
                : super.getCloneItemStack(level, pos, state);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new FriendshipDoorBlockEntity(pos, state);
    }

    // PORT(1.20.1): replay the 1.21 useItemOn/useWithoutItem dispatch.
    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        return PortBlockInteraction.dispatch(this, state, level, pos, player, hand, hit);
    }

    @Override
    public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (darkroom(level, mainPos(state, pos))) {
            if (player instanceof ServerPlayer visitor)
                ObjectDialogueService.show(visitor, "stardewcraft.strings_from_maps.haley_house.1");
            return InteractionResult.SUCCESS;
        }
        if (!canPlayerUseDoor(level, state, pos, player, true)) {
            if (!level.isClientSide) {
                if (SunroomService.isEntrance(level, mainPos(state, pos))) {
                    ObjectDialogueService.show((ServerPlayer) player, "message.stardewcraft.sunroom.locked");
                    return InteractionResult.SUCCESS;
                }
                FriendshipDoorBlockEntity door = getDoorData(level, state, pos);
                Component npcName = door == null ? Component.translatable("block.stardewcraft.friendship_door.unbound") : door.getNpcDisplayName();
                ObjectDialogueService.show((ServerPlayer) player, "message.stardewcraft.friendship_door.locked", npcName);
            }
            return InteractionResult.SUCCESS;
        }
        // PORT(1.20.1): 1.20.1 DoorBlock#use is the 1.21 DoorBlock#useWithoutItem (hand-independent).
        return super.use(state, level, pos, player, net.minecraft.world.InteractionHand.MAIN_HAND, hit);
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (context instanceof EntityCollisionContext entityContext) {
            Entity entity = entityContext.getEntity();
            if (entity instanceof StardewNpcEntity) {
                return Shapes.empty();
            }
            if (entity instanceof Player visitor && darkroom(visitor.level(), mainPos(state, pos))) {
                // Old saves can resume inside. Only the person leaving may cross the north face.
                if (visitor.getZ() < pos.getZ() + 3 / 16d) return Shapes.empty();
                return super.getCollisionShape(state.setValue(OPEN, false), level, pos, context);
            }
            if (entity instanceof ServerPlayer player && !canPlayerUseDoor(level, state, pos, player, false)) {
                return super.getCollisionShape(state.setValue(OPEN, false), level, pos, context);
            }
        }
        return super.getCollisionShape(state, level, pos, context);
    }

    @Override
    public void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        super.entityInside(state, level, pos, entity);
        if (state.getValue(OPEN) && state.getValue(HALF) == DoubleBlockHalf.LOWER
                && entity instanceof ServerPlayer player) {
            canPlayerUseDoor(level, state, pos, player, true);
        }
    }

    @Override
    public boolean isPathfindable(BlockState state, BlockGetter level, BlockPos pos, PathComputationType type) {
        return type == PathComputationType.LAND || super.isPathfindable(state, level, pos, type);
    }

    public boolean canOpen(ServerPlayer player, BlockPos pos) {
        var level = player.serverLevel();
        return canPlayerUseDoor(level, level.getBlockState(pos), pos, player, false);
    }

    // HaleyHouse.1 is a locked map message. The ten-heart scene stages its own actors inside.
    private static boolean darkroom(Level level, BlockPos lower) {
        return level.dimension() == com.stardew.craft.core.ModDimensions.STARDEW_VALLEY
                && lower.getX() == -8 && lower.getY() == 24 && lower.getZ() == 20;
    }

    private boolean canPlayerUseDoor(BlockGetter level, BlockState state, BlockPos pos, Player player, boolean remember) {
        if (darkroom(player.level(), mainPos(state, pos))) return false;
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return true;
        }

        if (SunroomService.isEntrance(serverPlayer.level(), mainPos(state, pos))) {
            return NpcFriendshipDataManager.get(serverPlayer.serverLevel()).getPointsForNpc(serverPlayer.getUUID(), "caroline") >= 500;
        }

        FriendshipDoorBlockEntity door = getDoorData(level, state, pos);
        if (door == null || !door.isBound()) {
            return true;
        }

        NpcFriendshipDataManager friendship = NpcFriendshipDataManager.get(serverPlayer.serverLevel());
        var playerData = com.stardew.craft.player.PlayerDataManager.getPlayerData(serverPlayer);
        for (String npcId : door.getNpcIds()) {
            // GameLocation.performAction "Door": once opened, mail doorUnlock<NPC> keeps it open for good.
            String mailKey = "doorUnlock" + (npcId.isEmpty() ? npcId : Character.toUpperCase(npcId.charAt(0)) + npcId.substring(1));
            if (door.getRequiredPoints() != FriendshipDoorBlockEntity.DEFAULT_REQUIRED_POINTS) {
                mailKey += "_" + door.getRequiredPoints();
            }
            int points = friendship.getPointsForNpc(serverPlayer.getUUID(), npcId);
            if (points >= door.getRequiredPoints()) {
                if (remember) playerData.addMailFlag(mailKey);
                return true;
            }
            if (playerData.hasMailFlag(mailKey)
                    || ("sebastian".equals(npcId) && StardewTimeManager.get().getCurrentYear() == 1
                    && WeatherManager.isGreenRainAt(serverPlayer.serverLevel(), pos))) {
                return true;
            }
        }
        return false;
    }

    private static @Nullable FriendshipDoorBlockEntity getDoorData(BlockGetter level, BlockState state, BlockPos pos) {
        BlockPos mainPos = mainPos(state, pos);
        if (level.getBlockEntity(mainPos) instanceof FriendshipDoorBlockEntity door) {
            return door;
        }
        if (!mainPos.equals(pos) && level.getBlockEntity(pos) instanceof FriendshipDoorBlockEntity door) {
            return door;
        }
        return null;
    }

    private static BlockPos mainPos(BlockState state, BlockPos pos) {
        if (state.hasProperty(HALF) && state.getValue(HALF) == DoubleBlockHalf.UPPER) {
            return pos.below();
        }
        return pos;
    }
}
