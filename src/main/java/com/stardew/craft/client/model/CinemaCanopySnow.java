package com.stardew.craft.client.model;

import com.google.gson.Gson;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.client.model.terrain.SeasonalBlockModel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.ChunkRenderTypeSet;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.model.IDynamicBakedModel;
import net.minecraftforge.client.model.data.ModelData;

import javax.annotation.Nullable;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;

@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class CinemaCanopySnow {
    private static final Caps BOOTH = Caps.read("ticket_window");
    private static final Caps MARQUEE = Caps.read("marquee");
    private static final ChunkRenderTypeSet SNOW_PASS = ChunkRenderTypeSet.of(RenderType.cutout());

    private CinemaCanopySnow() {}

    private record Caps(String folder, Set<Integer> parts) {
        static Caps read(String family) {
            var path = "/data/stardewcraft/communitycenter/cinema_" + family + "_snow.json";
            try (var in = new InputStreamReader(Objects.requireNonNull(
                    CinemaCanopySnow.class.getResourceAsStream(path)), StandardCharsets.UTF_8)) {
                return new Gson().fromJson(in, Caps.class);
            } catch (java.io.IOException e) {
                throw new IllegalStateException(path, e);
            }
        }

        ModelResourceLocation model(int part) {
            return new ModelResourceLocation(new ResourceLocation(StardewCraft.MODID,
                    folder + "snow_" + part), "standalone");
        }
    }

    @SubscribeEvent public static void register(ModelEvent.RegisterAdditional event) {
        for (var caps : List.of(BOOTH, MARQUEE))
            for (int part : caps.parts()) event.register(caps.model(part));
    }

    @SubscribeEvent public static void bake(ModelEvent.ModifyBakingResult event) {
        wrap(event, ModBlocks.CINEMA_TICKET_WINDOW.get(), "piece", BOOTH);
        wrap(event, ModBlocks.CINEMA_MARQUEE.get(), "part", MARQUEE);
    }

    private static void wrap(ModelEvent.ModifyBakingResult event, Block block, String property, Caps caps) {
        var piece = (IntegerProperty) Objects.requireNonNull(block.getStateDefinition().getProperty(property));
        var models = event.getModels();
        for (var state : block.getStateDefinition().getPossibleStates()) {
            int part = state.getValue(piece);
            if (!caps.parts().contains(part)) continue;
            Direction facing = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
            var snow = Objects.requireNonNull(models.get(caps.model(part)))
                    .getQuads(null, null, RandomSource.create(0)).stream()
                    .map(q -> HorizontalModelRotation.rotate(q, facing)).toList();
            var id = BlockModelShaper.stateToModelLocation(state);
            models.put(id, new Covered(Objects.requireNonNull(models.get(id)), snow));
        }
    }

    private static final class Covered extends SeasonalBlockModel implements IDynamicBakedModel {
        private final List<BakedQuad> cover;
        Covered(BakedModel original, List<BakedQuad> cover) {
            super(original);
            this.cover = cover;
        }

        @Override public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random) {
            return getQuads(state, side, random, ModelData.EMPTY, null);
        }

        @Override public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side,
                                                  RandomSource random, ModelData data, @Nullable RenderType pass) {
            if (state == null || side != null || season(data) != 3 || (pass != null && pass != RenderType.cutout()))
                return originalModel.getQuads(state, side, random, data, pass);
            if (pass != null && !originalModel.getRenderTypes(state, random, data).contains(pass)) return cover;
            var quads = new ArrayList<>(originalModel.getQuads(state, side, random, data, pass));
            quads.addAll(cover);
            return quads;
        }

        @Override public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource random, ModelData data) {
            var types = originalModel.getRenderTypes(state, random, data);
            return season(data) == 3 ? ChunkRenderTypeSet.union(types, SNOW_PASS) : types;
        }
    }
}
