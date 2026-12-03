/*
 * Adapted from NeoForge SeparateTransformsModel, Copyright (c) Forge Development LLC and contributors.
 * SPDX-License-Identifier: LGPL-2.1-only
 */
package com.stardew.craft.platform.fabric.client.model;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.vertex.PoseStack;
import io.github.fabricators_of_create.porting_lib.models.geometry.IGeometryBakingContext;
import io.github.fabricators_of_create.porting_lib.models.geometry.IGeometryLoader;
import io.github.fabricators_of_create.porting_lib.models.geometry.IUnbakedGeometry;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.client.renderer.block.model.BlockModel;
import net.minecraft.client.renderer.block.model.ItemModelGenerator;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelBakery;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.client.resources.model.UnbakedModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.ItemDisplayContext;

public final class SeparateTransformsGeometry implements IUnbakedGeometry<SeparateTransformsGeometry> {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("neoforge", "separate_transforms");
    public static final IGeometryLoader<SeparateTransformsGeometry> LOADER = SeparateTransformsGeometry::read;
    private final BlockModel base;
    private final Map<ItemDisplayContext, BlockModel> perspectives;

    private SeparateTransformsGeometry(BlockModel base, Map<ItemDisplayContext, BlockModel> perspectives) {
        this.base = base;
        this.perspectives = perspectives;
    }

    private static SeparateTransformsGeometry read(JsonObject json, JsonDeserializationContext parser) {
        BlockModel base = child(GsonHelper.getAsJsonObject(json, "base"), parser);
        var perspectives = new EnumMap<ItemDisplayContext, BlockModel>(ItemDisplayContext.class);
        var specified = GsonHelper.getAsJsonObject(json, "perspectives");
        for (var display : ItemDisplayContext.values()) {
            String key = display.getSerializedName();
            if (specified.has(key)) perspectives.put(display, child(specified.getAsJsonObject(key), parser));
        }
        return new SeparateTransformsGeometry(base, perspectives);
    }

    private static BlockModel child(JsonObject json, JsonDeserializationContext parser) {
        // The shipped item_layers icons are ordinary generated sprites. Preserve all texture slots,
        // including the paint/tint layer, and let ItemModelGenerator extrude them during baking.
        if ("neoforge:item_layers".equals(GsonHelper.getAsString(json, "loader", ""))
                && "minecraft:item/generated".equals(GsonHelper.getAsString(json, "parent", ""))
                && json.keySet().equals(java.util.Set.of("loader", "parent", "textures"))) {
            json = json.deepCopy();
            json.remove("loader");
        }
        return parser.deserialize(json, BlockModel.class);
    }

    @Override public void resolveParents(Function<ResourceLocation, UnbakedModel> models, IGeometryBakingContext context) {
        base.resolveParents(models);
        perspectives.values().forEach(model -> model.resolveParents(models));
    }

    @Override public BakedModel bake(IGeometryBakingContext context, ModelBaker baker,
            Function<Material, TextureAtlasSprite> sprites, ModelState state, ItemOverrides overrides) {
        Function<BlockModel, BakedModel> bakeChild = model -> {
            // An embedded item/generated icon needs the same sprite extrusion as a top-level item model.
            if (model.getRootModel() == ModelBakery.GENERATION_MARKER) {
                return new ItemModelGenerator().generateBlockModel(sprites, model).bake(baker, model, sprites, state, false);
            }
            return model.bake(baker, model, sprites, state, context.useBlockLight());
        };
        var views = new EnumMap<ItemDisplayContext, BakedModel>(ItemDisplayContext.class);
        perspectives.forEach((display, model) -> views.put(display, bakeChild.apply(model)));
        var particle = sprites.apply(context.getMaterial("particle"));
        return new BakedModelWrapper<>(bakeChild.apply(base)) {
            @Override public BakedModel applyTransform(ItemDisplayContext display, PoseStack pose, boolean leftHand) {
                return BakedModels.applyTransform(views.getOrDefault(display, originalModel), display, pose, leftHand);
            }
            @Override public boolean useAmbientOcclusion() { return context.useAmbientOcclusion(); }
            @Override public boolean isGui3d() { return context.isGui3d(); }
            @Override public boolean usesBlockLight() { return context.useBlockLight(); }
            @Override public boolean isCustomRenderer() { return false; }
            @Override public ItemOverrides getOverrides() { return overrides; }
            @Override public TextureAtlasSprite getParticleIcon() { return particle; }
            @Override public ItemTransforms getTransforms() { return ItemTransforms.NO_TRANSFORMS; }
        };
    }
}
