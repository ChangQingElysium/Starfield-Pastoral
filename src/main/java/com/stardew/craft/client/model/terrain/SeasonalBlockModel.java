package com.stardew.craft.client.model.terrain;

import com.stardew.craft.gingerisland.IslandClimate;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;

/** Carry the block's location through chunk compilation and particle rendering, including across worker threads. */
public class SeasonalBlockModel extends BakedModelWrapper<BakedModel> {
    private static final ModelProperty<Boolean> ISLAND = new ModelProperty<>();
    protected SeasonalBlockModel(BakedModel original) { super(original); }

    @Override public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
        var parent = super.getModelData(level,pos,state,data);
        return IslandClimate.contains(GrassTransitionModels.dimension(level),pos)
                ? parent.derive().with(ISLAND,true).build() : parent;
    }

    protected static int season(ModelData data) {
        return Boolean.TRUE.equals(data.get(ISLAND)) ? IslandClimate.SUMMER : TerrainSeasonTextures.currentTextureSet();
    }
}
