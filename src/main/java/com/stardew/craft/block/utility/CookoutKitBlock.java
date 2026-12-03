package com.stardew.craft.block.utility;

import com.stardew.craft.port.PortEntities;
import com.stardew.craft.blockentity.ModBlockEntities;
import com.stardew.craft.cooking.service.CookingPotService;
import com.stardew.craft.sound.ModSounds;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.InteractionHand;
import com.stardew.craft.port.PortBlockInteraction;

/** Placing (O)926 lights the delicate, single-day (BC)278 cooking station. */
public final class CookoutKitBlock extends Block implements EntityBlock, PortBlockInteraction {
    private static final VoxelShape HEARTH = box(0.25,0,0.25,15.75,14,15.75);

    public CookoutKitBlock(Properties props) {
        super(props);
        registerDefaultState(defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING,Direction.NORTH));
    }

    @Override public String getDescriptionId() { return "item.stardewcraft.cookout_kit"; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder) {
        builder.add(BlockStateProperties.HORIZONTAL_FACING);
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        if (!ctx.getLevel().isEmptyBlock(ctx.getClickedPos())) return null;
        return defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING,ctx.getHorizontalDirection().getOpposite());
    }
    @Override public BlockState rotate(BlockState state,Rotation rot) {
        return state.setValue(BlockStateProperties.HORIZONTAL_FACING,rot.rotate(state.getValue(BlockStateProperties.HORIZONTAL_FACING)));
    }
    @Override public BlockState mirror(BlockState state,Mirror mirror) {
        return rotate(state,mirror.getRotation(state.getValue(BlockStateProperties.HORIZONTAL_FACING)));
    }
    @Override public boolean canSurvive(BlockState state,LevelReader level,BlockPos pos) {
        return level.getBlockState(pos.below()).isFaceSturdy(level,pos.below(),Direction.UP);
    }
    @Override public BlockState updateShape(BlockState state,Direction side,BlockState neighbor,LevelAccessor level,BlockPos pos,BlockPos from) {
        return side == Direction.DOWN && !state.canSurvive(level,pos) ? Blocks.AIR.defaultBlockState()
                : super.updateShape(state,side,neighbor,level,pos,from);
    }
    @Override public VoxelShape getShape(BlockState state,BlockGetter level,BlockPos pos,CollisionContext ctx) {
        return HEARTH;
    }
    @Override public BlockEntity newBlockEntity(BlockPos pos,BlockState state) { return new Hearth(pos,state); }

    @Override public void onPlace(BlockState state,Level level,BlockPos pos,BlockState old,boolean moving) {
        if (!(level instanceof ServerLevel server) || old.is(this)) return;
        if (server.getBlockEntity(pos) instanceof Hearth hearth) hearth.recordDay();
        server.playSound(null,pos,ModSounds.FIREBALL.get(),SoundSource.BLOCKS,1,1);
        server.sendParticles(ParticleTypes.SMOKE,pos.getX()+.5,pos.getY()+.24,pos.getZ()+.5,5,.26,.06,.26,.018);
        server.scheduleTick(pos,this,20);
    }
    @Override public void tick(BlockState state,ServerLevel level,BlockPos pos,RandomSource random) {
        if (!(level.getBlockEntity(pos) instanceof Hearth hearth)) return;
        if (hearth.placedDay < 0) hearth.recordDay();
        if (!hearth.today()) {
            level.removeBlock(pos,false);
            return;
        }
        level.sendParticles(ParticleTypes.SMOKE,pos.getX()+.5,pos.getY()+.87,pos.getZ()+.5,0,0,.04,0,1);
        level.scheduleTick(pos,this,20);
    }
    // PORT(1.20.1): replay the 1.21 useItemOn/useWithoutItem dispatch.
    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        return PortBlockInteraction.dispatch(this, state, level, pos, player, hand, hit);
    }

    @Override public InteractionResult useWithoutItem(BlockState state,Level level,BlockPos pos,Player player,BlockHitResult hit) {
        if (player instanceof ServerPlayer cook && level.getBlockEntity(pos) instanceof Hearth hearth && hearth.canCook(cook)) {
            CookingPotService.openForPlayer(cook,pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    public static final class Hearth extends BlockEntity {
        private int placedDay = -1;
        public Hearth(BlockPos pos,BlockState state) { super(ModBlockEntities.COOKOUT_KIT.get(),pos,state); }
        private void recordDay() {
            placedDay = StardewTimeManager.get().getAbsoluteDay();
            setChanged();
        }
        private boolean today() { return placedDay == StardewTimeManager.get().getAbsoluteDay(); }
        public boolean canCook(Player player) {
            return today() && player.level() == level && !isRemoved() && PortEntities.canInteractWithBlock(player, worldPosition,1);
        }
        @Override protected void saveAdditional(CompoundTag tag) { net.minecraft.core.HolderLookup.Provider registry = com.stardew.craft.port.PortRegistries.lookup();
            super.saveAdditional(tag);
            tag.putInt("PlacedDay",placedDay);
        }
        @Override public void load(CompoundTag tag) { net.minecraft.core.HolderLookup.Provider registry = com.stardew.craft.port.PortRegistries.lookup();
            super.load(tag);
            placedDay = tag.contains("PlacedDay") ? tag.getInt("PlacedDay") : -1;
        }
    }
}
