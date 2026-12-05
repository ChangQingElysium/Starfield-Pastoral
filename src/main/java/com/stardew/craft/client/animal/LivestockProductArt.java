package com.stardew.craft.client.animal;

import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.model.nativebb.BlockbenchAssets;
import com.stardew.craft.client.model.nativebb.BlockbenchFrame;
import com.stardew.craft.client.npcnative.NativeNpcPose;
import com.stardew.craft.item.ModItems;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** Grounded farm products. Incubators also use the egg models. */
public final class LivestockProductArt {
    private static final LivestockProductArt WHITE = new LivestockProductArt("egg_white", "egg_white");
    private static final LivestockProductArt BROWN = new LivestockProductArt("egg_white", "egg_brown");
    private static final LivestockProductArt LARGE_WHITE = new LivestockProductArt("large_egg_white", "large_egg_white");
    private static final LivestockProductArt LARGE_BROWN = new LivestockProductArt("large_egg_white", "large_egg_brown");
    private static final LivestockProductArt VOID_EGG = new LivestockProductArt("void_egg", "void_egg");
    private static final LivestockProductArt GOLDEN_EGG = new LivestockProductArt("golden_egg", "golden_egg");

    private static final LivestockProductArt OSTRICH_EGG = new LivestockProductArt("ostrich_egg", "ostrich_egg");
    private static final LivestockProductArt TRUFFLE = new LivestockProductArt("truffle", "truffle");

    private static final LivestockProductArt DINOSAUR_EGG = new LivestockProductArt("dinosaur_egg", "dinosaur_egg");
    private static final LivestockProductArt DUCK_EGG = new LivestockProductArt("duck_egg", "duck_egg");
    private static final LivestockProductArt DUCK_FEATHER = new LivestockProductArt("duck_feather", "duck_feather");

    private static final LivestockProductArt WOOL = new LivestockProductArt("wool", "wool");
    private static final LivestockProductArt RABBITS_FOOT = new LivestockProductArt("rabbits_foot", "rabbits_foot");

    public static LivestockProductArt forStack(ItemStack stack) {
        if (stack.is(ModItems.OSTRICH_EGG.get())) return OSTRICH_EGG;
        if (stack.is(ModItems.TRUFFLE.get())) return TRUFFLE;
        if (stack.is(ModItems.WOOL.get())) return WOOL;
        if (stack.is(ModItems.RABBITS_FOOT.get())) return RABBITS_FOOT;
        if (stack.is(ModItems.DINOSAUR_EGG.get())) return DINOSAUR_EGG;
        if (stack.is(ModItems.DUCK_EGG.get())) return DUCK_EGG;
        if (stack.is(ModItems.DUCK_FEATHER.get())) return DUCK_FEATHER;
        if (stack.is(ModItems.GOLDEN_EGG.get())) return GOLDEN_EGG;
        if (stack.is(ModItems.VOID_EGG.get())) return VOID_EGG;
        if (stack.is(ModItems.EGG_WHITE.get())) return WHITE;
        if (stack.is(ModItems.EGG_BROWN.get())) return BROWN;
        if (stack.is(ModItems.LARGE_EGG_WHITE.get())) return LARGE_WHITE;
        if (stack.is(ModItems.LARGE_EGG_BROWN.get())) return LARGE_BROWN;
        return null;
    }

    private final ResourceLocation geometry;
    private final ResourceLocation texture;
    private BlockbenchFrame frame;

    private LivestockProductArt(String shape, String shell) {
        geometry = ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "geo/entity/animal/ground/" + shape + ".geo.json");
        texture = ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "textures/entity/animal/ground/" + shell + ".png");
    }

    ResourceLocation texture() { return texture; }

    public void render(PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        var model = BlockbenchAssets.get(geometry, null);
        if (frame == null || frame.model() != model) frame = new BlockbenchFrame(model, new NativeNpcPose(model));
        pose.pushPose();
        // The disguise shell and loose truffle share one model unit per world pixel.
        float scale = (this == TRUFFLE ? 1f : .625f) / 16;
        pose.scale(scale, scale, scale);
        var shell = RenderType.entityCutoutNoCull(texture);
        frame.render(pose, buffers, new BlockbenchFrame.Material() {
            @Override public RenderType type(int bone) { return shell; }
            @Override public int light(int bone) { return light; }
        }, overlay, 0xFFFFFFFF);
        pose.popPose();
    }
}
