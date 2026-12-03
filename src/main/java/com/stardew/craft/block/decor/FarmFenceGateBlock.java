package com.stardew.craft.block.decor;

import com.stardew.craft.farm.FarmFences;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionHand;
import com.stardew.craft.port.net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import com.stardew.craft.port.PortBlockInteraction;

/** Fence.drawSum uses solid fence posts as hinges. Another gate never counts as a post. */
public final class FarmFenceGateBlock extends Block implements PortBlockInteraction {
    public enum Mount implements StringRepresentable {
        FREE, WEST, EAST, NORTH, SOUTH, X, Z;
        public String getSerializedName() { return name().toLowerCase(java.util.Locale.ROOT); }
        Direction oppositePost() {
            return switch (this) {
                case WEST -> Direction.EAST; case EAST -> Direction.WEST;
                case NORTH -> Direction.SOUTH; case SOUTH -> Direction.NORTH;
                default -> null;
            };
        }
        boolean alongX() { return this == X || this == EAST || this == WEST; }
    }
    public static final EnumProperty<Mount> MOUNT = EnumProperty.create("mount", Mount.class);
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;

    public FarmFenceGateBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(MOUNT, Mount.FREE).setValue(OPEN, false)
                .setValue(RuralFenceBlock.CONDITION, RuralFenceBlock.FRESH));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder) {
        builder.add(MOUNT, OPEN, RuralFenceBlock.CONDITION);
    }

    public static boolean hasHinge(BlockState state, Direction side) {
        Mount mount = state.getValue(MOUNT);
        return switch (mount) {
            case FREE -> false;
            case X -> side.getAxis() == Direction.Axis.X;
            case Z -> side.getAxis() == Direction.Axis.Z;
            default -> side.getOpposite() == mount.oppositePost();
        };
    }
    private static boolean post(BlockGetter level, BlockPos pos) {
        var s = level.getBlockState(pos);
        return s.getBlock() instanceof RuralFenceBlock && s.getValue(MapDecorStaticBlock.PART) == MapDecorStaticBlock.Part.MAIN
                && s.getValue(RuralFenceBlock.CONDITION) != RuralFenceBlock.BROKEN;
    }
    public BlockState mounted(BlockGetter level, BlockPos pos) {
        boolean e=post(level,pos.east()), w=post(level,pos.west()), n=post(level,pos.north()), s=post(level,pos.south());
        Mount m=Mount.FREE;
        if (!(n || s)) m=e && w ? Mount.X : e ? Mount.EAST : w ? Mount.WEST : Mount.FREE;
        else if (!(w || e)) m=n && s ? Mount.Z : n ? Mount.NORTH : Mount.SOUTH;
        return defaultBlockState().setValue(MOUNT,m);
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return mounted(ctx.getLevel(),ctx.getClickedPos());
    }

    @Override public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        if (level instanceof ServerLevel server && placer instanceof ServerPlayer) FarmFences.placed(server, pos, state);
    }

    @Override public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (!next.is(this) && level instanceof ServerLevel server && server.getServer().isSameThread()) FarmFences.removed(server, pos);
        super.onRemove(state, level, pos, next, moving);
    }

    public void setCondition(ServerLevel level, BlockPos pos, BlockState state, int condition) {
        var next = state.setValue(RuralFenceBlock.CONDITION, condition);
        if (condition == RuralFenceBlock.BROKEN) next = next.setValue(OPEN, false);
        if (next != state) level.setBlockAndUpdate(pos, next);
    }

    @Override public BlockState updateShape(BlockState state, Direction side, BlockState neighbour, LevelAccessor level, BlockPos pos, BlockPos from) {
        if (side == Direction.DOWN && !neighbour.isFaceSturdy(level,from,Direction.UP)) return Blocks.AIR.defaultBlockState();
        if (!side.getAxis().isHorizontal()) return state;
        Mount next=mounted(level,pos).getValue(MOUNT);
        return state.getValue(MOUNT)==next ? state : state.setValue(MOUNT, next).setValue(OPEN, false);
    }
    @Override public boolean canSurvive(BlockState state, net.minecraft.world.level.LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.below()).isFaceSturdy(level,pos.below(),Direction.UP);
    }
    // PORT(1.20.1): replay the 1.21 useItemOn/useWithoutItem dispatch.
    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        return PortBlockInteraction.dispatch(this, state, level, pos, player, hand, hit);
    }

    @Override public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        Mount mount=state.getValue(MOUNT);
        if (mount==Mount.FREE || state.getValue(RuralFenceBlock.CONDITION) == RuralFenceBlock.BROKEN) return InteractionResult.PASS;
        if (!level.isClientSide) {
            if (player instanceof net.minecraft.server.level.ServerPlayer sp &&
                    !com.stardew.craft.event.FarmAreaProtectionEvents.canModifyAt(sp,pos)) return InteractionResult.FAIL;
            boolean open=!state.getValue(OPEN);
            level.setBlockAndUpdate(pos,state.setValue(OPEN,open));
            Direction mate=mount.oppositePost();
            if (mate!=null) {
                BlockPos other=pos.relative(mate);
                BlockState paired=level.getBlockState(other);
                if (paired.is(this) && paired.getValue(MOUNT).oppositePost()==mate.getOpposite()
                        && paired.getValue(RuralFenceBlock.CONDITION) != RuralFenceBlock.BROKEN
                        && (!(player instanceof ServerPlayer sp) || com.stardew.craft.event.FarmAreaProtectionEvents.canModifyAt(sp,other)))
                    level.setBlockAndUpdate(other,paired.setValue(OPEN,open));
            }
            level.playSound(null,pos,open?SoundEvents.FENCE_GATE_OPEN:SoundEvents.FENCE_GATE_CLOSE,SoundSource.BLOCKS,1,1);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override public ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                                        Player player, InteractionHand hand, BlockHitResult hit) {
        if (state.getValue(RuralFenceBlock.CONDITION) != RuralFenceBlock.BROKEN)
            return PortBlockInteraction.super.useItemOn(stack, state, level, pos, player, hand, hit);
        if (level instanceof ServerLevel server && player instanceof ServerPlayer owner
                && com.stardew.craft.event.FarmAreaProtectionEvents.canModifyAt(owner, pos)
                && FarmFences.repairGate(server, pos, stack)) {
            com.stardew.craft.port.PortItemStacks.consume(stack, 1, player);
            level.playSound(null, pos, com.stardew.craft.sound.ModSounds.AXE.get(), SoundSource.BLOCKS, 1, 1);
            return ItemInteractionResult.CONSUME;
        }
        return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
    }

    @Override public BlockState rotate(BlockState state, Rotation rotation) {
        return transformMount(state, rotation::rotate);
    }

    @Override public BlockState mirror(BlockState state, Mirror mirror) {
        return transformMount(state, mirror::mirror);
    }

    private static BlockState transformMount(BlockState state, java.util.function.UnaryOperator<Direction> transform) {
        Mount mount = state.getValue(MOUNT);
        if (mount == Mount.FREE) return state;
        var post = mount.oppositePost();
        Mount next = post == null ? (transform.apply(mount.alongX() ? Direction.EAST : Direction.NORTH).getAxis() == Direction.Axis.X
                ? Mount.X : Mount.Z) : switch (transform.apply(post.getOpposite())) {
            case NORTH -> Mount.NORTH;
            case SOUTH -> Mount.SOUTH;
            case EAST -> Mount.EAST;
            case WEST -> Mount.WEST;
            default -> mount;
        };
        return state.setValue(MOUNT, next);
    }
    @Override public VoxelShape getShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        Mount m=s.getValue(MOUNT);
        if (m==Mount.FREE) return box(5,0,5,11,16,11);
        if (!s.getValue(OPEN)) return m.alongX()?box(0,12,6,16,18,10):box(6,12,0,10,18,16);
        // The swung leaves rest against their neighbours. Keep a clickable edge at the hinge.
        if (m==Mount.WEST) return box(0,11,0,3,19,11);
        if (m==Mount.EAST) return box(13,11,0,16,19,11);
        if (m==Mount.NORTH) return box(5,11,0,16,19,3);
        if (m==Mount.SOUTH) return box(5,11,13,16,19,16);
        return m.alongX()?Shapes.or(box(0,11,0,3,19,11),box(13,11,0,16,19,11)):
                Shapes.or(box(5,11,0,16,19,3),box(5,11,13,16,19,16));
    }
    @Override public VoxelShape getCollisionShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        if (s.getValue(OPEN)) return Shapes.empty();
        if (s.getValue(MOUNT)==Mount.FREE) return box(5,0,5,11,24,11);
        return s.getValue(MOUNT).alongX()?box(0,0,6,16,24,10):box(6,0,0,10,24,16);
    }
    @Override public boolean isPathfindable(BlockState s, BlockGetter level, BlockPos pos, PathComputationType type) { return s.getValue(OPEN); }
}
