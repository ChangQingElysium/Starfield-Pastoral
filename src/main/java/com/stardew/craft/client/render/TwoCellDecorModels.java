package com.stardew.craft.client.render;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.SimpleBakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.model.BakedModelWrapper;
import net.minecraftforge.client.model.data.ModelData;
import net.minecraftforge.client.model.data.ModelProperty;

/** Chunk-built decor uses the light samples of each occupied cell, including across section edges. */
@EventBusSubscriber(modid = StardewCraft.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class TwoCellDecorModels {
    private TwoCellDecorModels() {}

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void bake(ModelEvent.ModifyBakingResult event) {
        var models = event.getModels();
        var random = RandomSource.create(0);
        for (var block : BuiltInRegistries.BLOCK) {
            if (!(block instanceof MapDecorStaticBlock decor)) continue;
            for (var state : block.getStateDefinition().getPossibleStates()) {
                if (state.getValue(MapDecorStaticBlock.PART) != MapDecorStaticBlock.Part.MAIN
                        || state.getRenderShape() != RenderShape.MODEL) continue;
                var main = BlockModelShaper.stateToModelLocation(state);
                var upperState = state.setValue(MapDecorStaticBlock.PART, MapDecorStaticBlock.Part.EXTENSION);
                // Some machine extensions only reserve space. Their main model draws both cells.
                if (upperState.getRenderShape() != RenderShape.MODEL) continue;
                var upper = BlockModelShaper.stateToModelLocation(upperState);
                if (!(models.get(main) instanceof SimpleBakedModel body)
                        || !(models.get(upper) instanceof SimpleBakedModel empty)) continue;
                if (!decor.hasSingleUpperExtension() || !empty.getQuads(upperState, null, random).isEmpty()) continue;
                boolean upperHasFaces = false;
                for (var side : Direction.values()) upperHasFaces |= !empty.getQuads(upperState, side, random).isEmpty();
                if (upperHasFaces) continue;
                var cells = SpatialBlockModelRenderer.partition(body, state, random, 0);
                if (cells.size() != 2 || cells.stream().anyMatch(cell -> !cell.offset.equals(BlockPos.ZERO)
                        && !cell.offset.equals(BlockPos.ZERO.above()))) continue;
                for (var cell : cells) {
                    if (cell.offset.getY() == 0) models.put(main, new BaseModel(body, cell));
                    else models.put(upper, cell);
                }
            }
        }
    }

    static final class BaseModel extends BakedModelWrapper<BakedModel> {
        private static final ModelProperty<Boolean> MISSING_UPPER = new ModelProperty<>();
        private final BakedModel lower;

        BaseModel(BakedModel whole, BakedModel lower) {
            super(whole);
            this.lower = lower;
        }

        @Override public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
            var parent = super.getModelData(level, pos, state, data);
            var above = level.getBlockState(pos.above());
            if (above.is(state.getBlock()) && above.getValue(MapDecorStaticBlock.PART) == MapDecorStaticBlock.Part.EXTENSION
                    && above.getValue(MapDecorStaticBlock.FACING) == state.getValue(MapDecorStaticBlock.FACING)) return parent;
            // Older templates store only MAIN. No upper cell will submit these faces.
            return parent.derive().with(MISSING_UPPER, true).build();
        }

        @Override public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random,
                ModelData data, @Nullable RenderType type) {
            var model = Boolean.TRUE.equals(data.get(MISSING_UPPER)) ? originalModel : lower;
            return model.getQuads(state, side, random, data, type);
        }

        @Override public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random) {
            // Standalone callers such as table displays submit both cells explicitly.
            return lower.getQuads(state, side, random);
        }
    }
}
