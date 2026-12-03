package com.stardew.craft.client.gingerisland;

import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.gingerisland.GingerIslandBlocks;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.model.BakedModelWrapper;
import net.minecraftforge.client.model.IDynamicBakedModel;
import net.minecraftforge.client.model.data.ModelData;
import net.minecraftforge.client.model.data.ModelProperty;

/** The rider sees this one deck drawn at its flight height. World blocks and collisions stay intact. */
@EventBusSubscriber(modid="stardewcraft", bus=EventBusSubscriber.Bus.MOD, value=Dist.CLIENT)
public final class ParrotPlatformFlightModel extends BakedModelWrapper<BakedModel> implements IDynamicBakedModel {
    private static final ModelProperty<Boolean> AIRBORNE = new ModelProperty<>();
    private ParrotPlatformFlightModel(BakedModel model) { super(model); }

    @SubscribeEvent public static void bake(ModelEvent.ModifyBakingResult event) {
        var state = GingerIslandBlocks.get("ginger_island_parrot_platform").defaultBlockState()
                .setValue(MapDecorStaticBlock.FACING,Direction.SOUTH).setValue(MapDecorStaticBlock.PART,MapDecorStaticBlock.Part.MAIN);
        event.getModels().computeIfPresent(BlockModelShaper.stateToModelLocation(state),(id,model) -> new ParrotPlatformFlightModel(model));
    }

    @Override public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
        var base = originalModel.getModelData(level,pos,state,data);
        return ParrotExpressView.departingAt(pos) ? base.derive().with(AIRBORNE,true).build() : base;
    }
    @Override public List<BakedQuad> getQuads(@Nullable BlockState state,@Nullable Direction face,RandomSource rng,
                                               ModelData data,@Nullable RenderType type) {
        return Boolean.TRUE.equals(data.get(AIRBORNE)) ? List.of() : originalModel.getQuads(state,face,rng,data,type);
    }
}
