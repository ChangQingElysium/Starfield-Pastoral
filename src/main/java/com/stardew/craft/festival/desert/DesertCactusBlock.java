package com.stardew.craft.festival.desert;

import com.stardew.craft.port.PortItemData;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.blockentity.ModBlockEntities;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import com.stardew.craft.port.net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import com.stardew.craft.port.net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.material.*;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.shapes.*;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.*;

public final class DesertCactusBlock extends Block implements EntityBlock, SimpleWaterloggedBlock {
    private static final VoxelShape POT = box(1,0,1,15,16,15);
    private static final VoxelShape TOP = box(3,0,3,13,16,13);
    public DesertCactusBlock() {
        super(Properties.of().strength(.6f).sound(SoundType.DECORATED_POT).noOcclusion().pushReaction(PushReaction.BLOCK));
        registerDefaultState(defaultBlockState().setValue(DOUBLE_BLOCK_HALF,DoubleBlockHalf.LOWER)
                .setValue(HORIZONTAL_FACING,Direction.NORTH).setValue(WATERLOGGED,false));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b) {
        b.add(DOUBLE_BLOCK_HALF,HORIZONTAL_FACING,WATERLOGGED);
    }
    @Override public RenderShape getRenderShape(BlockState s) { return RenderShape.ENTITYBLOCK_ANIMATED; }
    @Override public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return s.getValue(DOUBLE_BLOCK_HALF)==DoubleBlockHalf.LOWER ? POT : TOP;
    }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new Plant(pos,state); }
    @Override public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Level level=ctx.getLevel();
        BlockPos pos=ctx.getClickedPos(), above=pos.above();
        var lower=defaultBlockState().setValue(HORIZONTAL_FACING,ctx.getHorizontalDirection().getOpposite())
                .setValue(WATERLOGGED,level.getFluidState(pos).getType()==Fluids.WATER);
        if (!lower.canSurvive(level,pos) || level.isOutsideBuildHeight(above) || !level.getWorldBorder().isWithinBounds(above)
                || !level.getBlockState(above).canBeReplaced(ctx) || !level.isUnobstructed(lower,above,CollisionContext.empty())) return null;
        return lower;
    }
    @Override public void setPlacedBy(Level level,BlockPos pos,BlockState state,@Nullable LivingEntity placer,ItemStack stack) {
        BlockPos above=pos.above();
        level.setBlock(above,state.setValue(DOUBLE_BLOCK_HALF,DoubleBlockHalf.UPPER)
                .setValue(WATERLOGGED,level.getFluidState(above).getType()==Fluids.WATER),UPDATE_ALL);
        int design=design(stack);
        for (var cell : List.of(pos,above)) if (level.getBlockEntity(cell) instanceof Plant plant) {
            plant.design=design;
            plant.setChanged();
            var current=level.getBlockState(cell);
            level.sendBlockUpdated(cell,current,current,UPDATE_CLIENTS);
        }
    }
    @Override public boolean canSurvive(BlockState state,LevelReader level,BlockPos pos) {
        var support=level.getBlockState(pos.below());
        return state.getValue(DOUBLE_BLOCK_HALF)==DoubleBlockHalf.UPPER
                ? support.is(this) && support.getValue(DOUBLE_BLOCK_HALF)==DoubleBlockHalf.LOWER
                : support.isFaceSturdy(level,pos.below(),Direction.UP);
    }
    @Override public BlockState updateShape(BlockState s,Direction dir,BlockState n,LevelAccessor level,BlockPos pos,BlockPos neighbor) {
        if (s.getValue(WATERLOGGED)) level.scheduleTick(pos,Fluids.WATER,Fluids.WATER.getTickDelay(level));
        return dir==Direction.DOWN && !s.canSurvive(level,pos) ? Blocks.AIR.defaultBlockState() : s;
    }
    @Override public FluidState getFluidState(BlockState s) {
        return s.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(s);
    }
    @Override public void onRemove(BlockState s,Level level,BlockPos pos,BlockState next,boolean moving) {
        if (!next.is(this)) {
            var half=s.getValue(DOUBLE_BLOCK_HALF);
            var other=half==DoubleBlockHalf.LOWER ? pos.above() : pos.below();
            var neighbor=level.getBlockState(other);
            if (neighbor.is(this) && neighbor.getValue(DOUBLE_BLOCK_HALF)!=half)
                level.setBlock(other,neighbor.getFluidState().createLegacyBlock(),UPDATE_ALL|UPDATE_SUPPRESS_DROPS);
        }
        super.onRemove(s,level,pos,next,moving);
    }
    @Override public List<ItemStack> getDrops(BlockState s,LootParams.Builder b) {
        var entity=b.getOptionalParameter(LootContextParams.BLOCK_ENTITY);
        return List.of(stack(entity instanceof Plant plant ? plant.design : 0));
    }
    @Override public ItemStack getCloneItemStack(net.minecraft.world.level.BlockGetter level, BlockPos pos, BlockState state) {
        return stack(level.getBlockEntity(pos) instanceof Plant plant ? plant.design : 0);
    }
    public static int design(ItemStack stack) {
        return Math.floorMod(PortItemData.getOrDefault(stack, DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag().getInt("Cactus"),24*24*16);
    }
    public static ItemStack stack(int design) {
        var stack=new ItemStack(ModBlocks.DESERT_CACTUS.get());
        CustomData.update(DataComponents.CUSTOM_DATA,stack,tag->tag.putInt("Cactus",design));
        return stack;
    }
    public static final class Plant extends BlockEntity {
        public int design;
        public Plant(BlockPos pos,BlockState s) { super(ModBlockEntities.DESERT_CACTUS.get(),pos,s); }
        @Override public void load(CompoundTag tag) { net.minecraft.core.HolderLookup.Provider registry = com.stardew.craft.port.PortRegistries.lookup();
            super.load(tag);design=Math.floorMod(tag.getInt("Cactus"),24*24*16);
        }
        @Override protected void saveAdditional(CompoundTag tag) { net.minecraft.core.HolderLookup.Provider registry = com.stardew.craft.port.PortRegistries.lookup();
            super.saveAdditional(tag);tag.putInt("Cactus",design);
        }
        @Override public CompoundTag getUpdateTag() { net.minecraft.core.HolderLookup.Provider r = com.stardew.craft.port.PortRegistries.lookup();return saveWithoutMetadata();}
        @Override public ClientboundBlockEntityDataPacket getUpdatePacket() {return ClientboundBlockEntityDataPacket.create(this);}
    }
}
