package com.stardew.craft.client.fishing;

import com.stardew.craft.port.PortCamera;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.client.npcnative.NativeNpcModel;
import com.stardew.craft.client.npcnative.NativeNpcPose;
import com.stardew.craft.cutscene.runtime.EventActorEntity;
import com.stardew.craft.festival.trout.DerbyAnglers.Station;
import com.stardew.craft.item.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** The rod lives in the hand rig. The other end of its line lives on the actual river surface. */
public final class DerbyAnglerLine {
    private final ResourceLocation shellTexture;
    private NativeNpcModel model;
    private Vector3f tipOrigin;
    public DerbyAnglerLine(Station station) {
        shellTexture = FishingRigAssets.resource("textures/entity/fishing_native/bobbers/derby_"+station.floatColor()+".png");
    }

    public void render(EventActorEntity actor, NativeNpcModel asset, NativeNpcPose pose, float yaw,
                       double seconds, float partial, PoseStack stack, MultiBufferSource buffers, int light) {
        if (actor.isInvisible()) return;
        var station = com.stardew.craft.festival.trout.DerbyAnglers.forModel(actor.getNpcId());
        if (station == null || station.floatColor() < 0) return;
        var water = station.water();
        var fluid = actor.level().getFluidState(water);
        var bobber = FishingBobberModels.get(0);
        if (!fluid.is(FluidTags.WATER) || bobber==null) return;
        if (model!=asset) {
            model=asset;
            tipOrigin=new Vector3f(asset.bones().stream().filter(b -> b.name().equals("line_tip")).findFirst().orElseThrow().origin());
        }
        var transform = new Matrix4f().rotateY((float)Math.toRadians(180-yaw)).scale(1/16f)
                .translate(0,asset.profile().groundOffset(),0).mul(pose.boneMatrix("line_tip"));
        var tip = new Vec3(transform.transformPosition(new Vector3f(tipOrigin)));
        boolean reel = actor.getCustomAnimationName().equals("reel");
        double ripple = .018*Math.sin((actor.level().getGameTime()+partial)*.10 + station.group());
        double waterline = water.getY()+fluid.getHeight(actor.level(),water)-actor.getY()+ripple;
        var afloat = new Vec3(water.getX()+.5-actor.getX(),waterline,water.getZ()+.5-actor.getZ());
        double lift = reel ? ease((seconds-.2)/.65)*(1-ease((seconds-1.52)/.86)) : 0;
        var end = afloat.lerp(tip.add(0,-.52,0),lift);
        var shell = FishingBobberModels.transform(bobber,new Matrix4f().scale(1/16f),end,0,end.y);
        var top = FishingBobberModels.anchor(shell,bobber.mainLine());
        var prev = tip;
        for (int i=1;i<=12;i++) {
            double q=i/12.0;
            var p=tip.lerp(top,q).add(0,-.27*q*(1-q)*(1-lift),0);
            FishingPresentationRenderer.line(stack,buffers,light,prev,p,.004f,0xb3ccca);
            prev=p;
        }
        FishingBobberModels.render(bobber,shell,shellTexture,stack,buffers,light);
        if (reel && (actor.derbySaying()==0 || actor.derbySaying()==6) && seconds>.25 && seconds<1.7) {
            double size=.42*ease((seconds-.25)/.2)*(1-ease((seconds-1.48)/.22));
            stack.pushPose();
            stack.translate(end.x,end.y-.16,end.z);
            stack.mulPose(PortCamera.cameraOrientation(Minecraft.getInstance().getEntityRenderDispatcher()));
            stack.mulPose(Axis.ZP.rotationDegrees((float)(-45+18*Math.sin(seconds*16))));
            stack.scale((float)size,(float)size,(float)size);
            Minecraft.getInstance().getItemRenderer().renderStatic((actor.getNpcId().startsWith("squid_angler_") ? ModItems.SQUID : ModItems.RAINBOW_TROUT).toStack(),ItemDisplayContext.FIXED,
                    light,OverlayTexture.NO_OVERLAY,stack,buffers,actor.level(),actor.getId());
            stack.popPose();
        }
    }

    private static double ease(double value) {
        double x=com.stardew.craft.port.PortJava.clamp(value,0,1);
        return x*x*(3-2*x);
    }
}
