package com.stardew.craft.client.renderer.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.communitycenter.CinemaBird;
import com.stardew.craft.client.model.nativebb.BlockbenchEntityRenderer;
import com.stardew.craft.client.model.nativebb.BlockbenchModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

public final class CinemaBirdRenderer extends BlockbenchEntityRenderer<CinemaBird> {
    private record Assets(ResourceLocation model, ResourceLocation texture, ResourceLocation animation) {
        Assets(String mesh, String skin, String clips) {
            this(resource("geo/entity/"+mesh+".geo.json"),resource("textures/entity/"+skin+".png"),
                    resource("animations/entity/"+clips+".animation.json"));
        }
    }
    private static final Assets BROWN = new Assets("ground_bird","ground_bird_brown","perching_bird");
    private static final Assets BLUE = new Assets("ground_bird_blue","ground_bird_blue","perching_bird");
    private static final Assets WHITE = new Assets("perching_bird_white","perching_bird_white","perching_bird");
    private static final Assets RED = new Assets("ground_bird_red","ground_bird_red","perching_bird");
    private static final Assets OWL = new Assets("owl","owl","owl");
    private static final Assets CROW = new Assets("crow","crow","crow");

    private static ResourceLocation resource(String name) { return ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID,name); }

    private static Assets assets(CinemaBird bird) {
        return switch (bird.plumage()) {
            case BROWN -> BROWN;
            case BLUE -> BLUE;
            case WHITE -> WHITE;
            case RED -> RED;
            case CROW -> CROW;
            case OWL -> OWL;
        };
    }

    public CinemaBirdRenderer(EntityRendererProvider.Context context) {
        super(context,new BlockbenchModel<>() {
            @Override public ResourceLocation getModelResource(CinemaBird bird) { return assets(bird).model; }
            @Override public ResourceLocation getTextureResource(CinemaBird bird) { return assets(bird).texture; }
            @Override public ResourceLocation getAnimationResource(CinemaBird bird) { return assets(bird).animation; }
        });
        shadowRadius = .16F;
    }

    @Override public void render(CinemaBird bird, float yaw, float partialTick, PoseStack stack, MultiBufferSource buffers, int light) {
        stack.pushPose();
        if (bird.plumage()==CinemaBird.Plumage.CROW) stack.scale(.52F,.52F,.52F);
        if (bird.plumage()==CinemaBird.Plumage.OWL) stack.scale(.70F,.70F,.70F);
        super.render(bird,yaw,partialTick,stack,buffers,light);
        stack.popPose();
    }
}
