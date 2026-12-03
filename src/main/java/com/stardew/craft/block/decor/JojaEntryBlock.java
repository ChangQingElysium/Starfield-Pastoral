package com.stardew.craft.block.decor;

import net.minecraft.core.*;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;
import javax.annotation.Nullable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.Level;
import net.minecraft.core.BlockPos;
import com.stardew.craft.port.PortBlockInteraction;
import java.util.*;

/** One paired door, occupying four cells in either state, with a passable open centre. */
public final class JojaEntryBlock extends Block implements EntityBlock, PortBlockInteraction {
    public static final DirectionProperty FACING=BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty OPEN=BlockStateProperties.OPEN,POWERED=BlockStateProperties.POWERED;
    public static final IntegerProperty CELL=IntegerProperty.create("cell",0,3);
    private static final ThreadLocal<Boolean> CHANGING=ThreadLocal.withInitial(()->false);
    private static final VoxelShape CLOSED=box(0,0,0,32,32,5.5);
    private static final VoxelShape OPEN_SHAPE=Shapes.or(box(0,0,1.5,1,31,4.5),box(31,0,1.5,32,31,4.5),box(0,31,1.5,32,32,4.5),box(1,0,1.5,31,1,4.5),box(.5,1,2,6,31,15.75),box(26,1,2,31.5,31,15.75));
    public JojaEntryBlock(Properties properties){super(properties.dynamicShape());registerDefaultState(defaultBlockState().setValue(FACING,Direction.NORTH).setValue(OPEN,false).setValue(POWERED,false).setValue(CELL,0));}
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(FACING,OPEN,POWERED,CELL);}
    public static BlockPos offset(int i){return new BlockPos(i%2,i/2,0);}
    public static BlockPos rotateOffset(BlockPos p,Direction f){return JojaJoinSignBlock.rotateOffset(p,f);}
    public static BlockPos rootOf(BlockPos p,BlockState s){return p.subtract(rotateOffset(offset(s.getValue(CELL)),s.getValue(FACING)));}
    public @Nullable BlockPos findMainPos(BlockGetter level,BlockPos pos,BlockState state){var root=rootOf(pos,state);var main=level.getBlockState(root);return main.is(this)&&main.getValue(CELL)==0&&main.getValue(FACING)==state.getValue(FACING)?root:null;}
    public Set<BlockPos> positions(BlockPos root,Direction f,boolean open){var out=new LinkedHashSet<BlockPos>();for(int i=0;i<4;i++)out.add(root.offset(rotateOffset(offset(i),f)));return out;}
    private boolean owned(BlockGetter level,BlockPos p,BlockPos root,Direction f){var s=level.getBlockState(p);return s.is(this)&&s.getValue(FACING)==f&&root.equals(rootOf(p,s));}
    @Override public VoxelShape getShape(BlockState s,BlockGetter l,BlockPos p,CollisionContext c){var o=offset(s.getValue(CELL));return MapDecorStaticBlock.rotateShapeForFacing((s.getValue(OPEN)?OPEN_SHAPE:CLOSED).move(-o.getX(),-o.getY(),-o.getZ()),s.getValue(FACING));}
    @Override public VoxelShape getCollisionShape(BlockState s,BlockGetter l,BlockPos p,CollisionContext c){return Shapes.join(getShape(s,l,p,c),Shapes.block(),BooleanOp.AND);}
    public net.minecraft.world.phys.AABB renderBounds(BlockState s,BlockPos p){return MapDecorStaticBlock.rotateShapeForFacing(box(0,0,0,32,32,s.getValue(OPEN)?16:5.5),s.getValue(FACING)).bounds().move(p);}
    private boolean supported(LevelReader level,BlockPos root,Direction f){for(int i=0;i<2;i++){var p=root.offset(rotateOffset(offset(i),f)).below();if(!level.hasChunkAt(p)||!level.getBlockState(p).isFaceSturdy(level,p,Direction.UP))return false;}return true;}
    private boolean fits(Level level,BlockPos root,BlockState next,@Nullable Player player){
        var f=next.getValue(FACING);for(int i=0;i<4;i++){
            var p=root.offset(rotateOffset(offset(i),f));if(!level.hasChunkAt(p)||level.isOutsideBuildHeight(p)||!level.getWorldBorder().isWithinBounds(p))return false;
            if(!owned(level,p,root,f)&&(!level.isEmptyBlock(p)||level.getBlockEntity(p)!=null)||!level.getFluidState(p).isEmpty())return false;
            if(player!=null&&(!player.mayBuild()||!player.mayUseItemAt(p,Direction.UP,player.getMainHandItem())))return false;
            if(!level.isUnobstructed(next.setValue(CELL,i),p,CollisionContext.empty()))return false;
        }return supported(level,root,f);
    }
    @Override public @Nullable BlockState getStateForPlacement(BlockPlaceContext context){var s=defaultBlockState().setValue(FACING,context.getHorizontalDirection().getOpposite());return fits(context.getLevel(),context.getClickedPos(),s,context.getPlayer())?s:null;}
    @Override public void setPlacedBy(Level level,BlockPos root,BlockState state,@Nullable net.minecraft.world.entity.LivingEntity placer,ItemStack stack){
        if(level.isClientSide)return;
        if(!change(level,root,false,placer instanceof Player p?p:null,false)){boolean prev=CHANGING.get();CHANGING.set(true);try{level.removeBlock(root,false);}finally{CHANGING.set(prev);}popResource(level,root,new ItemStack(this));}
        else level.scheduleTick(root,this,1);
    }
    public boolean setOpen(Level level,BlockPos root,boolean open,@Nullable Player player){return change(level,root,open,player,true);}
    private boolean change(Level level,BlockPos root,boolean open,@Nullable Player player,boolean checkSweep){
        var old=level.getBlockState(root);if(!old.is(this)||old.getValue(CELL)!=0)return false;var f=old.getValue(FACING);var next=old.setValue(OPEN,open);
        if(!fits(level,root,next,player))return false;
        if(checkSweep&&open!=old.getValue(OPEN)){
            // Check the whole swing, not just the final leaf pose, in either direction.
            var sweep=MapDecorStaticBlock.rotateShapeForFacing(box(.5,1,0,31.5,31,16),f).move(root.getX(),root.getY(),root.getZ());
            if(!level.isUnobstructed(null,sweep))return false;
        }
        var before=new LinkedHashMap<BlockPos,BlockState>();for(var p:positions(root,f,old.getValue(OPEN)))if(owned(level,p,root,f))before.put(p,level.getBlockState(p));for(var p:positions(root,f,open))before.putIfAbsent(p,level.getBlockState(p));
        var targets=new LinkedHashMap<BlockPos,BlockState>();for(var p:before.keySet())targets.put(p,Blocks.AIR.defaultBlockState());for(int i=0;i<4;i++)targets.put(root.offset(rotateOffset(offset(i),f)),next.setValue(CELL,i));
        boolean success=true,previous=CHANGING.get();CHANGING.set(true);
        try{for(var e:targets.entrySet())if(!level.getBlockState(e.getKey()).equals(e.getValue())&&!level.setBlock(e.getKey(),e.getValue(),2|16)){success=false;break;}if(!success)before.forEach((p,s)->level.setBlock(p,s,2|16));}finally{CHANGING.set(previous);}
        for(var p:before.keySet())level.updateNeighborsAt(p,this);
        if(success&&open!=old.getValue(OPEN))level.playSound(null,root,open?SoundEvents.IRON_DOOR_OPEN:SoundEvents.IRON_DOOR_CLOSE,SoundSource.BLOCKS,.7F,1F);return success;
    }
    private void redstone(Level level,BlockPos root){
        if(level.isClientSide||CHANGING.get())return;var s=level.getBlockState(root);if(!s.is(this)||s.getValue(CELL)!=0)return;
        boolean powered=false;for(var p:positions(root,s.getValue(FACING),s.getValue(OPEN)))if(level.hasNeighborSignal(p)){powered=true;break;}
        if(powered==s.getValue(POWERED))return;
        if(!setOpen(level,root,powered,null)){level.scheduleTick(root,this,5);return;}
        boolean previous=CHANGING.get();CHANGING.set(true);try{for(var p:positions(root,s.getValue(FACING),powered)){var state=level.getBlockState(p);if(owned(level,p,root,s.getValue(FACING)))level.setBlock(p,state.setValue(POWERED,powered),2|16);}}finally{CHANGING.set(previous);}
    }
    @Override public void neighborChanged(BlockState s,Level level,BlockPos p,Block neighbor,BlockPos other,boolean moving){var root=findMainPos(level,p,s);if(root!=null&&!CHANGING.get()&&!level.isClientSide)level.scheduleTick(root,this,1);}
    @Override public void tick(BlockState s,net.minecraft.server.level.ServerLevel l,BlockPos p,net.minecraft.util.RandomSource r){if(s.getValue(CELL)==0)redstone(l,p);}
    @Override public boolean canSurvive(BlockState s,LevelReader l,BlockPos p){if(CHANGING.get())return true;var root=s.getValue(CELL)==0?p:findMainPos(l,p,s);return root!=null&&supported(l,root,s.getValue(FACING));}
    @Override public BlockState updateShape(BlockState s,Direction f,BlockState n,LevelAccessor l,BlockPos p,BlockPos other){return s.canSurvive(l,p)?s:Blocks.AIR.defaultBlockState();}
    @Override public boolean canBeReplaced(BlockState s,Fluid f){return false;}
    @Override public List<ItemStack> getDrops(BlockState s,LootParams.Builder p){return s.getValue(CELL)==0?List.of(new ItemStack(this)):List.of();}
    @Override public void onRemove(BlockState s,Level l,BlockPos p,BlockState next,boolean moving){if(!s.is(next.getBlock())&&!CHANGING.get()){
        var root=rootOf(p,s);var f=s.getValue(FACING);if(s.getValue(CELL)!=0){var main=l.getBlockState(root);if(main.is(this)&&main.getValue(CELL)==0&&main.getValue(FACING)==f){if(!l.isClientSide)popResource(l,root,new ItemStack(this));l.removeBlock(root,false);}}
        else for(var c:positions(root,f,s.getValue(OPEN)))if(!c.equals(p)&&owned(l,c,root,f))l.removeBlock(c,false);
    }super.onRemove(s,l,p,next,moving);}
    // PORT(1.20.1): replay the 1.21 useItemOn/useWithoutItem dispatch.
    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        return PortBlockInteraction.dispatch(this, state, level, pos, player, hand, hit);
    }

    @Override public void playerWillDestroy(Level l,BlockPos p,BlockState s,Player player){if(!l.isClientSide&&s.getValue(CELL)!=0){var root=findMainPos(l,p,s);if(root!=null){if(!player.isCreative())popResource(l,root,new ItemStack(this));l.removeBlock(root,false);}}super.playerWillDestroy(l,p,s,player);}
    @Override public InteractionResult useWithoutItem(BlockState s,Level l,BlockPos p,Player player,BlockHitResult hit){if(!player.mayBuild())return InteractionResult.PASS;var root=findMainPos(l,p,s);if(root==null)return InteractionResult.PASS;if(!l.isClientSide&&!setOpen(l,root,!s.getValue(OPEN),player))player.displayClientMessage(net.minecraft.network.chat.Component.translatable("block.stardewcraft.joja_entry.blocked"),true);return InteractionResult.sidedSuccess(l.isClientSide);}
    @Override public BlockState rotate(BlockState s,Rotation r){return s.setValue(FACING,r.rotate(s.getValue(FACING)));}
    @Override public BlockState mirror(BlockState s,Mirror m){return rotate(s,m.getRotation(s.getValue(FACING)));}
    @Override public RenderShape getRenderShape(BlockState s){return RenderShape.ENTITYBLOCK_ANIMATED;}
    @Override public @Nullable BlockEntity newBlockEntity(BlockPos p,BlockState s){return s.getValue(CELL)==0?new com.stardew.craft.blockentity.JojaEntryBlockEntity(p,s):null;}
}
