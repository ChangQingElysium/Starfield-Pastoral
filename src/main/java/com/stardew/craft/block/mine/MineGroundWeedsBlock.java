package com.stardew.craft.block.mine;

import com.mojang.serialization.MapCodec;
import com.stardew.craft.book.BookPowerEffects;
import com.stardew.craft.enchantment.StardewEnchantments;
import com.stardew.craft.fishpond.service.FishPondQualifiedItemService;
import com.stardew.craft.gingerisland.EastJungleWeeds;
import com.stardew.craft.mining.DangerousMines;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.mining.OrdinaryMineRuntime;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.specialorder.QiChallengeBeans;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.secretnote.SecretNoteService;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Ordinary and dangerous-mine weeds (313–318, 674–676, 882–884) do not count toward stone ladders. */
public final class MineGroundWeedsBlock extends Block implements MineObjectTint {
    public static final MapCodec<MineGroundWeedsBlock> CODEC = simpleCodec(MineGroundWeedsBlock::new);
    public static final IntegerProperty VARIANT = IntegerProperty.create("variant", 0, 2);
    public static final BooleanProperty COAST = BooleanProperty.create("mine_coast");
    public static final BooleanProperty FOREST = BooleanProperty.create("mine_forest");
    private static final VoxelShape FOREST_OUTLINE = box(0, 0, 0, 16, 7, 16);
    private static final VoxelShape ROOT_COLLISION = box(0, 0, 0, 16, 3, 16);
    private static final VoxelShape[] COAST_OUTLINES = {
            box(0, 0, 0, 16, 9, 16), box(0, 0, 0, 16, 5, 16), box(0, 0, 0, 16, 9, 16)
    };
    private static final VoxelShape[] SHAPES = {
            box(0.5, 0, 0.5, 15.5, 4.75, 14.5),
            box(-0.25, 0, -0.25, 16.25, 4.25, 16.25),
            box(0.25, 0, -0.5, 16.5, 5.75, 15.75)
    };

    public MineGroundWeedsBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(VARIANT, 0).setValue(COAST, false).setValue(FOREST, false));
    }

    @Override public boolean hasMineTint(BlockState state) { return state.getValue(FOREST) || state.getValue(COAST); }

    @Override public int mineColor(BlockState state, BlockPos pos) { return state.getValue(FOREST) ? 0xff64b4dc : state.getValue(COAST) ? 0xff1e78ff : -1; }

    @Override public MapCodec<MineGroundWeedsBlock> codec() { return CODEC; }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(VARIANT, COAST, FOREST);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(VARIANT, context.getLevel().random.nextInt(3));
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (state.getValue(FOREST)) return FOREST_OUTLINE;
        return (state.getValue(COAST) ? COAST_OUTLINES : SHAPES)[state.getValue(VARIANT)];
    }

    @Override protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return hasMineTint(state) ? ROOT_COLLISION : super.getCollisionShape(state, level, pos, context);
    }

    @Override protected void attack(BlockState state, Level level, BlockPos pos, Player player) {
        if (hasMineTint(state) && level instanceof ServerLevel server && player instanceof ServerPlayer farmer
                && server.dimension() == com.stardew.craft.core.ModMiningDimensions.STARDEW_MINING
                && farmer.getMainHandItem().getItem() instanceof com.stardew.craft.item.tool.HoeItem) {
            breakBy(server, pos, farmer, true);
        } else {
            super.attack(state, level, pos, player);
        }
    }

    @Override protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        // In the dangerous mine, heavy tools and the scythe clear weeds through their swing handlers.
        if (hasMineTint(state)) return 0;
        return super.getDestroyProgress(state, player, level, pos);
    }

    @Override public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (level instanceof ServerLevel serverLevel && player instanceof ServerPlayer serverPlayer
                && !player.isCreative()) spawnDrops(serverLevel, pos, state, serverPlayer, true);
        return super.playerWillDestroy(level, pos, state, player);
    }

    /** Swing and bomb paths remove first, so overlapping hit volumes cannot award loot twice. */
    public static boolean breakBy(ServerLevel level, BlockPos pos, ServerPlayer player, boolean toolHit) {
        var state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof MineGroundWeedsBlock)
                || OrdinaryMineRuntime.isArchitecture(level, pos)) return false;
        if (!level.destroyBlock(pos, false, player)) return false;
        if (player == null || !player.isCreative()) spawnDrops(level, pos, state, player, toolHit);
        return true;
    }

    private static void spawnDrops(ServerLevel level, BlockPos pos, BlockState state, ServerPlayer player, boolean toolHit) {
        var random = level.random;
        // Object.cutWeed: seed chance is conditional on failing the 50% fiber roll.
        ItemStack primary = ItemStack.EMPTY;
        if (random.nextBoolean()) primary = new ItemStack(ModItems.FIBER.get());
        else {
            double chance = player == null ? 0.05
                    : BookPowerEffects.getWildSeedsChance(PlayerDataManager.getPlayerData(player));
            if (random.nextDouble() < chance) primary = new ItemStack(ModItems.MIXED_SEEDS.get());
            else if (StardewTimeManager.get().getCurrentSeason() == 1
                    && random.nextDouble() < chance) primary = new ItemStack(ModItems.MIXED_FLOWER_SEEDS.get());
        }
        if (state.getValue(FOREST)) {
            var tropical = EastJungleWeeds.rollTropicalDrop(random, DangerousMines.farmAt(level, pos));
            if (!tropical.isEmpty()) primary = tropical;
        }
        if (!primary.isEmpty()) popResource(level, pos, primary);
        if (random.nextDouble() < 0.00001) {
            popResource(level, pos, FishPondQualifiedItemService.createItemStack("stardewcraft:living_hat", 1));
        }
        if (player != null && PlayerStardewDataAPI.isSpecialOrderRuleActive(player, "DROP_QI_BEANS")
                && random.nextDouble() < 0.01) {
            popResource(level, pos, QiChallengeBeans.beanStack(player, 1));
        }
        if (player != null) {
            ItemStack note = SecretNoteService.tryCreateFromSource(player, random, 0.009F, pos);
            if (!note.isEmpty()) popResource(level, pos, note);
            if (toolHit && StardewEnchantments.has(player.getMainHandItem(), StardewEnchantments.HAYMAKER)) {
                if (random.nextBoolean()) popResource(level, pos, new ItemStack(ModItems.FIBER.get()));
                if (random.nextDouble() < 0.33) popResource(level, pos, new ItemStack(ModItems.HAY.get()));
            }
        }
    }
}
