package com.stardew.craft.gingerisland;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.blockentity.ModBlockEntities;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class WildGingerBlock extends Block implements EntityBlock {
    private static final ResourceLocation GINGER = ResourceLocation.fromNamespaceAndPath("stardewcraft", "ginger");
    private static final VoxelShape OUTLINE = Block.box(.25, 0, 2.5, 14.75, 15.5, 13.5);

    public WildGingerBlock(Properties properties) {
        super(properties);
    }

    public static boolean isPlant(BlockState state) {
        return state.is(ModBlocks.WILD_GINGER.get());
    }

    /** A strike on the dirt and one on the same plant resolve to the same harvest. */
    public static BlockPos target(Level level, BlockPos pos) {
        return isPlant(level.getBlockState(pos.above())) ? pos.above() : pos;
    }

    public static boolean dig(ServerPlayer player, BlockPos pos) {
        ServerLevel level = player.serverLevel();
        BlockState state = level.getBlockState(pos);
        if (!isPlant(state) || !IslandWildGinger.canDig(player, pos) || !level.removeBlock(pos, false)) return false;
        Block.popResource(level, pos, new ItemStack(BuiltInRegistries.ITEM.get(GINGER)));
        level.playSound(null, pos, ModSounds.HOE_HIT.get(), SoundSource.BLOCKS, 1, 1);
        level.levelEvent(2001, pos, Block.getId(state));
        return true;
    }

    @Override protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.below()).is(ModBlocks.DIRT.get());
    }

    @Override protected BlockState updateShape(BlockState state, Direction side, BlockState neighbor,
                                               LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return side == Direction.DOWN && !state.canSurvive(level, pos) ? Blocks.AIR.defaultBlockState() : state;
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return OUTLINE;
    }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new Plant(pos, state);
    }

    /** Rendering only. The block state and island day ledger own the harvest state. */
    public static final class Plant extends BlockEntity {
        public Plant(BlockPos pos, BlockState state) {
            super(ModBlockEntities.WILD_GINGER.get(), pos, state);
        }
    }
}
