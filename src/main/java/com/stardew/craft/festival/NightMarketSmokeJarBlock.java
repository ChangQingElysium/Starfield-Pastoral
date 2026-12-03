package com.stardew.craft.festival;

import com.stardew.craft.block.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.SoundType;

/** Venue-owned glazed vessel. Its two cells share one opening and one smoke effect. */
public final class NightMarketSmokeJarBlock extends FestivalSceneryBlock {
    public static final BlockPos BERTH = new BlockPos(69, 60, 161);
    private static final Palette PARTS = new Palette("/data/stardewcraft/night_market/smoke_jar/parts.json");

    public NightMarketSmokeJarBlock() {
        super(PARTS, SoundType.DECORATED_POT);
    }

    @Override
    protected Palette palette() {
        return PARTS;
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide) {
            int part = state.getValue(PARTS.property);
            var otherPos = part == 0 ? pos.above() : pos.below();
            var other = level.getBlockState(otherPos);
            if (other.is(this) && other.getValue(PARTS.property) != part && other.getValue(FACING) == state.getValue(FACING)) {
                level.removeBlock(otherPos, false);
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    public static boolean installed(BlockGetter level) {
        var lower = level.getBlockState(BERTH);
        var upper = level.getBlockState(BERTH.above());
        var jar = ModBlocks.NIGHT_MARKET_SMOKE_JAR.get();
        return lower.is(jar) && lower.getValue(PARTS.property) == 0
                && upper.is(jar) && upper.getValue(PARTS.property) == 1;
    }
}
