package com.stardew.craft.block.decor;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.blockentity.JojaShelfBlockEntity;
import com.stardew.craft.item.ModItems;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;
import javax.annotation.Nullable;
import java.util.*;

/** One three-cell-long rack. Legacy filled racks are display presets, never free inventory. */
public final class JojaShelfBlock extends MapDecorStaticBlock implements EntityBlock {
    public static final IntegerProperty CELL=IntegerProperty.create("cell",0,5);
    public static final IntegerProperty DISPLAY=IntegerProperty.create("display",0,2);
    public static final BooleanProperty LEGACY=BooleanProperty.create("legacy");
    private static final ThreadLocal<Boolean> CHANGING=ThreadLocal.withInitial(()->false);
    private static final BlockPos[] OFFSETS={new BlockPos(0,0,0),new BlockPos(0,0,-1),new BlockPos(0,0,1),new BlockPos(0,1,0),new BlockPos(0,1,-1),new BlockPos(0,1,1)};
    public JojaShelfBlock(Properties properties,int oldDisplay){
        super(properties.pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK),"stardewcraft:decor/common/supermarket_shelf_"+oldDisplay,0,0,-16,16,25,32,true);
        registerDefaultState(defaultBlockState().setValue(CELL,0).setValue(DISPLAY,oldDisplay).setValue(LEGACY,true));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){super.createBlockStateDefinition(b);b.add(CELL,DISPLAY,LEGACY);}
    public static BlockPos offset(int i){return OFFSETS[i];}
    public static BlockPos rotated(BlockPos p,Direction f){return JojaJoinSignBlock.rotateOffset(p,f);}
    public static BlockPos rootOf(BlockPos p,BlockState s){return p.subtract(rotated(offset(s.getValue(CELL)),s.getValue(FACING)));}
    private List<BlockPos> oldOwners(BlockGetter level,BlockPos pos,BlockState s){var roots=new ArrayList<BlockPos>();for(var o:OFFSETS){var root=pos.subtract(rotated(o,s.getValue(FACING)));var main=level.getBlockState(root);if(main.is(this)&&main.getValue(PART)==Part.MAIN&&main.getValue(FACING)==s.getValue(FACING))roots.add(root);}return roots;}
    @Override public @Nullable BlockPos findMainPos(BlockGetter l,BlockPos p,BlockState s){
        if(CHANGING.get())return null;
        if(s.getValue(PART)==Part.MAIN)return p;
        if(s.getValue(LEGACY)){var owners=oldOwners(l,p,s);return owners.size()==1?com.stardew.craft.port.PortJava.getFirst(owners):null;}
        var root=rootOf(p,s);var m=l.getBlockState(root);return m.is(this)&&m.getValue(PART)==Part.MAIN&&m.getValue(FACING)==s.getValue(FACING)?root:null;
    }
    private boolean owned(BlockGetter l,BlockPos p,BlockPos root,BlockState main){var s=l.getBlockState(p);if(!s.is(this)||s.getValue(FACING)!=main.getValue(FACING))return false;if(p.equals(root))return s.getValue(PART)==Part.MAIN;if(s.getValue(PART)!=Part.EXTENSION)return false;if(!s.getValue(LEGACY))return root.equals(rootOf(p,s));var others=oldOwners(l,p,s);return others.stream().allMatch(root::equals);}
    @Override public VoxelShape getShape(BlockState s,BlockGetter l,BlockPos p,CollisionContext c){if(!s.getValue(LEGACY)){var o=offset(s.getValue(CELL));return rotateShapeForFacing(box(0,0,-16,16,25,32).move(-o.getX(),-o.getY(),-o.getZ()),s.getValue(FACING));}var root=findMainPos(l,p,s);if(root==null)return Shapes.empty();return rotateShapeForFacing(box(0,0,-16,16,25,32),s.getValue(FACING)).move(root.getX()-p.getX(),root.getY()-p.getY(),root.getZ()-p.getZ());}
    @Override public VoxelShape getCollisionShape(BlockState s,BlockGetter l,BlockPos p,CollisionContext c){
        if(c instanceof EntityCollisionContext ec&&ec.getEntity() instanceof com.stardew.craft.entity.npc.StardewNpcEntity)return Shapes.empty();
        // Placement queries include cells which do not exist yet; compute their declared local shape directly.
        if(!s.getValue(LEGACY)){var o=offset(s.getValue(CELL));return Shapes.join(rotateShapeForFacing(box(0,0,-16,16,25,32).move(-o.getX(),-o.getY(),-o.getZ()),s.getValue(FACING)),Shapes.block(),BooleanOp.AND);}
        return Shapes.join(getShape(s,l,p,c),Shapes.block(),BooleanOp.AND);
    }
    public net.minecraft.world.phys.AABB renderBounds(BlockState s,BlockPos p){return rotateShapeForFacing(box(0,0,-16,16,25,32),s.getValue(FACING)).bounds().move(p);}
    private boolean supported(LevelReader l,BlockPos root,Direction f){for(int z=-1;z<=1;z++){var p=root.offset(rotated(new BlockPos(0,0,z),f)).below();if(!l.hasChunkAt(p)||!l.getBlockState(p).isFaceSturdy(l,p,Direction.UP))return false;}return true;}
    private BlockState cellState(BlockState main,int i){return main.setValue(LEGACY,false).setValue(CELL,i).setValue(PART,i==0?Part.MAIN:Part.EXTENSION);}
    private boolean fits(Level l,BlockPos root,BlockState main,@Nullable Player player,boolean existing){
        if(!supported(l,root,main.getValue(FACING)))return false;
        for(int i=0;i<6;i++){var p=root.offset(rotated(offset(i),main.getValue(FACING)));if(!l.hasChunkAt(p)||l.isOutsideBuildHeight(p)||!l.getWorldBorder().isWithinBounds(p)||!l.getFluidState(p).isEmpty())return false;
            boolean own=existing&&owned(l,p,root,main);
            if(!own&&(!l.isEmptyBlock(p)||l.getBlockEntity(p)!=null))return false;
            if(player!=null&&(!player.mayBuild()||!player.mayUseItemAt(p,Direction.UP,player.getMainHandItem())))return false;
            if(!l.isUnobstructed(cellState(main,i),p,CollisionContext.empty()))return false;
        }return true;
    }
    @Override public @Nullable BlockState getStateForPlacement(BlockPlaceContext c){var s=defaultBlockState().setValue(LEGACY,false).setValue(DISPLAY,0).setValue(FACING,c.getHorizontalDirection().getOpposite());return fits(c.getLevel(),c.getClickedPos(),s,c.getPlayer(),false)?s:null;}
    @Override public void setPlacedBy(Level l,BlockPos p,BlockState s,@Nullable net.minecraft.world.entity.LivingEntity placer,ItemStack stack){if(l.isClientSide)return;if(!assemble(l,p,s,placer instanceof Player player?player:null)){boolean prev=CHANGING.get();CHANGING.set(true);try{l.removeBlock(p,false);}finally{CHANGING.set(prev);}popResource(l,p,drop(s));}}
    private boolean assemble(Level l,BlockPos root,BlockState main,@Nullable Player player){
        if(!fits(l,root,main,player,true))return false;
        var before=new LinkedHashMap<BlockPos,BlockState>();for(var o:OFFSETS){var p=root.offset(rotated(o,main.getValue(FACING)));before.put(p,l.getBlockState(p));}
        boolean prev=CHANGING.get(),ok=true;CHANGING.set(true);
        try{for(int i=0;i<6;i++){var p=root.offset(rotated(offset(i),main.getValue(FACING)));var next=cellState(main,i);if(!l.getBlockState(p).equals(next)&&!l.setBlock(p,next,2|16)){ok=false;break;}}if(!ok)before.forEach((p,s)->l.setBlock(p,s,2|16));}finally{CHANGING.set(prev);}
        for(var p:before.keySet())l.updateNeighborsAt(p,this);return ok;
    }
    public boolean upgradeLegacy(Level l,BlockPos p){var s=l.getBlockState(p);return s.is(this)&&(!s.getValue(LEGACY)||assemble(l,p,s,null));}
    @Override public void tick(BlockState s,net.minecraft.server.level.ServerLevel l,BlockPos p,net.minecraft.util.RandomSource r){if(s.getValue(PART)==Part.MAIN&&s.getValue(LEGACY)&&!upgradeLegacy(l,p))l.scheduleTick(p,this,20);}
    @Override public boolean canSurvive(BlockState s,LevelReader l,BlockPos p){if(CHANGING.get())return true;if(s.getValue(LEGACY))return s.getValue(PART)==Part.MAIN||findMainPos(l,p,s)!=null;var root=findMainPos(l,p,s);return root!=null&&supported(l,root,s.getValue(FACING));}
    /** Static legacy packages are scenery. First use converts to an empty real inventory. */
    public boolean activateStorage(Level l,BlockPos root,@Nullable Player player){var s=l.getBlockState(root);if(!s.is(this))return false;if(!s.getValue(LEGACY)&&s.getValue(DISPLAY)==0)return true;return assemble(l,root,s.setValue(DISPLAY,0),player);}
    /** Load surfaces of the current rack, in block coordinates; shared with item rendering. */
    public static double shelfFloor(int row){return switch(row){case 0->2/16.0;case 1->10/16.0;case 2->18/16.0;default->throw new IllegalArgumentException("Unknown shelf row: "+row);};}
    public static int slotAt(BlockPos root,BlockState state,net.minecraft.world.phys.Vec3 hit){
        double x=hit.x-root.getX()-.5,z=hit.z-root.getZ()-.5;
        double localX,localZ;switch(state.getValue(FACING)){case EAST->{localX=z;localZ=-x;}case SOUTH->{localX=-x;localZ=-z;}case WEST->{localX=-z;localZ=x;}default->{localX=x;localZ=z;}}
        // Split between the load surfaces so clicking a tray's folded front lip selects that tray.
        double y=hit.y-root.getY();int row=y<(shelfFloor(0)+shelfFloor(1))/2?0:y<(shelfFloor(1)+shelfFloor(2))/2?1:2;int bay=Math.max(0,Math.min(2,(int)Math.floor(localZ+1.5)));return (localX<0?0:9)+row*3+bay;
    }
    @Override public com.stardew.craft.port.net.minecraft.world.ItemInteractionResult useItemOn(ItemStack stack,BlockState s,Level l,BlockPos p,Player player,net.minecraft.world.InteractionHand hand,BlockHitResult hit){
        if(!player.mayBuild()||stack.isEmpty())return com.stardew.craft.port.net.minecraft.world.ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        var root=findMainPos(l,p,s);if(root==null)return com.stardew.craft.port.net.minecraft.world.ItemInteractionResult.FAIL;
        if(!l.isClientSide){if(!activateStorage(l,root,player)||!(l.getBlockEntity(root)instanceof JojaShelfBlockEntity be))return com.stardew.craft.port.net.minecraft.world.ItemInteractionResult.FAIL;
            int slot=slotAt(root,s,hit.getLocation());var old=be.getItem(slot);int limit=Math.min(stack.getMaxStackSize(),be.getMaxStackSize());
            if(!old.isEmpty()&&(!ItemStack.isSameItemSameTags(old,stack)||old.getCount()>=limit)){player.displayClientMessage(Component.translatable("block.stardewcraft.supermarket_shelf_1.occupied"),true);return com.stardew.craft.port.net.minecraft.world.ItemInteractionResult.FAIL;}
            be.setItem(slot,stack.copyWithCount(old.isEmpty()?1:old.getCount()+1));if(!player.isCreative())stack.shrink(1);
        }return com.stardew.craft.port.net.minecraft.world.ItemInteractionResult.sidedSuccess(l.isClientSide);
    }
    @Override public InteractionResult useWithoutItem(BlockState s,Level l,BlockPos p,Player player,BlockHitResult hit){
        if(!player.mayBuild())return InteractionResult.PASS;var root=findMainPos(l,p,s);if(root==null)return InteractionResult.PASS;
        if(!l.isClientSide){if(activateStorage(l,root,player)&&l.getBlockEntity(root)instanceof JojaShelfBlockEntity be)player.openMenu(be);else player.displayClientMessage(Component.translatable("block.stardewcraft.supermarket_shelf_1.blocked"),true);}
        return InteractionResult.sidedSuccess(l.isClientSide);
    }
    public static ItemStack drop(BlockState s){return new ItemStack(ModItems.SUPERMARKET_SHELF_1.get());}
    @Override public List<ItemStack> getDrops(BlockState s,LootParams.Builder p){return s.getValue(PART)==Part.MAIN?List.of(drop(s)):List.of();}
    @Override public ItemStack getCloneItemStack(net.minecraft.world.level.BlockGetter l, BlockPos p, BlockState s){return drop(s);}
    @Override public void onRemove(BlockState s,Level l,BlockPos p,BlockState next,boolean moving){
        if(!s.is(next.getBlock())&&!CHANGING.get()){
            var root=s.getValue(PART)==Part.MAIN?p:findMainPos(l,p,s);if(root!=null){var main=s.getValue(PART)==Part.MAIN?s:l.getBlockState(root);
                var targets=placementPositions(root,s.getValue(FACING)).stream().filter(c->!c.equals(p)&&owned(l,c,root,main)).toList();
                if(l.getBlockEntity(root)instanceof JojaShelfBlockEntity be)be.dropContents();
                if(s.getValue(PART)==Part.EXTENSION&&!l.isClientSide)popResource(l,root,drop(main));
                boolean prev=CHANGING.get();CHANGING.set(true);try{for(var c:targets)l.removeBlock(c,false);super.onRemove(s,l,p,next,moving);}finally{CHANGING.set(prev);}return;
            }
        }
        boolean prev=CHANGING.get();CHANGING.set(true);try{super.onRemove(s,l,p,next,moving);}finally{CHANGING.set(prev);}
    }
    @Override public void playerWillDestroy(Level l,BlockPos p,BlockState s,Player player){
        if(!l.isClientSide&&s.getValue(PART)==Part.EXTENSION){var root=findMainPos(l,p,s);if(root!=null){var main=l.getBlockState(root);if(!player.isCreative())popResource(l,root,drop(main));l.removeBlock(root,false);}}
        // Parent cleanup would search another legacy owner after the selected owner has gone.
        boolean prev=CHANGING.get();CHANGING.set(true);try{super.playerWillDestroy(l,p,s,player); return;}finally{CHANGING.set(prev);}
    }
    @Override public boolean hasAnalogOutputSignal(BlockState s){return true;}
    @Override public int getAnalogOutputSignal(BlockState s,Level l,BlockPos p){var root=findMainPos(l,p,s);return root!=null&&l.getBlockEntity(root)instanceof JojaShelfBlockEntity be?net.minecraft.world.inventory.AbstractContainerMenu.getRedstoneSignalFromContainer(be):0;}
    @Override public RenderShape getRenderShape(BlockState s){return RenderShape.ENTITYBLOCK_ANIMATED;}
    @Override public @Nullable BlockEntity newBlockEntity(BlockPos p,BlockState s){return s.getValue(PART)==Part.MAIN?new JojaShelfBlockEntity(p,s):null;}
}
