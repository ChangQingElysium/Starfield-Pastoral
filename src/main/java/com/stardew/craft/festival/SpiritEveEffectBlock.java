package com.stardew.craft.festival;

import com.stardew.craft.blockentity.ModBlockEntities;
import com.stardew.craft.model.AnimatedModel;
import com.stardew.craft.model.ModelAnimation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class SpiritEveEffectBlock extends Block implements EntityBlock {
    public static final int WISP = 0, ODD_EYES = 1, EVEN_SLOW_EYES = 2, EVEN_FAST_EYES = 3;
    public static final int HAND = 4, LAST_HAND = 8, POT = 9, PIERRE_SIGN = 10;
    public static final IntegerProperty EFFECT = IntegerProperty.create("effect", WISP, PIERRE_SIGN);
    private static final VoxelShape POT_SHAPE = box(1, 0, 1, 15, 11, 15);

    public SpiritEveEffectBlock() {
        super(Properties.of().noOcclusion().noLootTable().strength(-1, 3600000)
                .lightLevel(s -> s.getValue(EFFECT) == WISP ? 11 : 0));
        registerDefaultState(stateDefinition.any().setValue(EFFECT, WISP));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder) {
        builder.add(EFFECT);
    }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new Effect(pos,state); }
    @Override public RenderShape getRenderShape(BlockState state) { return RenderShape.ENTITYBLOCK_ANIMATED; }
    @Override protected VoxelShape getShape(BlockState s, BlockGetter w, BlockPos pos, CollisionContext ctx) {
        return s.getValue(EFFECT) == POT ? POT_SHAPE : Shapes.empty();
    }
    @Override public String getDescriptionId() { return "stardewcraft.festival.calendar.fall27"; }

    public static final class Effect extends BlockEntity implements AnimatedModel {
        public Effect(BlockPos pos, BlockState state) { super(ModBlockEntities.SPIRIT_EVE_EFFECT.get(),pos,state); }
        public int id() { return getBlockState().getValue(EFFECT); }
        @Override public ModelAnimation modelAnimation(boolean moving, float partialTick) {
            boolean pot = id() == POT;
            double clock = level == null ? 0 : level.getGameTime() + (double)partialTick;
            return ModelAnimation.loop(pot ? "boil" : "grave_reach").withTime((clock + (pot ? 0 : 2 * (id()-HAND))) % 16 / 20);
        }
        @Override public int modelTransitionTicks() { return 0; }
    }
}
