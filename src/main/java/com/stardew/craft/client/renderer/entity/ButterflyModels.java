package com.stardew.craft.client.renderer.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.model.nativebb.BlockbenchAssets;
import com.stardew.craft.client.model.nativebb.BlockbenchFrame;
import com.stardew.craft.client.npcnative.NativeNpcModel;
import com.stardew.craft.client.npcnative.NativeNpcPose;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

/** Timed in world space so the hutch, outdoor entities and festival effects can share the same model. */
public final class ButterflyModels {
    private static final Shape FIELD = new Shape("field_butterfly");
    private static final Shape PRISM = new Shape("prismatic_butterfly");
    public static final ResourceLocation PEARL = texture("prismatic_butterfly");

    private static ResourceLocation texture(String name) {
        return ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID,"textures/entity/butterflies/"+name+".png");
    }

    // Save data and festival visitors use the source game's base-frame IDs for their colour.
    private static final java.util.Map<Integer,ResourceLocation> COLOURS = java.util.Map.ofEntries(
            variant(160,"spring_meadow"),variant(163,"spring_fawn"),variant(166,"spring_lavender"),
            variant(180,"spring_lilac"),variant(183,"spring_sulphur"),variant(186,"spring_rose"),
            variant(128,"summer_blue"),variant(132,"summer_red"),variant(136,"summer_gold"),
            variant(148,"summer_green"),variant(152,"summer_pink"),variant(156,"summer_orange"),
            variant(169,"summer_pearl"),variant(173,"summer_midnight"),variant(480,"summer_copper"),variant(484,"summer_magenta"),
            variant(364,"island_copper"),variant(368,"island_magenta"),variant(372,"island_lime"),variant(376,"island_coral"),
            variant(397,"winter_frost"));

    private static java.util.Map.Entry<Integer,ResourceLocation> variant(int key,String name) {
        return java.util.Map.entry(key,texture(name));
    }

    public static ResourceLocation colour(int variation) { return COLOURS.getOrDefault(variation,COLOURS.get(128)); }

    public static void draw(PoseStack stack,MultiBufferSource buffers,int light,int overlay,
                            boolean prismatic,int variation,boolean capture,float yaw,float size,double seconds,int argb) {
        Shape shape=prismatic ? PRISM : FIELD;
        var model=BlockbenchAssets.get(shape.geo,shape.animation);
        if (shape.loaded!=model) {
            shape.loaded=model;
            shape.pose=new NativeNpcPose(model);
        }
        var pose=shape.pose;
        pose.reset();
        pose.apply(capture && prismatic ? "capture" : "flutter",seconds);
        ResourceLocation texture=prismatic ? PEARL : colour(variation);
        RenderType type=(argb>>>24)==255 ? RenderType.entityCutoutNoCull(texture) : RenderType.entityTranslucent(texture);
        stack.pushPose();
        stack.mulPose(Axis.YP.rotationDegrees(180-yaw));
        stack.scale(size/16,size/16,size/16);
        new BlockbenchFrame(model,pose).render(stack,buffers,new BlockbenchFrame.Material() {
            @Override public RenderType type(int bone) { return type; }
            @Override public int light(int bone) { return light; }
        },overlay,argb);
        stack.popPose();
    }

    private static final class Shape {
        final ResourceLocation geo,animation;
        NativeNpcModel loaded;
        NativeNpcPose pose;
        Shape(String id) {
            geo=ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID,"geo/entity/"+id+".geo.json");
            animation=ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID,"animations/entity/"+id+".animation.json");
        }
    }

    private ButterflyModels() {}
}
