package com.stardew.craft.client.monsternative;

import com.google.gson.Gson;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.client.npcnative.*;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.entity.monster.LavaLurkEntity;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.*;

@EventBusSubscriber(modid="stardewcraft",bus=EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class NativeLavaLurkRenderer extends EntityRenderer<LavaLurkEntity> {
    private static final ResourceLocation TEXTURE=new ResourceLocation("stardewcraft:textures/entity/monster_native/lava_lurk.png");
    private static NativeNpcModel loaded;
    private final NativeNpcPoseRenderer geometry=new NativeNpcPoseRenderer();
    private final WeakHashMap<LavaLurkEntity,Motion> motions=new WeakHashMap<>();
    private NativeNpcModel previous;
    private static final class Motion {
        final NativeNpcPose pose = new NativeNpcPose(loaded), from = new NativeNpcPose(loaded);
        String clip = "";
        double changed;
    }
    public NativeLavaLurkRenderer(EntityRendererProvider.Context context){super(context);shadowRadius=0;}
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(ModEntities.LAVA_LURK.get(),NativeLavaLurkRenderer::new);
    }
    @SubscribeEvent public static void reload(RegisterClientReloadListenersEvent e) {
        e.registerReloadListener((ResourceManagerReloadListener)resources->{
            try(var reader=resources.openAsReader(new ResourceLocation("stardewcraft:monster_native/lava_lurk.json"))) {
                var model=new Gson().fromJson(reader,NativeNpcModel.class);
                resources.getResourceOrThrow(TEXTURE);
                if (!TEXTURE.toString().equals(model.texture()) || model.clips().size()<9)
                    throw new IllegalArgumentException("Incomplete Lava Lurk model");
                loaded=model;
            } catch(Exception ex){throw new IllegalStateException("Loading Lava Lurk",ex);}
        });
    }
    @Override public ResourceLocation getTextureLocation(LavaLurkEntity e){return TEXTURE;}
    @Override public void render(LavaLurkEntity e,float yaw,float partial,PoseStack stack,MultiBufferSource buffers,int light) {
        if (loaded==null || e.isInvisible()) return;
        if (previous!=loaded){motions.clear();previous=loaded;}
        var motion=motions.computeIfAbsent(e,ignored->new Motion());
        double age=e.animationTime(partial), clock=(e.tickCount+partial)/20.;
        String clip=switch(e.phase()) {
            case LavaLurkEntity.LURKING -> "lurk";
            case LavaLurkEntity.EMERGED -> age<.6?"emerge":"idle";
            case LavaLurkEntity.FIRING -> "fire";
            case LavaLurkEntity.DIVING -> age<.6?"dive":"submerged";
            case LavaLurkEntity.RESUBMERGING -> age<.5?"resubmerge":"submerged";
            default -> "submerged";
        };
        if(e.deathTime>0) {clip="death";age=(e.deathTime+partial)/20.;}
        if (!clip.equals(motion.clip)) {
            motion.from.copyFrom(motion.pose);motion.changed=motion.clip.isEmpty()?clock-1:clock;motion.clip=clip;
        }
        motion.pose.reset();motion.pose.apply("animation.lava_lurk."+clip,age);
        if(e.hurtTime>0 && e.deathTime==0) NativeMonsterMotion.addRotationClip(loaded,motion.pose,"animation.lava_lurk.hit",(10-e.hurtTime+partial)/20.);
        double t=com.stardew.craft.port.PortJava.clamp((clock-motion.changed)/.08,0,1);
        if(t<1)motion.pose.blendFrom(motion.from,1-t*t*(3-2*t));
        stack.pushPose();
        stack.mulPose(Axis.YP.rotationDegrees(180-Mth.rotLerp(partial,e.yRotO,e.getYRot())));
        stack.scale(1/16F,1/16F,1/16F);
        geometry.renderGeometry(stack,buffers,light,loaded,motion.pose);
        stack.popPose();
        super.render(e,yaw,partial,stack,buffers,light);
    }
}
