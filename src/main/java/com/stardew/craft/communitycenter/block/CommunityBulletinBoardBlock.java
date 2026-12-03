package com.stardew.craft.communitycenter.block;

import com.stardew.craft.blockentity.ModBlockEntities;
import com.stardew.craft.communitycenter.state.CommunityCenterProgress;
import com.stardew.craft.communitycenter.state.CommunityCenterSavedData;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.interior.PlayerInteriorAllocator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;
import javax.annotation.Nullable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.Level;
import com.stardew.craft.port.PortBlockInteraction;
import java.util.*;

/** Wall furniture whose attached bundle panel belongs to its containing Community Center. */
public final class CommunityBulletinBoardBlock extends Block implements EntityBlock, PortBlockInteraction {
    public enum Phase implements StringRepresentable {
        RUINED("ruined"), TASK("task"), RESTORED("restored");
        private final String name;
        Phase(String name) { this.name=name; }
        @Override public String getSerializedName() { return name; }
        public int cells() { return this==RESTORED?6:9; }
    }
    public static final DirectionProperty FACING=BlockStateProperties.HORIZONTAL_FACING;
    public static final IntegerProperty CELL=IntegerProperty.create("cell",0,8);
    public static final EnumProperty<Phase> PHASE=EnumProperty.create("phase",Phase.class);
    public static final int ROOT=1;
    private static final ThreadLocal<Boolean> CHANGING=ThreadLocal.withInitial(()->false);

