package com.stardew.craft.client.renderer.entity;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.client.model.nativebb.BlockbenchEntityRenderer;
import com.stardew.craft.client.model.nativebb.BlockbenchModel;
import com.stardew.craft.entity.passive.RabbitSighted;
import com.stardew.craft.entity.passive.WildRabbit;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Quaternionf;

public final class WildRabbitRenderer extends BlockbenchEntityRenderer<WildRabbit> {
    private static final ResourceLocation GEO = new ResourceLocation("stardewcraft:geo/entity/wild_rabbit.geo.json");
    private static final ResourceLocation BROWN = new ResourceLocation("stardewcraft:textures/entity/wild_rabbit.png");
    private static final ResourceLocation WINTER = new ResourceLocation("stardewcraft:textures/entity/wild_rabbit_winter.png");
    private static final ResourceLocation MOTION = new ResourceLocation("stardewcraft:animations/entity/wild_rabbit.animation.json");
    private final Map<WildRabbit,Integer> checked = new WeakHashMap<>();

    public WildRabbitRenderer(EntityRendererProvider.Context context) {
        super(context,new BlockbenchModel<>() {
            @Override public ResourceLocation getModelResource(WildRabbit rabbit) { return GEO; }
            @Override public ResourceLocation getTextureResource(WildRabbit rabbit) { return rabbit.winter() ? WINTER : BROWN; }
            @Override public ResourceLocation getAnimationResource(WildRabbit rabbit) { return MOTION; }
        });
    }

    @Override public void render(WildRabbit rabbit, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        super.render(rabbit,yaw,partial,pose,buffers,light);
        if (rabbit.running() || rabbit.tickCount - checked.getOrDefault(rabbit,-4) < 4) return;
        checked.put(rabbit,rabbit.tickCount);
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.player.isSpectator()) return;
        var camera = mc.gameRenderer.getMainCamera();
        var fromCamera = rabbit.getBoundingBox().getCenter().subtract(camera.getPosition()).toVector3f();
        new Quaternionf(camera.rotation()).conjugate().transform(fromCamera);
        if (fromCamera.z >= 0) return;
        var projection = RenderSystem.getProjectionMatrix();
        var window = mc.getWindow();
        // Half a source tile inset from each edge, converted to the current viewport.
        double insetX = Math.min(.25,64.0/window.getWidth());
        double insetY = Math.min(.25,64.0/window.getHeight());
        if (Math.abs(fromCamera.x * projection.m00()) < -fromCamera.z*(1-insetX)
                && Math.abs(fromCamera.y * projection.m11()) < -fromCamera.z*(1-insetY)
                && mc.player.hasLineOfSight(rabbit))
            PacketDistributor.sendToServer(new RabbitSighted(rabbit.getId()));
    }
}
