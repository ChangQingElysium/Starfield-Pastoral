package com.stardew.craft.block.decor;

import com.stardew.craft.port.PortItemData;
import net.minecraft.core.*;
import com.stardew.craft.port.net.minecraft.core.component.DataComponents;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import com.stardew.craft.port.net.minecraft.world.item.component.BlockItemStateProperties;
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
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.Level;
import net.minecraft.core.BlockPos;
import com.stardew.craft.port.PortBlockInteraction;
import java.util.*;

/** Three wall-mounted graphics share one item; the stand remains separate floor furniture. */
public final class JojaWallSignBlock extends Block implements EntityBlock, PortBlockInteraction {
    public enum Style implements StringRepresentable {
        STORE(3,1), FRESH(5,2), SLOGAN(6,1);
        public final int width,height;
        Style(int width,int height){this.width=width;this.height=height;}
        public int cells(){return width*height;}
        public Style next(){return values()[(ordinal()+1)%values().length];}
        @Override public String getSerializedName(){return name().toLowerCase(Locale.ROOT);}
    }
    public static final DirectionProperty FACING=BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<Style> STYLE=EnumProperty.create("style",Style.class);
    public static final IntegerProperty CELL=IntegerProperty.create("cell",0,9);
    private static final ThreadLocal<Boolean> CHANGING=ThreadLocal.withInitial(()->false);
    public JojaWallSignBlock(Properties properties){super(properties.dynamicShape());registerDefaultState(defaultBlockState().setValue(FACING,Direction.NORTH).setValue(STYLE,Style.STORE).setValue(CELL,0));}
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(FACING,STYLE,CELL);}
    public static Style itemStyle(ItemStack stack){var style=PortItemData.getOrDefault(stack, DataComponents.BLOCK_STATE,BlockItemStateProperties.EMPTY).get(STYLE);return style==null?Style.STORE:style;}
    public static void setItemStyle(ItemStack stack,Style style){PortItemData.set(stack, DataComponents.BLOCK_STATE,new BlockItemStateProperties(Map.of("style",style.getSerializedName())));}
    public static BlockPos offset(Style style,int cell){return new BlockPos(cell%style.width,cell/style.width,0);}
    public static BlockPos rotateOffset(BlockPos p,Direction facing){return JojaJoinSignBlock.rotateOffset(p,facing);}
    public static BlockPos rootOf(BlockPos pos,BlockState state){return pos.subtract(rotateOffset(offset(state.getValue(STYLE),state.getValue(CELL)),state.getValue(FACING)));}
    public @Nullable BlockPos findMainPos(BlockGetter level,BlockPos pos,BlockState state){
        var root=rootOf(pos,state);var main=level.getBlockState(root);
        return main.is(this)&&main.getValue(CELL)==0&&main.getValue(FACING)==state.getValue(FACING)&&main.getValue(STYLE)==state.getValue(STYLE)&&state.getValue(CELL)<main.getValue(STYLE).cells()?root:null;
    }
    public Set<BlockPos> positions(BlockPos root,Direction facing,Style style){var result=new LinkedHashSet<BlockPos>();for(int i=0;i<style.cells();i++)result.add(root.offset(rotateOffset(offset(style,i),facing)));return result;}
    private boolean owned(BlockGetter level,BlockPos pos,BlockPos root,Direction facing){var state=level.getBlockState(pos);return state.is(this)&&state.getValue(FACING)==facing&&root.equals(rootOf(pos,state));}
    private static VoxelShape rotated(VoxelShape shape,Direction facing){return MapDecorStaticBlock.rotateShapeForFacing(shape,facing);}
    @Override public VoxelShape getShape(BlockState state,BlockGetter level,BlockPos pos,CollisionContext context){
        var style=state.getValue(STYLE);var o=offset(style,state.getValue(CELL));
        var shape=switch(style){case STORE->box(0,3,13,48,13,16);case FRESH->box(0,3,13,80,31,16);case SLOGAN->box(0,0,15.75,96,8,16);};
        return rotated(shape.move(-o.getX(),-o.getY(),0),state.getValue(FACING));
    }
    @Override public VoxelShape getCollisionShape(BlockState state,BlockGetter level,BlockPos pos,CollisionContext context){return state.getValue(STYLE)==Style.SLOGAN?Shapes.empty():Shapes.join(getShape(state,level,pos,context),Shapes.block(),BooleanOp.AND);}
    private boolean supported(LevelReader level,BlockPos root,Direction facing,Style style){
        for(int x=0;x<style.width;x++){
            if(style==Style.FRESH&&x!=0&&x!=4)continue;
            var wall=root.offset(rotateOffset(new BlockPos(x,style==Style.FRESH?1:0,1),facing));
            if(!level.hasChunkAt(wall)||!level.getBlockState(wall).isFaceSturdy(level,wall,facing))return false;
        }return true;
    }
    private boolean fits(Level level,BlockPos root,BlockState main,@Nullable BlockPlaceContext context,@Nullable Player player){
        var facing=main.getValue(FACING);var style=main.getValue(STYLE);
        for(int i=0;i<style.cells();i++){
            var pos=root.offset(rotateOffset(offset(style,i),facing));
            if(!level.hasChunkAt(pos)||level.isOutsideBuildHeight(pos)||!level.getWorldBorder().isWithinBounds(pos))return false;
            boolean own=owned(level,pos,root,facing);var existing=level.getBlockState(pos);
            if(!level.getFluidState(pos).isEmpty()||!own&&(level.getBlockEntity(pos)!=null||!existing.isAir()))return false;
            if(player!=null&&(!player.mayBuild()||!player.mayUseItemAt(pos,facing,context==null?ItemStack.EMPTY:context.getItemInHand())))return false;
            // Existing decal cells can acquire a solid panel, so test entities even in already-owned cells.
            if(!level.isUnobstructed(main.setValue(CELL,i),pos,CollisionContext.empty()))return false;
        }
        return supported(level,root,facing,style);
    }
    @Override public @Nullable BlockState getStateForPlacement(BlockPlaceContext context){
        var face=context.getClickedFace();if(!face.getAxis().isHorizontal())return null;
        var state=defaultBlockState().setValue(FACING,face).setValue(STYLE,itemStyle(context.getItemInHand()));return fits(context.getLevel(),context.getClickedPos(),state,context,context.getPlayer())?state:null;
    }
    @Override public void setPlacedBy(Level level,BlockPos pos,BlockState state,@Nullable LivingEntity placer,ItemStack stack){
        if(!level.isClientSide&&!setStyle(level,pos,state.getValue(STYLE),placer instanceof Player p?p:null)){
            CHANGING.set(true);try{level.removeBlock(pos,false);}finally{CHANGING.set(false);}popResource(level,pos,drop(state));
        }
    }
    public boolean setStyle(Level level,BlockPos root,Style style,@Nullable Player player){
        var old=level.getBlockState(root);if(!old.is(this)||old.getValue(CELL)!=0)return false;
        if(player!=null)for(var pos:positions(root,old.getValue(FACING),old.getValue(STYLE)))if(!player.mayUseItemAt(pos,old.getValue(FACING),ItemStack.EMPTY))return false;
        var next=old.setValue(STYLE,style);if(!fits(level,root,next,null,player))return false;
        var facing=old.getValue(FACING);var before=new LinkedHashMap<BlockPos,BlockState>();
        for(var pos:positions(root,facing,old.getValue(STYLE)))if(owned(level,pos,root,facing))before.put(pos,level.getBlockState(pos));
        for(var pos:positions(root,facing,style))before.putIfAbsent(pos,level.getBlockState(pos));
        var targets=new LinkedHashMap<BlockPos,BlockState>();for(var pos:before.keySet())targets.put(pos,Blocks.AIR.defaultBlockState());
        for(int i=0;i<style.cells();i++)targets.put(root.offset(rotateOffset(offset(style,i),facing)),next.setValue(CELL,i));
        boolean success=true;boolean previous=CHANGING.get();CHANGING.set(true);
        try{for(var e:targets.entrySet())if(!level.getBlockState(e.getKey()).equals(e.getValue())&&!level.setBlock(e.getKey(),e.getValue(),2|16)){success=false;break;}
            if(!success)before.forEach((pos,state)->level.setBlock(pos,state,2|16));
        }finally{CHANGING.set(previous);}
        for(var pos:before.keySet())level.updateNeighborsAt(pos,this);return success;
    }
    @Override public boolean canSurvive(BlockState state,LevelReader level,BlockPos pos){if(CHANGING.get())return true;var root=state.getValue(CELL)==0?pos:findMainPos(level,pos,state);return root!=null&&supported(level,root,state.getValue(FACING),state.getValue(STYLE));}
    @Override public BlockState updateShape(BlockState state,Direction side,BlockState neighbor,LevelAccessor level,BlockPos pos,BlockPos other){return state.canSurvive(level,pos)?state:Blocks.AIR.defaultBlockState();}
    @Override public boolean canBeReplaced(BlockState state,Fluid fluid){return false;}
    private ItemStack drop(BlockState state){var stack=new ItemStack(this);setItemStyle(stack,state.getValue(STYLE));return stack;}
    @Override public ItemStack getCloneItemStack(net.minecraft.world.level.BlockGetter level, BlockPos pos, BlockState state){return drop(state);}
    @Override public List<ItemStack> getDrops(BlockState state,LootParams.Builder params){return state.getValue(CELL)==0?List.of(drop(state)):List.of();}
    @Override public void onRemove(BlockState state,Level level,BlockPos pos,BlockState next,boolean moving){
        if(!state.is(next.getBlock())&&!CHANGING.get()){
            var root=rootOf(pos,state);var facing=state.getValue(FACING);
            if(state.getValue(CELL)!=0){var main=level.getBlockState(root);if(main.is(this)&&main.getValue(CELL)==0&&main.getValue(STYLE)==state.getValue(STYLE)&&main.getValue(FACING)==facing){if(!level.isClientSide)popResource(level,root,drop(main));level.removeBlock(root,false);}}
            else for(var cell:positions(root,facing,state.getValue(STYLE)))if(!cell.equals(pos)&&owned(level,cell,root,facing))level.removeBlock(cell,false);
        }super.onRemove(state,level,pos,next,moving);
    }
    @Override public void playerWillDestroy(Level level,BlockPos pos,BlockState state,Player player){
        if(!level.isClientSide&&state.getValue(CELL)!=0){var root=findMainPos(level,pos,state);if(root!=null){if(!player.isCreative())popResource(level,root,drop(state));level.removeBlock(root,false);}}
        super.playerWillDestroy(level,pos,state,player);
    }
    // PORT(1.20.1): replay the 1.21 useItemOn/useWithoutItem dispatch.
    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        return PortBlockInteraction.dispatch(this, state, level, pos, player, hand, hit);
    }

    @Override public InteractionResult useWithoutItem(BlockState state,Level level,BlockPos pos,Player player,BlockHitResult hit){
        var root=findMainPos(level,pos,state);if(root==null)return InteractionResult.PASS;
        if(!level.isClientSide){
            if(player.isShiftKeyDown()&&player.getMainHandItem().isEmpty()){
                if(!setStyle(level,root,state.getValue(STYLE).next(),player))player.displayClientMessage(net.minecraft.network.chat.Component.translatable("block.stardewcraft.joja_wall_sign.blocked"),true);
            }else player.displayClientMessage(net.minecraft.network.chat.Component.translatable("block.stardewcraft.joja_wall_sign.read."+state.getValue(STYLE).getSerializedName()),true);
        }return InteractionResult.sidedSuccess(level.isClientSide);
    }
    @Override public BlockState rotate(BlockState state,Rotation r){return state.setValue(FACING,r.rotate(state.getValue(FACING)));}
    @Override public BlockState mirror(BlockState state,Mirror m){return rotate(state,m.getRotation(state.getValue(FACING)));}
    @Override public RenderShape getRenderShape(BlockState state){return RenderShape.ENTITYBLOCK_ANIMATED;}
    @Override public @Nullable BlockEntity newBlockEntity(BlockPos pos,BlockState state){return state.getValue(CELL)==0?new com.stardew.craft.blockentity.JojaSignBlockEntity(pos,state):null;}
}