    public CommunityBulletinBoardBlock(Properties properties) {
        super(properties.dynamicShape().pushReaction(PushReaction.BLOCK));
        registerDefaultState(defaultBlockState().setValue(FACING,Direction.NORTH).setValue(CELL,ROOT).setValue(PHASE,Phase.RESTORED));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder) { builder.add(FACING,CELL,PHASE); }
    @Override public BlockState rotate(BlockState state,Rotation rotation) { return state.setValue(FACING,rotation.rotate(state.getValue(FACING))); }
    @Override public BlockState mirror(BlockState state,Mirror mirror) { return rotate(state,mirror.getRotation(state.getValue(FACING))); }
    public static BlockPos localOffset(int cell) { return new BlockPos(cell%3-1,cell/3,0); }
    public static BlockPos rotateOffset(BlockPos p,Direction facing) {
        return switch(facing) {
            case EAST->new BlockPos(-p.getZ(),p.getY(),p.getX());
            case SOUTH->new BlockPos(-p.getX(),p.getY(),-p.getZ());
            case WEST->new BlockPos(p.getZ(),p.getY(),-p.getX());
            default->p;
        };
    }
    public static BlockPos rootOf(BlockPos pos,BlockState state) { return pos.subtract(rotateOffset(localOffset(state.getValue(CELL)),state.getValue(FACING))); }
    public @Nullable BlockPos findMainPos(BlockGetter level,BlockPos pos,BlockState state) {
        var root=rootOf(pos,state);var main=level.getBlockState(root);
        return main.is(this)&&main.getValue(CELL)==ROOT&&main.getValue(FACING)==state.getValue(FACING)?root:null;
    }
    public List<BlockPos> placementPositions(BlockPos root,Direction facing,Phase phase) {
        var cells=new ArrayList<BlockPos>();cells.add(root);
        for(int i=0;i<phase.cells();i++)if(i!=ROOT)cells.add(root.offset(rotateOffset(localOffset(i),facing)));
        return List.copyOf(cells);
    }
    private static VoxelShape rotated(VoxelShape shape,Direction facing) {
        var boxes=new ArrayList<VoxelShape>();
        shape.forAllBoxes((a,b,c,d,e,f)->boxes.add(switch(facing) {
            case EAST->Shapes.box(1-f,b,a,1-c,e,d);
            case SOUTH->Shapes.box(1-d,b,1-f,1-a,e,1-c);
            case WEST->Shapes.box(c,b,1-d,f,e,1-a);
            default->Shapes.box(a,b,c,d,e,f);
        }));
        VoxelShape result=Shapes.empty();for(var box:boxes)result=Shapes.or(result,box);return result;
    }
    private VoxelShape localShape(BlockState state) {
        var offset=localOffset(state.getValue(CELL));
        return Block.box(-14,0,12,30,state.getValue(PHASE)==Phase.RESTORED?30:38,16).move(-offset.getX(),-offset.getY(),0);
    }
    @Override public VoxelShape getShape(BlockState state,BlockGetter level,BlockPos pos,CollisionContext context) { return rotated(localShape(state),state.getValue(FACING)); }
    public VoxelShape markerShape(BlockState state) {
        var offset=localOffset(state.getValue(CELL));
        return rotated(Block.box(0,7,12,16,23,14).move(-offset.getX(),-offset.getY(),0),state.getValue(FACING));
    }
    @Override public VoxelShape getCollisionShape(BlockState state,BlockGetter level,BlockPos pos,CollisionContext context) {
        return rotated(Shapes.join(localShape(state),Shapes.block(),BooleanOp.AND),state.getValue(FACING));
    }
    private boolean supported(LevelReader level,BlockPos root,Direction facing) {
        // The whole backing lies against a 3x2 wall; the title is supported by the board itself.
        for(int i=0;i<6;i++) {
            var wall=root.offset(rotateOffset(localOffset(i),facing)).relative(facing.getOpposite());
            if(level.isOutsideBuildHeight(wall)||!level.hasChunkAt(wall)||!level.getBlockState(wall).isFaceSturdy(level,wall,facing))return false;
        }
        return true;
    }
    public static @Nullable UUID owner(ServerLevel level,BlockPos root) {
        return level.dimension()==ModDimensions.STARDEW_VALLEY?PlayerInteriorAllocator.get(level).findCCOwner(root):null;
    }
    public static Phase phaseForOwner(ServerLevel level,@Nullable UUID owner) {
        if(owner==null)return Phase.RESTORED;
        if(CommunityCenterSavedData.get(level).isAreaComplete(owner,5)) {
            return com.stardew.craft.communitycenter.cutscene.AreaRestoreCutscene.waitingToRestoreArea(
                    level, com.stardew.craft.communitycenter.state.CommunityCenterOwnership.key(owner), 5)
                    ? Phase.TASK : Phase.RESTORED;
        }
        return CommunityCenterProgress.shouldNoteAppearInArea(5,owner)?Phase.TASK:Phase.RUINED;
    }
    private boolean fits(Level level,BlockPos root,BlockState main,@Nullable BlockPlaceContext context) {
        var facing=main.getValue(FACING);
        if(!supported(level,root,facing))return false;
        for(int i=0;i<main.getValue(PHASE).cells();i++) {
            var target=root.offset(rotateOffset(localOffset(i),facing));
            if(level.isOutsideBuildHeight(target)||!level.getWorldBorder().isWithinBounds(target)||!level.hasChunkAt(target))return false;
            var old=level.getBlockState(target);
            boolean owned=old.is(this)&&root.equals(rootOf(target,old))&&old.getValue(FACING)==facing;
            if(!level.getFluidState(target).isEmpty()||(!owned&&level.getBlockEntity(target)!=null))return false;
            if(!owned&&!(context==null?old.isAir():old.canBeReplaced(context)))return false;
            if(context!=null&&context.getPlayer()!=null&&!context.getPlayer().mayUseItemAt(target,context.getClickedFace(),context.getItemInHand()))return false;
            if(!owned&&!level.isUnobstructed(main.setValue(CELL,i),target,CollisionContext.empty()))return false;
        }
        return true;
    }
    @Override public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction face=context.getClickedFace();if(!face.getAxis().isHorizontal())return null;
        var level=context.getLevel();var pos=context.getClickedPos();
        Phase phase=level instanceof ServerLevel sl?phaseForOwner(sl,owner(sl,pos)):Phase.RESTORED;
        var state=defaultBlockState().setValue(FACING,face).setValue(PHASE,phase);
        return fits(level,pos,state,context)?state:null;
    }
    @Override public void setPlacedBy(Level level,BlockPos pos,BlockState state,@Nullable LivingEntity placer,ItemStack stack) {
        if(!level.isClientSide&&!setPhase(level,pos,state.getValue(PHASE))) {
            level.removeBlock(pos,false);popResource(level,pos,new ItemStack(this));
        }
    }

    public boolean installRestored(ServerLevel level, BlockPos root, Direction facing) {
        var previous = level.getBlockState(root);
        if (previous.is(this) && previous.getValue(CELL) == ROOT && previous.getValue(FACING) == facing)
            return setPhase(level, root, Phase.RESTORED);
        var restored = defaultBlockState().setValue(FACING, facing).setValue(PHASE, Phase.RESTORED);
        if (!fits(level, root, restored, null) || !level.setBlock(root, restored, 2 | 16)) return false;
        if (setPhase(level, root, Phase.RESTORED)) return true;
        level.setBlockAndUpdate(root, previous);
        return false;
    }

    /** Expand/shrink atomically; a player's newly occupied cell is never overwritten by a progress update. */
    public boolean setPhase(Level level,BlockPos root,Phase phase) {
        var previousRoot=level.getBlockState(root);
        if(!previousRoot.is(this)||previousRoot.getValue(CELL)!=ROOT)return false;
        var next=previousRoot.setValue(PHASE,phase);if(!fits(level,root,next,null))return false;
        var facing=next.getValue(FACING);var before=new LinkedHashMap<BlockPos,BlockState>();
        for(int i=0;i<9;i++) {
            var pos=root.offset(rotateOffset(localOffset(i),facing));var old=level.getBlockState(pos);
            if(i<phase.cells()||(old.is(this)&&root.equals(rootOf(pos,old))))before.put(pos,old);
        }
        boolean success=true;boolean changing=CHANGING.get();CHANGING.set(true);
        try {
            for(var entry:before.entrySet()) {
                var pos=entry.getKey();int index=-1;
                for(int i=0;i<phase.cells();i++)if(pos.equals(root.offset(rotateOffset(localOffset(i),facing))))index=i;
                var value=index<0?Blocks.AIR.defaultBlockState():next.setValue(CELL,index);
                if(!level.getBlockState(pos).equals(value)&&!level.setBlock(pos,value,2|16)) { success=false;break; }
            }
            if(!success)before.forEach((pos,state)->level.setBlock(pos,state,2|16));
        } finally { CHANGING.set(changing); }
        for(var pos:before.keySet())level.updateNeighborsAt(pos,this);
        return success;
    }
    @Override public boolean canSurvive(BlockState state,LevelReader level,BlockPos pos) {
        if(CHANGING.get())return true;
        var root=rootOf(pos,state);
        if(state.getValue(CELL)!=ROOT) {
            var main=level.getBlockState(root);
            if(!main.is(this)||main.getValue(CELL)!=ROOT||main.getValue(FACING)!=state.getValue(FACING)
                    ||state.getValue(CELL)>=main.getValue(PHASE).cells())return false;
        }
        return supported(level,root,state.getValue(FACING));
    }
    @Override public BlockState updateShape(BlockState state,Direction side,BlockState neighbor,LevelAccessor level,BlockPos pos,BlockPos other) {
        return state.canSurvive(level,pos)?state:Blocks.AIR.defaultBlockState();
    }
    @Override public boolean canBeReplaced(BlockState state,Fluid fluid) { return false; }
    @Override public List<ItemStack> getDrops(BlockState state,LootParams.Builder params) { return state.getValue(CELL)==ROOT?List.of(new ItemStack(this)):List.of(); }
    @Override public void onRemove(BlockState state,Level level,BlockPos pos,BlockState next,boolean moving) {
        if(!state.is(next.getBlock())&&!CHANGING.get()) {
            var root=rootOf(pos,state);var facing=state.getValue(FACING);
            if(state.getValue(CELL)!=ROOT) {
                var main=level.getBlockState(root);
                if(main.is(this)&&main.getValue(CELL)==ROOT&&main.getValue(FACING)==facing) {
                    if(!level.isClientSide)popResource(level,root,new ItemStack(this));level.removeBlock(root,false);
                }
            } else for(int i=0;i<9;i++)if(i!=ROOT) {
                var cell=root.offset(rotateOffset(localOffset(i),facing));var other=level.getBlockState(cell);
                if(other.is(this)&&root.equals(rootOf(cell,other))&&other.getValue(FACING)==facing)level.removeBlock(cell,false);
            }
        }
        super.onRemove(state,level,pos,next,moving);
    }
    @Override public void playerWillDestroy(Level level,BlockPos pos,BlockState state,Player player) {
        if(!level.isClientSide&&state.getValue(CELL)!=ROOT) {
            var root=findMainPos(level,pos,state);
            if(root!=null) { if(!player.isCreative())popResource(level,root,new ItemStack(this));level.removeBlock(root,false); }
        }
        super.playerWillDestroy(level,pos,state,player);
    }
    // PORT(1.20.1): replay the 1.21 useItemOn/useWithoutItem dispatch.
    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        return PortBlockInteraction.dispatch(this, state, level, pos, player, hand, hit);
    }

    @Override public InteractionResult useWithoutItem(BlockState state,Level level,BlockPos pos,Player player,BlockHitResult hit) {
        if(player.isShiftKeyDown()||!player.getMainHandItem().isEmpty())return InteractionResult.PASS;
        var root=findMainPos(level,pos,state);if(root==null||state.getValue(PHASE)!=Phase.TASK)return InteractionResult.PASS;
        if(level instanceof ServerLevel sl) {
            UUID owner=owner(sl,root);
            if(owner==null||!com.stardew.craft.communitycenter.state.CommunityCenterOwnership.shares(player.getUUID(),owner)
                    ||CommunityCenterSavedData.get(sl).isAreaComplete(owner,5)||phaseForOwner(sl,owner)!=Phase.TASK)return InteractionResult.PASS;
        }
        return JunimoNoteBlock.openBundle(level,player,5);
    }
    @Override public int getLightEmission(BlockState state,BlockGetter level,BlockPos pos) {
        return state.getValue(PHASE)==Phase.TASK&&(state.getValue(CELL)==1||state.getValue(CELL)==4)?10:0;
    }
    @Override public RenderShape getRenderShape(BlockState state) { return RenderShape.ENTITYBLOCK_ANIMATED; }
    @Override public @Nullable BlockEntity newBlockEntity(BlockPos pos,BlockState state) { return state.getValue(CELL)==ROOT?new CommunityBulletinBoardBlockEntity(pos,state):null; }
    @Override public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level,BlockState state,BlockEntityType<T> type) {
        return level.isClientSide||type!=ModBlockEntities.COMMUNITY_BULLETIN_BOARD.get()?null:(world,pos,blockState,be)->CommunityBulletinBoardBlockEntity.serverTick((ServerLevel)world,pos,blockState,(CommunityBulletinBoardBlockEntity)be);
    }
}
