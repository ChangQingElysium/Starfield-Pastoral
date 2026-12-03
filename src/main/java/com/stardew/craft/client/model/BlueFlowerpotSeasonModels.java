package com.stardew.craft.client.model;

import com.stardew.craft.client.model.terrain.SeasonalBlockModel;
import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.client.model.terrain.TerrainSeasonTextures;
import java.util.List;
import java.util.Objects;
import javax.annotation.Nullable;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.IDynamicBakedModel;
import net.neoforged.neoforge.client.model.data.ModelData;

/** Authored seasonal contents; the saved block and facing stay unchanged. */
@SuppressWarnings("removal")
@EventBusSubscriber(modid = StardewCraft.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class BlueFlowerpotSeasonModels {
    private static final String[] SEASONS = {"spring", "summer", "fall", "winter"};
    private BlueFlowerpotSeasonModels() {}

    private static final java.util.Map<String, String> POT_MODELS = java.util.Map.of(
        "blue_flowerpot", "block/decor/house/blue_flowerpot/%s/blue_flowerpot",
        "seasonal_plant_a", "decor/festival/seasonal_plant_a/%s",
        "seasonal_plant_b", "decor/festival/seasonal_plant_b/%s",
        "seasonal_plant_c", "decor/festival/seasonal_plant_c/%s",
        "seasonal_plant_d", "decor/festival/seasonal_plant_d/%s",
        "seasonal_plant_e", "decor/festival/seasonal_plant_e/%s",
        "seasonal_plant_f", "decor/festival/seasonal_plant_f/%s"
    );

    private static ModelResourceLocation id(String path, String season) {
        return new ModelResourceLocation(ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID,
                path.formatted(season)), "standalone");
    }

    @SubscribeEvent
    public static void register(ModelEvent.RegisterAdditional event) {
        for (String path : POT_MODELS.values()) for (String season : SEASONS) event.register(id(path, season));
    }

    @SubscribeEvent
    public static void bake(ModelEvent.ModifyBakingResult event) {
        POT_MODELS.forEach((name, path) -> bake(event, name, path));
    }

    private static void bake(ModelEvent.ModifyBakingResult event, String name, String path) {
        var models = event.getModels();
        var block = net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, name));
        BakedModel[] seasons = new BakedModel[4];
        for (int s = 0; s < 4; s++) seasons[s] = Objects.requireNonNull(models.get(id(path, SEASONS[s])));
        for (BlockState state : block.getStateDefinition().getPossibleStates()) {
            var key = BlockModelShaper.stateToModelLocation(state);
            models.put(key, new Seasonal(Objects.requireNonNull(models.get(key)), seasons,
                    state.getValue(MapDecorStaticBlock.FACING),
                    state.getValue(MapDecorStaticBlock.PART) == MapDecorStaticBlock.Part.MAIN));
        }
        // Festival goods keep the Stardew sprite as their item icon; only the house flowerpot shows its season in hand.
        if (!name.equals("blue_flowerpot")) return;
        var item = new ModelResourceLocation(ResourceLocation.fromNamespaceAndPath(
                StardewCraft.MODID, name), "inventory");
        models.put(item, new Seasonal(Objects.requireNonNull(models.get(item)), seasons, Direction.NORTH, true));
    }

    private static BakedQuad rotate(BakedQuad source, Direction facing) {
        int turns = switch (facing) { case EAST -> 1; case SOUTH -> 2; case WEST -> 3; default -> 0; };
        if (turns == 0) return source;
        int[] vertices = source.getVertices().clone();
        int stride = vertices.length / 4;
        for (int i = 0; i < 4; i++) {
            int at = i * stride;
            float x = Float.intBitsToFloat(vertices[at]), z = Float.intBitsToFloat(vertices[at + 2]);
            int packed = vertices[at + 7], nx = (byte) packed, nz = (byte) (packed >> 16);
            for (int t = 0; t < turns; t++) {
                float previousX = x; x = 1 - z; z = previousX;
                int previousNx = nx; nx = -nz; nz = previousNx;
            }
            vertices[at] = Float.floatToRawIntBits(x);
            vertices[at + 2] = Float.floatToRawIntBits(z);
            vertices[at + 7] = (packed & 0xff00ff00) | (nx & 255) | ((nz & 255) << 16);
        }
        Direction face = source.getDirection();
        if (face.getAxis().isHorizontal()) for (int t = 0; t < turns; t++) face = face.getClockWise();
        return new BakedQuad(vertices, source.getTintIndex(), face, source.getSprite(), source.isShade(), source.hasAmbientOcclusion());
    }

    private static final class Seasonal extends SeasonalBlockModel implements IDynamicBakedModel {
        private final BakedModel[] seasons;
        private final List<List<BakedQuad>> quads;
        Seasonal(BakedModel original, BakedModel[] seasons, Direction facing, boolean visible) {
            super(original);
            this.seasons = seasons;
            quads = java.util.Arrays.stream(seasons).map(model -> (visible ? model.getQuads(null, null, RandomSource.create(0)) : List.<BakedQuad>of())
                    .stream().map(quad -> rotate(quad, facing)).toList()).toList();
        }
        @Override public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random) {
            return getQuads(state, side, random, ModelData.EMPTY, null);
        }
        @Override public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side,
                RandomSource random, ModelData data, @Nullable RenderType type) {
            if (side != null || (state != null && type != null && type != RenderType.cutout())) return List.of();
            return quads.get(season(data));
        }
        @Override public net.neoforged.neoforge.client.ChunkRenderTypeSet getRenderTypes(
                BlockState state, RandomSource random, ModelData data) {
            return net.neoforged.neoforge.client.ChunkRenderTypeSet.of(RenderType.cutout());
        }
        @Override public TextureAtlasSprite getParticleIcon() { return seasons[TerrainSeasonTextures.currentTextureSet()].getParticleIcon(); }
        @Override public TextureAtlasSprite getParticleIcon(ModelData data) { return seasons[season(data)].getParticleIcon(); }
        @Override public BakedModel applyTransform(ItemDisplayContext context, PoseStack pose, boolean left) {
            getTransforms().getTransform(context).apply(left, pose); return this;
        }
        @Override public List<BakedModel> getRenderPasses(ItemStack stack, boolean fabulous) { return List.of(this); }
    }
}
