package com.stardew.craft.client.renderer.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.client.monsternative.NativeBatRenderer;
import com.stardew.craft.client.weapon.glow.PixelCanvas;
import com.stardew.craft.interior.FarmCaveLayout;
import com.stardew.craft.interior.FruitBatRoost;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.joml.Vector3f;

public final class FruitBatRoostRenderer extends EntityRenderer<FruitBatRoost> {
    private static final ResourceLocation BAT = ResourceLocation.parse("stardewcraft:textures/entity/monster_native/bat.png");
    // Relative positions just inside the seven wall recesses of the 3D cave.
    private static final Eye[] EYES = {
            new Eye(5.35f,5.45f,6.25f,60,0), new Eye(9.45f,5.85f,6.15f,40,10),
            new Eye(6.30f,5.35f,12.75f,32,5), new Eye(12.72f,5.7f,7.85f,56,15),
            new Eye(12.7f,5.2f,10.6f,44,15), new Eye(3.3f,5.3f,9.9f,48,6),
            new Eye(3.35f,5.55f,8.4f,68,13)
    };
    private record Eye(float x,float y,float z,int interval,int delay) {}
    private final NativeBatRenderer bats;

    public FruitBatRoostRenderer(EntityRendererProvider.Context context) { super(context); bats = new NativeBatRenderer(context); }
    @Override public ResourceLocation getTextureLocation(FruitBatRoost scene) { return BAT; }
    @Override public boolean shouldRender(FruitBatRoost scene, Frustum frustum, double x,double y,double z) {
        return FarmCaveLayout.contains(scene.blockPosition(), BlockPos.containing(x,y,z));
    }
    @Override public void render(FruitBatRoost scene, float yaw, float partial, PoseStack stack, MultiBufferSource buffers, int light) {
        var camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        var right = new Vector3f(1,0,0).rotate(camera.rotation());
        var up = new Vector3f(0,1,0).rotate(camera.rotation());
        long now = scene.level().getGameTime(), elapsed = now - scene.sceneStart();
        for (var eye : EYES) {
            if (elapsed < eye.delay) continue;
            int frame = (int)((elapsed - eye.delay) / eye.interval % 3);
            if (frame == 2) continue;
            int rgb = frame == 0 ? 0xc94738 : 0x672924;
            var center = new Vector3f(eye.x,eye.y,eye.z);
            PixelCanvas.square(buffers,stack.last().pose(),center,right,up,.058f,rgb);
            PixelCanvas.square(buffers,stack.last().pose(),center.fma(.14f,right),right,up,.058f,rgb);
        }
        for (var flight : scene.flights()) {
            double age = now - flight.start() + partial;
            if (age >= flight.duration()) continue;
            var p = flight.at(age);
            if (!flight.visible(p)) continue;
            var delta = flight.at(age+.1).subtract(p);
            int shade = flight.straight() ? 0 : LevelRenderer.getLightColor(scene.level(), BlockPos.containing(scene.position().add(p)));
            stack.pushPose();
            stack.translate(p.x,p.y,p.z);
            stack.mulPose(Axis.YP.rotationDegrees((float)-Math.toDegrees(Math.atan2(delta.x,-delta.z))));
            stack.scale(.044f,.044f,.044f);
            bats.drawFlying(age/20,stack,buffers,shade);
            stack.popPose();
        }
    }
}
