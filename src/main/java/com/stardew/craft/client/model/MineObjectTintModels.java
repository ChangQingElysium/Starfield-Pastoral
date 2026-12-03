package com.stardew.craft.client.model;

import com.google.common.collect.MapMaker;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.mine.MineObjectTint;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.concurrent.ConcurrentMap;
import javax.annotation.Nullable;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.model.BakedModelWrapper;
import net.minecraftforge.client.model.IDynamicBakedModel;
import net.minecraftforge.client.model.data.ModelData;

/** Enables block tint on the existing object model only when generation selected a ColoredObject. */
@EventBusSubscriber(modid = StardewCraft.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class MineObjectTintModels extends BakedModelWrapper<BakedModel> implements IDynamicBakedModel {
    private final ConcurrentMap<List<BakedQuad>, List<BakedQuad>> tinted = new MapMaker().weakKeys().makeMap();

    private MineObjectTintModels(BakedModel model) { super(model); }

    @SubscribeEvent
    public static void bake(ModelEvent.ModifyBakingResult event) {
        var wrapped = new IdentityHashMap<BakedModel, MineObjectTintModels>();
        for (var holder : ModBlocks.BLOCKS.getEntries()) {
            var block = holder.get();
            if (!(block instanceof MineObjectTint tint)) continue;
            for (var state : block.getStateDefinition().getPossibleStates()) {
                if (!tint.hasMineTint(state)) continue;
                event.getModels().computeIfPresent(BlockModelShaper.stateToModelLocation(state),
                        (key, model) -> wrapped.computeIfAbsent(model, MineObjectTintModels::new));
            }
        }
    }

    private List<BakedQuad> apply(List<BakedQuad> quads) {
        if (quads.isEmpty()) return quads;
        return tinted.computeIfAbsent(quads, original -> original.stream().map(q ->
                new BakedQuad(q.getVertices(), 0, q.getDirection(), q.getSprite(), q.isShade(), q.hasAmbientOcclusion())
        ).toList());
    }

    @Override public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction face, RandomSource random) {
        return apply(originalModel.getQuads(state, face, random));
    }

    @Override public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction face,
            RandomSource random, ModelData data, @Nullable RenderType layer) {
        return apply(originalModel.getQuads(state, face, random, data, layer));
    }
}
