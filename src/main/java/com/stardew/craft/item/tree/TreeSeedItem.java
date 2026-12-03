package com.stardew.craft.item.tree;

import com.stardew.craft.item.SimpleStardewItem;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.function.Supplier;

public class TreeSeedItem extends SimpleStardewItem {
	private final Supplier<? extends Block> sapling0;

	public TreeSeedItem(Supplier<? extends Block> sapling0, int sellPrice, Properties properties) {
		super("stardewcraft.type.seed", sellPrice, properties);
		this.sapling0 = sapling0;
	}

	@SuppressWarnings("null")
	@Override
	public InteractionResult useOn(@SuppressWarnings("null") UseOnContext context) {
		Level level = context.getLevel();
		BlockPos groundPos = context.getClickedPos();
		@SuppressWarnings("null")
		BlockState groundState = level.getBlockState(groundPos);

		if (!isPlantableGround(groundState)) {
			return InteractionResult.PASS;
		}

		BlockPos placePos = groundPos.above();
		if (!level.getBlockState(placePos).canBeReplaced()) {
			return InteractionResult.PASS;
		}

		BlockState saplingState = saplingFor(context).defaultBlockState();
		if (!saplingState.canSurvive(level, placePos)) {
			return InteractionResult.PASS;
		}

		if (!level.isClientSide) {
			if (!level.setBlock(placePos, saplingState, Block.UPDATE_ALL)) return InteractionResult.FAIL;
			if (context.getPlayer() instanceof net.minecraft.server.level.ServerPlayer farmer)
                com.stardew.craft.player.PlayerDataManager.getPlayerData(farmer).incrementStat("wildtreesplanted", 1);
            level.playSound(null, placePos, SoundEvents.GRASS_PLACE, SoundSource.BLOCKS, 0.9F, 1.0F);

			if (context.getPlayer() == null || !context.getPlayer().isCreative()) {
				ItemStack stack = context.getItemInHand();
				stack.shrink(1);
			}
		}

		return InteractionResult.sidedSuccess(level.isClientSide);
	}

    protected Block saplingFor(UseOnContext context) {
        return sapling0.get();
    }

    public static final class Mossy extends TreeSeedItem {
        public Mossy(Properties properties) {
            super(() -> com.stardew.craft.block.ModBlocks.GREEN_RAIN_TREE_10_SAPLING0.get(), 100, properties);
        }

        @Override protected Block saplingFor(UseOnContext context) {
            if (!(context.getLevel() instanceof net.minecraft.server.level.ServerLevel server)) return super.saplingFor(context);
            int planted = context.getPlayer() instanceof net.minecraft.server.level.ServerPlayer farmer
                    ? com.stardew.craft.player.PlayerDataManager.getPlayerData(farmer).getStat("wildtreesplanted") : 0;
            var random = com.stardew.craft.util.StardewDeterministicRandom.createFromDoubles(server.getSeed(), planted + 1d, 0, 0, 0);
            return switch (random.nextInt(3)) {
                case 0 -> com.stardew.craft.block.ModBlocks.GREEN_RAIN_TREE_10_SAPLING0.get();
                case 1 -> com.stardew.craft.block.ModBlocks.GREEN_RAIN_TREE_11_SAPLING0.get();
                default -> com.stardew.craft.block.ModBlocks.GREEN_RAIN_TREE_12_SAPLING0.get();
            };
        }
    }

	@SuppressWarnings("null")
	private static boolean isPlantableGround(BlockState state) {
		return com.stardew.craft.block.terrain.TerrainSoils.treeSeedGround(state);
	}
}
