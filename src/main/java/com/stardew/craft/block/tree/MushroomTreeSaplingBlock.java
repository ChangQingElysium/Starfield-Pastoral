package com.stardew.craft.block.tree;

import com.stardew.craft.block.terrain.TerrainSoils;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.manager.TreeGrowthManager;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.player.SkillType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.shapes.Shapes;
import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;

public final class MushroomTreeSaplingBlock extends BushBlock {
    public static final IntegerProperty AGE = IntegerProperty.create("age", 0, 4);
    private static final VoxelShape[] OUTLINES = {
            box(3, 0, 6, 12, 3, 11),
            Shapes.or(box(6, 0, 6, 10, 4, 10), box(4, 4, 5, 12, 9, 11)),
            Shapes.or(box(6, 0, 6, 10, 7, 10), box(4, 7, 4, 13, 13, 12)),
            Shapes.or(box(6, 0, 6, 10, 17, 10), box(0, 17, 1, 16, 24, 15), box(4, 24, 4, 12, 25, 12))
    };

    private static final MapCodec<MushroomTreeSaplingBlock> CODEC = simpleCodec(MushroomTreeSaplingBlock::new);

    @Override
    protected MapCodec<MushroomTreeSaplingBlock> codec() {
        return CODEC;
    }

    public MushroomTreeSaplingBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(AGE, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AGE);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return TerrainSoils.treeGround(level.getBlockState(pos.below()));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return OUTLINES[Math.min(3, state.getValue(AGE))];
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(AGE) == 0 ? Shapes.empty() : getShape(state, level, pos, context);
    }

    @Override
    public float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        int age = state.getValue(AGE);
        var tool = player.getMainHandItem();
        if (age >= 3) return tool.is(ItemTags.AXES) ? super.getDestroyProgress(state, player, level, pos) : 0;
        return tool.is(ItemTags.AXES) || tool.is(ItemTags.PICKAXES) || tool.is(ItemTags.HOES)
                || age > 0 && tool.is(ItemTags.SWORDS) ? 1 : 0;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        super.onPlace(state, level, pos, old, moved);
        if (!old.is(this) && level instanceof ServerLevel server)
            TreeGrowthManager.get(server).addSapling(server, pos);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
        if (!next.is(this) && level instanceof ServerLevel server)
            TreeGrowthManager.get(server).removeSapling(server, pos);
        super.onRemove(state, level, pos, next, moved);
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder loot) {
        var tool = loot.getOptionalParameter(LootContextParams.TOOL);
        if (tool == null || !(loot.getOptionalParameter(LootContextParams.THIS_ENTITY) instanceof ServerPlayer player))
            return List.of();
        int foraging = PlayerStardewDataAPI.getSkillLevel(player, SkillType.FORAGING);
        int age = state.getValue(AGE);
        if (age == 0 && foraging >= 1 && (tool.is(ItemTags.AXES) || tool.is(ItemTags.HOES) || tool.is(ItemTags.PICKAXES)))
            return List.of(new ItemStack(ModItems.MUSHROOM_TREE_SEED.get()));
        if (age >= 3 && tool.is(ItemTags.AXES))
            return List.of(new ItemStack(ModItems.RED_MUSHROOM.get()));
        if (age > 0 && age < 3 && tool.is(ItemTags.AXES) && player.getRandom().nextFloat() < foraging / 10f)
            return List.of(new ItemStack(ModItems.WOOD_NORMAL.get()));
        return List.of();
    }
}
