package com.stardew.craft.client.model;

import com.stardew.craft.client.model.terrain.SeasonalBlockModel;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.client.hud.StardewTimeHud;
import com.stardew.craft.client.model.terrain.TerrainSeasonTextures;
import com.stardew.craft.tree.WildTrees;
import com.stardew.craft.tree.ForestCanopySnow;
import com.stardew.craft.core.ModDimensions;
import java.util.List;
import java.util.Objects;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.IDynamicBakedModel;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;

/** Authored foliage replaces multiply tinting; the saved prefab and its variant never change. */
@SuppressWarnings("removal")
@EventBusSubscriber(modid = StardewCraft.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class WildTreeSeasonModels {
    private static final String[] SEASONS = {"spring", "summer", "fall", "winter"};
    private static final ModelProperty<Boolean> SNOW_EXPOSED = new ModelProperty<>();

    private WildTreeSeasonModels() {}

    private static ModelResourceLocation id(String species, int season, String part) {
        return new ModelResourceLocation(ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID,
                "block/tree/" + species + "/" + SEASONS[season] + "/" + part), "standalone");
    }

    private static ModelResourceLocation winterGreenOakBranch(BlockState state) {
        var section = (IntegerProperty) state.getBlock().getStateDefinition().getProperty("section");
        return id("green_rain_tree_10", 3, "branch_" + state.getValue(section));
    }

    @SubscribeEvent
    public static void register(ModelEvent.RegisterAdditional event) {
        for (var state : ModBlocks.GREEN_RAIN_TREE_10_BARE_BRANCH.get().getStateDefinition().getPossibleStates()) {
            event.register(winterGreenOakBranch(state));
        }
        PineCanopyModels.register(event);
        TreeMossModels.register(event);
        for (String species : List.of("blossom", "fine", "pointed", "seasonal_blossom"))
            for (int s = 0; s < 4; s++) event.register(id(species, s, "leaves"));
        for (String species : List.of("forest", "broadleaf")) {
            for (int s = 0; s < 4; s++) event.register(id(species, s, "leaves"));
            event.register(id(species, 3, "leaves_sheltered"));
        }
        for (var tree : WildTrees.TIMBER_TREES) {
            for (int s = 0; s < 4; s++) event.register(id(tree.id(), s, "leaves"));
            if (tree != WildTrees.MYSTIC_TREE) event.register(id(tree.id(), 3, "branch"));
        }
    }

    @SubscribeEvent
    public static void bake(ModelEvent.ModifyBakingResult event) {
        var decorative = List.of(ModBlocks.BLOSSOM_LEAVES, ModBlocks.FINE_LEAVES, ModBlocks.POINTED_LEAVES);
        var names = List.of("blossom", "fine", "pointed");
        for (int i = 0; i < decorative.size(); i++) {
            BakedModel[] models = new BakedModel[4];
            for (int s = 0; s < 4; s++) models[s] = Objects.requireNonNull(event.getModels().get(id(names.get(i), s, "leaves")));
            wrap(event, decorative.get(i).get(), models, true);
        }
        // Builder foliage follows the shared calendar in every dimension, including workshops.
        BakedModel[] colorful = new BakedModel[4];
        for (int s = 0; s < 4; s++) colorful[s] = Objects.requireNonNull(event.getModels().get(id("seasonal_blossom", s, "leaves")));
        Block colorfulBlock = ModBlocks.SEASONAL_BLOSSOM_LEAVES.get();
        for (BlockState state : colorfulBlock.getStateDefinition().getPossibleStates()) {
            var location = BlockModelShaper.stateToModelLocation(state);
            event.getModels().put(location, new SeasonalModel(event.getModels().get(location), colorful, true, null, true));
        }
        var colorfulItem = new ModelResourceLocation(ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID,
                "seasonal_blossom_leaves"), "inventory");
        event.getModels().put(colorfulItem, new SeasonalModel(event.getModels().get(colorfulItem), colorful, true, null, true));
        var canopyBlocks = List.of(ModBlocks.FOREST_LEAVES, ModBlocks.BROADLEAF_LEAVES);
        var canopyNames = List.of("forest", "broadleaf");
        for (int i = 0; i < canopyBlocks.size(); i++) {
            BakedModel[] models = new BakedModel[4];
            for (int s = 0; s < 4; s++) models[s] = Objects.requireNonNull(event.getModels().get(id(canopyNames.get(i), s, "leaves")));
            BakedModel sheltered = Objects.requireNonNull(event.getModels().get(id(canopyNames.get(i), 3, "leaves_sheltered")));
            wrap(event, canopyBlocks.get(i).get(), models, true, sheltered);
        }
        for (var tree : WildTrees.TIMBER_TREES) {
            BakedModel[] leaves = new BakedModel[4];
            for (int s = 0; s < 4; s++) leaves[s] = Objects.requireNonNull(event.getModels().get(id(tree.id(), s, "leaves")));
            if (tree != WildTrees.PINE) wrap(event, tree.modernLeaves().get(), leaves, true);
            if (tree == WildTrees.OAK) wrap(event, ModBlocks.OAK_LEAVES_QUESTION.get(), leaves, true);
            if (tree != WildTrees.MYSTIC_TREE) {
                BakedModel base = Objects.requireNonNull(event.getModels().get(
                        BlockModelShaper.stateToModelLocation(tree.modernBranch().get().defaultBlockState())));
                wrap(event, tree.modernBranch().get(), new BakedModel[]{base, base, base,
                        Objects.requireNonNull(event.getModels().get(id(tree.id(), 3, "branch")))}, false);
            }
        }
        // Existing tree inventories retain their normal appearance; the new builder leaf follows the calendar.
        for (var state : ModBlocks.GREEN_RAIN_TREE_10_BARE_BRANCH.get().getStateDefinition().getPossibleStates()) {
            var key = BlockModelShaper.stateToModelLocation(state);
            var bare = Objects.requireNonNull(event.getModels().get(key));
            var snowy = Objects.requireNonNull(event.getModels().get(winterGreenOakBranch(state)));
            event.getModels().put(key, new SeasonalModel(bare, new BakedModel[]{bare, bare, bare, snowy}, false, bare));
        }
        PineCanopyModels.bake(event);
        TreeMossModels.bake(event);
    }

    private static void wrap(ModelEvent.ModifyBakingResult event, Block block, BakedModel[] seasons, boolean leaves) {
        wrap(event, block, seasons, leaves, null);
    }

    private static void wrap(ModelEvent.ModifyBakingResult event, Block block, BakedModel[] seasons,
                             boolean leaves, @Nullable BakedModel shelteredWinter) {
        for (BlockState state : block.getStateDefinition().getPossibleStates()) {
            var location = BlockModelShaper.stateToModelLocation(state);
            var hedge = com.stardew.craft.block.tree.FestivalOakLeavesBlock.HEDGE;
            if (state.hasProperty(hedge) && state.getValue(hedge)) {
                event.getModels().put(location, seasons[1]);
                continue;
            }
            event.getModels().put(location, new SeasonalModel(Objects.requireNonNull(event.getModels().get(location)), seasons, leaves, shelteredWinter));
        }
    }

    private static final class SeasonalModel extends SeasonalBlockModel implements IDynamicBakedModel {
        private final BakedModel[] seasons;
        private final boolean leaves;
        @Nullable private final BakedModel shelteredWinter;
        private final boolean calendarEverywhere;

        SeasonalModel(BakedModel original, BakedModel[] seasons, boolean leaves, @Nullable BakedModel shelteredWinter) {
            this(original, seasons, leaves, shelteredWinter, false);
        }

        SeasonalModel(BakedModel original, BakedModel[] seasons, boolean leaves,
                      @Nullable BakedModel shelteredWinter, boolean calendarEverywhere) {
            super(original);
            this.calendarEverywhere = calendarEverywhere;
            this.seasons = seasons;
            this.leaves = leaves;
            this.shelteredWinter = shelteredWinter;
        }

        private boolean seasonal() {
            var level = Minecraft.getInstance().level;
            return level != null && (calendarEverywhere || level.dimension().equals(ModDimensions.STARDEW_VALLEY)) && StardewTimeHud.isTimeSynced();
        }

        private BakedModel current() {
            return seasonal() ? seasons[TerrainSeasonTextures.currentTextureSet()] : originalModel;
        }

        private BakedModel current(ModelData data) {
            if (!seasonal()) return originalModel;
            int set = season(data);
            BakedModel model = seasons[set];
            return shelteredWinter != null && set == 3 && Boolean.FALSE.equals(data.get(SNOW_EXPOSED))
                    ? shelteredWinter : model;
        }

        @Override public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
            var parent = super.getModelData(level,pos,state,data);
            return shelteredWinter == null ? parent
                    : parent.derive().with(SNOW_EXPOSED, ForestCanopySnow.exposed(level, pos)).build();
        }

        @Override public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random) {
            return current().getQuads(state, side, random);
        }
        @Override public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side,
                RandomSource random, ModelData data, @Nullable RenderType type) {
            return current(data).getQuads(state, side, random, data, type);
        }
        @Override public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource random, ModelData data) {
            return leaves ? ChunkRenderTypeSet.of(RenderType.cutoutMipped()) : current(data).getRenderTypes(state, random, data);
        }
        @Override public TextureAtlasSprite getParticleIcon() { return current().getParticleIcon(); }
        @Override public TextureAtlasSprite getParticleIcon(ModelData data) { return current(data).getParticleIcon(data); }
        @Override public BakedModel applyTransform(net.minecraft.world.item.ItemDisplayContext context,
                com.mojang.blaze3d.vertex.PoseStack pose, boolean leftHand) {
            if (!calendarEverywhere) return super.applyTransform(context, pose, leftHand);
            getTransforms().getTransform(context).apply(leftHand, pose);
            return this; // Keep seasonal quads after GUI/hand/drop transforms resolve.
        }
        @Override public List<BakedModel> getRenderPasses(ItemStack stack, boolean fabulous) { return List.of(this); }
    }
}
