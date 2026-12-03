package com.stardew.craft.communitycenter.block;

import com.stardew.craft.block.decor.MapDecorStaticBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;
import javax.annotation.Nullable;
import java.util.LinkedHashSet;
import java.util.Set;

/** One material cabinet; four reserved cells share one owner and one drop. */
public final class YarnCabinetBlock extends MapDecorStaticBlock implements EntityBlock {
    public static final IntegerProperty CELL = IntegerProperty.create("cell", 0, 3);
    private static final ThreadLocal<Boolean> MIGRATING = ThreadLocal.withInitial(() -> false);
    public static final BooleanProperty LEGACY = BooleanProperty.create("legacy");
    public static final BooleanProperty STOCKED = BooleanProperty.create("stocked");

    public YarnCabinetBlock(Properties properties) {
        super(properties.pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK), "stardewcraft:block/communitycenter/yarn_cabinet", 0, 0, 0, 32, 27, 12);
        registerDefaultState(defaultBlockState().setValue(CELL, 0).setValue(STOCKED, false).setValue(LEGACY,true));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(CELL, STOCKED, LEGACY);
    }

    public static BlockPos localOffset(int cell) { return new BlockPos(cell % 2, cell / 2, 0); }

    public static BlockPos rotateOffset(BlockPos offset, Direction facing) {
        return switch (facing) {
            case EAST -> new BlockPos(-offset.getZ(), offset.getY(), offset.getX());
            case SOUTH -> new BlockPos(-offset.getX(), offset.getY(), -offset.getZ());
            case WEST -> new BlockPos(offset.getZ(), offset.getY(), -offset.getX());
            default -> offset;
        };
    }

    @Override protected Set<CellOffset> localOccupiedOffsets() {
        Set<CellOffset> cells = new LinkedHashSet<>();
        for (int i = 0; i < 4; i++) cells.add(new CellOffset(i % 2, i / 2, 0));
        return cells;
    }

    @Override protected BlockState extensionState(BlockState main, BlockPos offset) {
        Direction facing = main.getValue(FACING);
        Direction inverse = facing == Direction.EAST ? Direction.WEST : facing == Direction.WEST ? Direction.EAST : facing;
        BlockPos local = rotateOffset(offset, inverse);
        return main.setValue(PART, Part.EXTENSION).setValue(CELL, local.getX() + 2 * local.getY());
    }

    @Override protected @Nullable CellOffset findOffsetForExtension(BlockGetter level, BlockPos pos, BlockState state) {
        if (state.getValue(LEGACY)) {
            CellOffset found = null;
            for (int x=-1;x<=1;x++) for (int y=0;y<2;y++) for (int z=0;z<2;z++) {
                if(x==0&&y==0&&z==0)continue;
                var offset=rotateOffset(new BlockPos(x,y,z),state.getValue(FACING));
                var root=level.getBlockState(pos.subtract(offset));
                if(root.is(this)&&root.getValue(PART)==Part.MAIN&&root.getValue(FACING)==state.getValue(FACING)) {
                    if(found!=null)return null;
                    found=new CellOffset(offset.getX(),offset.getY(),offset.getZ());
                }
            }
            return found;
        }
        if (state.getValue(CELL) == 0) return null;
        BlockPos offset = rotateOffset(localOffset(state.getValue(CELL)), state.getValue(FACING));
        BlockState main = level.getBlockState(pos.subtract(offset));
        return main.is(this) && main.getValue(PART) == Part.MAIN && main.getValue(CELL) == 0
                && main.getValue(FACING) == state.getValue(FACING)
                ? new CellOffset(offset.getX(), offset.getY(), offset.getZ()) : null;
    }

    @Override public VoxelShape getShape(BlockState state,BlockGetter level,BlockPos pos,CollisionContext context) {
        if(state.getValue(LEGACY)) {
            var root=findMainPos(level,pos,state);if(root==null)return Shapes.empty();
            return rotateShapeForFacing(box(-8,0,8.3,24,24,16.3),state.getValue(FACING)).move(root.getX()-pos.getX(),root.getY()-pos.getY(),root.getZ()-pos.getZ());
        }
        var local=localOffset(state.getValue(CELL));
        return rotateShapeForFacing(box(0,0,0,32,state.getValue(STOCKED)?27:20,12).move(-local.getX(),-local.getY(),0),state.getValue(FACING));
    }
    @Override public VoxelShape getCollisionShape(BlockState state,BlockGetter level,BlockPos pos,CollisionContext context) {
        if(state.getValue(LEGACY)) return Shapes.join(getShape(state,level,pos,context),Shapes.block(),BooleanOp.AND);
        var local=localOffset(state.getValue(CELL));
        return rotateShapeForFacing(Shapes.join(box(0,0,0,32,20,12).move(-local.getX(),-local.getY(),0),Shapes.block(),BooleanOp.AND),state.getValue(FACING));
    }
    @Override public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        var state=super.getStateForPlacement(context);return state==null?null:state.setValue(LEGACY,false);
    }
    @Override public void tick(BlockState state,net.minecraft.server.level.ServerLevel level,BlockPos pos,net.minecraft.util.RandomSource random) {
        if(state.getValue(PART)!=Part.MAIN)return;
        if(state.getValue(LEGACY)&&!upgradeLegacy(level,pos,state))level.scheduleTick(pos,this,20);
        else if(level.getBlockEntity(pos) instanceof YarnCabinetBlockEntity be)be.setChanged();
    }
    /** Convert only unambiguously owned old cells; blocked layouts retain the old model until space is clear. */
    public boolean upgradeLegacy(Level level,BlockPos root,BlockState state) {
        if(!state.getValue(LEGACY))return true;
        var facing=state.getValue(FACING);var old=new java.util.LinkedHashSet<BlockPos>();
        for(int x=-1;x<=1;x++)for(int y=0;y<2;y++)for(int z=0;z<2;z++) {
            var pos=root.offset(rotateOffset(new BlockPos(x,y,z),facing));if(!level.hasChunkAt(pos))return false;
            var part=level.getBlockState(pos);
            if(part.is(this)&&part.getValue(LEGACY)&&root.equals(findMainPos(level,pos,part)))old.add(pos);
        }
        var wanted=placementPositions(root,facing);
        if(!supported(level,root,facing))return false;
        for(var pos:wanted) {
            if(level.isOutsideBuildHeight(pos)||!level.getWorldBorder().isWithinBounds(pos))return false;
            if(!old.contains(pos)&&(!level.isEmptyBlock(pos)||!level.getFluidState(pos).isEmpty()||level.getBlockEntity(pos)!=null))return false;
        }
        for(int i=0;i<4;i++) {
            var offset=rotateOffset(localOffset(i),facing);var next=i==0?state.setValue(LEGACY,false):extensionState(state.setValue(LEGACY,false),offset);
            if(!level.isUnobstructed(next,root.offset(offset),CollisionContext.empty()))return false;
        }
        boolean previous=MIGRATING.get();MIGRATING.set(true);
        try {
            var main=state.setValue(LEGACY,false);level.setBlock(root,main,2|16);
            for(int i=1;i<4;i++) {var offset=rotateOffset(localOffset(i),facing);level.setBlock(root.offset(offset),extensionState(main,offset),2|16);}
            for(var pos:old)if(!wanted.contains(pos))level.removeBlock(pos,false);
        } finally {MIGRATING.set(previous);}
        if(level.getBlockEntity(root) instanceof YarnCabinetBlockEntity be)be.setChanged();
        for(var pos:old)level.updateNeighborsAt(pos,this);
        return true;
    }

    @Override protected boolean canPlaceAtFacing(Level level, BlockPos pos, Direction facing, BlockPlaceContext context) {
        if (!super.canPlaceAtFacing(level, pos, facing, context)) return false;
        BlockState main = defaultBlockState().setValue(FACING, facing).setValue(LEGACY,false);
        for (int i = 0; i < 4; i++) {
            BlockPos offset = rotateOffset(localOffset(i), facing), target = pos.offset(offset);
            if (!level.hasChunkAt(target) || !level.getFluidState(target).isEmpty()
                    || level.getBlockEntity(target) != null) return false;
            if (context.getPlayer() != null && !context.getPlayer().mayUseItemAt(target, context.getClickedFace(), context.getItemInHand())) return false;
            BlockState cell = i == 0 ? main : extensionState(main, offset);
            if (!level.isUnobstructed(cell, target, CollisionContext.empty())) return false;
        }
        return supported(level, pos, facing);
    }

    private static boolean supported(LevelReader level, BlockPos pos, Direction facing) {
        for (int x = 0; x < 2; x++) {
            BlockPos floor = pos.offset(rotateOffset(new BlockPos(x, 0, 0), facing)).below();
            if (!level.getBlockState(floor).isFaceSturdy(level, floor, Direction.UP)) return false;
        }
        return true;
    }

    @Override protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        if(MIGRATING.get())return true;
        if(state.getValue(LEGACY))return state.getValue(PART)==Part.MAIN||findMainPos(level,pos,state)!=null;
        BlockPos main = findMainPos(level, pos, state);
        return main != null && supported(level, main, state.getValue(FACING));
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player.isShiftKeyDown()) return InteractionResult.PASS;
        BlockPos root = findMainPos(level,pos,state);
        if (root == null) return InteractionResult.PASS;
        if (!level.isClientSide && level.getBlockEntity(root) instanceof YarnCabinetBlockEntity cabinet) player.openMenu(cabinet);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        if(MIGRATING.get())return;
        if (!state.is(next.getBlock()) && state.getValue(PART) == Part.MAIN
                && level.getBlockEntity(pos) instanceof YarnCabinetBlockEntity cabinet) cabinet.dropContents();
        if(!state.is(next.getBlock())&&state.getValue(LEGACY)&&state.getValue(PART)==Part.MAIN) {
            boolean previous=MIGRATING.get();MIGRATING.set(true);
            try {
                for(int x=-1;x<=1;x++)for(int y=0;y<2;y++)for(int z=0;z<2;z++) {
                    var cell=pos.offset(rotateOffset(new BlockPos(x,y,z),state.getValue(FACING)));if(cell.equals(pos))continue;
                    var part=level.getBlockState(cell);
                    if(!part.is(this)||!part.getValue(LEGACY)||part.getValue(PART)!=Part.EXTENSION)continue;
                    boolean otherOwner=false;
                    for(int a=-1;a<=1;a++)for(int b=0;b<2;b++)for(int c=0;c<2;c++) {
                        var candidate=cell.subtract(rotateOffset(new BlockPos(a,b,c),part.getValue(FACING)));
                        var root=level.getBlockState(candidate);
                        if(!candidate.equals(pos)&&root.is(this)&&root.getValue(PART)==Part.MAIN&&root.getValue(FACING)==part.getValue(FACING))otherOwner=true;
                    }
                    if(!otherOwner)level.removeBlock(cell,false);
                }
            } finally {MIGRATING.set(previous);}
        }
        super.onRemove(state,level,pos,next,moving);
    }

    @Override public RenderShape getRenderShape(BlockState state) { return RenderShape.ENTITYBLOCK_ANIMATED; }
    @Override public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART) == Part.MAIN ? new YarnCabinetBlockEntity(pos,state) : null;
    }
}
