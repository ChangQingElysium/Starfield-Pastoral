package com.stardew.craft.block.decor;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;
import javax.annotation.Nullable;
import java.util.LinkedHashSet;
import java.util.Set;

/** A freestanding two-cell-wide notice; reading it never buys Joja membership. */
public final class JojaJoinSignBlock extends MapDecorStaticBlock implements EntityBlock {
    public static final IntegerProperty CELL=IntegerProperty.create("cell",0,3);
    public JojaJoinSignBlock(Properties properties) {
        super(properties,"stardewcraft:block/joja/join_sign_particles",0,0,2,32,24,14);
        registerDefaultState(defaultBlockState().setValue(CELL,0));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder){super.createBlockStateDefinition(builder);builder.add(CELL);}
    public static BlockPos localOffset(int cell){return new BlockPos(cell%2,cell/2,0);}
    public static BlockPos rotateOffset(BlockPos p,Direction facing){return switch(facing){
        case EAST->new BlockPos(-p.getZ(),p.getY(),p.getX());
        case SOUTH->new BlockPos(-p.getX(),p.getY(),-p.getZ());
        case WEST->new BlockPos(p.getZ(),p.getY(),-p.getX());
        default->p;
    };}
    @Override protected Set<CellOffset> localOccupiedOffsets(){var result=new LinkedHashSet<CellOffset>();for(int i=0;i<4;i++)result.add(new CellOffset(i%2,i/2,0));return result;}
    @Override protected BlockState extensionState(BlockState main,BlockPos offset){
        var facing=main.getValue(FACING);var inverse=facing==Direction.EAST?Direction.WEST:facing==Direction.WEST?Direction.EAST:facing;
        var local=rotateOffset(offset,inverse);return main.setValue(PART,Part.EXTENSION).setValue(CELL,local.getX()+2*local.getY());
    }
    @Override protected @Nullable CellOffset findOffsetForExtension(BlockGetter level,BlockPos pos,BlockState state){
        if(state.getValue(CELL)==0)return null;
        var offset=rotateOffset(localOffset(state.getValue(CELL)),state.getValue(FACING));var main=level.getBlockState(pos.subtract(offset));
        return main.is(this)&&main.getValue(PART)==Part.MAIN&&main.getValue(CELL)==0&&main.getValue(FACING)==state.getValue(FACING)?new CellOffset(offset.getX(),offset.getY(),offset.getZ()):null;
    }
    @Override public VoxelShape getShape(BlockState state,BlockGetter level,BlockPos pos,CollisionContext context){
        var offset=localOffset(state.getValue(CELL));return rotateShapeForFacing(box(0,0,2,32,24,14).move(-offset.getX(),-offset.getY(),0),state.getValue(FACING));
    }
    @Override public VoxelShape getCollisionShape(BlockState state,BlockGetter level,BlockPos pos,CollisionContext context){return Shapes.join(getShape(state,level,pos,context),Shapes.block(),BooleanOp.AND);}
    private static boolean supported(LevelReader level,BlockPos root,Direction facing){
        for(int i=0;i<2;i++){var floor=root.offset(rotateOffset(localOffset(i),facing)).below();if(!level.hasChunkAt(floor)||!level.getBlockState(floor).isFaceSturdy(level,floor,Direction.UP))return false;}return true;
    }
    @Override protected boolean canPlaceAtFacing(Level level,BlockPos root,Direction facing,BlockPlaceContext context){
        var main=defaultBlockState().setValue(FACING,facing);
        for(int i=0;i<4;i++){
            var pos=root.offset(rotateOffset(localOffset(i),facing));
            if(!level.hasChunkAt(pos)||level.isOutsideBuildHeight(pos)||!level.getWorldBorder().isWithinBounds(pos)||!level.getFluidState(pos).isEmpty()||level.getBlockEntity(pos)!=null||!level.getBlockState(pos).canBeReplaced(context))return false;
            if(context.getPlayer()!=null&&!context.getPlayer().mayUseItemAt(pos,context.getClickedFace(),context.getItemInHand()))return false;
            if(!level.isUnobstructed(main.setValue(CELL,i),pos,CollisionContext.empty()))return false;
        }
        return supported(level,root,facing);
    }
    @Override protected boolean canSurvive(BlockState state,LevelReader level,BlockPos pos){var root=findMainPos(level,pos,state);return root!=null&&supported(level,root,state.getValue(FACING));}
    @Override protected InteractionResult useWithoutItem(BlockState state,Level level,BlockPos pos,Player player,BlockHitResult hit){
        if(findMainPos(level,pos,state)==null)return InteractionResult.PASS;
        if(!level.isClientSide)player.displayClientMessage(net.minecraft.network.chat.Component.translatable("block.stardewcraft.joja_join_sign.read"),true);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
    @Override public RenderShape getRenderShape(BlockState state){return RenderShape.ENTITYBLOCK_ANIMATED;}
    @Override public @Nullable BlockEntity newBlockEntity(BlockPos pos,BlockState state){return state.getValue(PART)==Part.MAIN?new com.stardew.craft.blockentity.JojaSignBlockEntity(pos,state):null;}
}
