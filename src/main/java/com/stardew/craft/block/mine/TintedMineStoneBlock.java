package com.stardew.craft.block.mine;

import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/** MineShaft's ColoredObject tint multiplies the original stone painting on every face. */
public final class TintedMineStoneBlock extends MineStoneBlock implements MineObjectTint {
    public enum Tint implements StringRepresentable {
        NONE, COAST, FOREST, IRON, LAVA, DARK;

        @Override public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }

        public int argb(BlockPos pos) {
            // Coordinate sampling keeps the original channel ranges without adding one block entity per stone.
            long bits = Mth.getSeed(pos);
            int a = (int)(bits & 0xffff);
            int b = (int)((bits >>> 16) & 0xffff);
            int c = (int)((bits >>> 32) & 0xffff);
            return switch (this) {
                case NONE -> 0xffffffff;
                case FOREST -> 0xffaaffa0;
                case IRON -> 0xff96e1a0;
                case DARK -> 0xff000000 | (130 + a % 30) * 0x010101;
                case COAST -> rgb(60 + a % 30, 150 + b % 50, 190 + c % 50);
                case LAVA -> rgb(140 + a % 50, 90 + b % 30, 210 + c % 45);
            };
        }

        private static int rgb(int r, int g, int b) { return 0xff000000 | r << 16 | g << 8 | b; }
    }

    public static final EnumProperty<Tint> TINT = EnumProperty.create("mine_tint", Tint.class);

    public TintedMineStoneBlock(int source, Properties properties) {
        super(source, properties);
        registerDefaultState(defaultBlockState().setValue(TINT, Tint.NONE));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(TINT);
    }

    @Override public boolean hasMineTint(BlockState state) { return state.getValue(TINT) != Tint.NONE; }

    @Override public int mineColor(BlockState state, BlockPos pos) { return state.getValue(TINT).argb(pos); }

    public static BlockState inRoom(BlockState state, int floor, int difficulty, boolean dark) {
        if (!(state.getBlock() instanceof TintedMineStoneBlock stone) || difficulty <= 0 || floor <= 0 || floor > 120)
            return state;
        Tint tint;
        if (stone.sourceId().equals("290")) {
            // Includes clusters on 70–79, where loose iron still uses the ordinary 4-HP appearance.
            tint = floor >= 40 && floor < 80 && state.getValue(STONE_HEALTH) == 6 ? Tint.IRON : Tint.NONE;
        } else if (floor >= 70 && floor < 80) {
            tint = Tint.NONE;
        } else {
            tint = dark ? Tint.DARK : floor < 40 ? Tint.COAST : floor < 70 ? Tint.FOREST : Tint.LAVA;
        }
        return state.setValue(TINT, tint);
    }
}
