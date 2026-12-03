package com.stardew.craft.client.monsternative;

import com.google.gson.Gson;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.client.npcnative.NativeNpcModel;
import com.stardew.craft.client.npcnative.NativeNpcPose;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.entity.monster.MineBlueSquidEntity;
import com.stardew.craft.entity.projectile.BlueSquidBubbleEntity;
import java.util.List;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import org.joml.Matrix3f;
import org.joml.Vector3f;

import com.stardew.craft.port.PortVertex;
@SuppressWarnings("removal")
@EventBusSubscriber(modid="stardewcraft",bus=EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class NativeBlueSquidRenderer extends EntityRenderer<MineBlueSquidEntity> {
    private static final String PREFIX="animation.blue_squid.";
    private static final List<String> ACTIONS=List.of("hover","pulse","charge","release","hit","death");
    private static final ResourceLocation TEXTURE=new ResourceLocation("stardewcraft:textures/entity/monster_native/blue_squid.png");
    private static final ResourceLocation BUBBLE=new ResourceLocation("stardewcraft:textures/entity/monster_native/blue_squid_bubble.png");
    private static volatile NativeNpcModel model;
    private NativeNpcModel previousModel;
    private final WeakHashMap<MineBlueSquidEntity,Motion> motions=new WeakHashMap<>();
    private final Vector3f vertex=new Vector3f(),normal=new Vector3f();
    private final Matrix3f normalMatrix=new Matrix3f();

    public NativeBlueSquidRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius=.28F;
    }

    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.BLUE_SQUID.get(),NativeBlueSquidRenderer::new);
        event.registerEntityRenderer(ModEntities.BLUE_SQUID_BUBBLE.get(),BubbleRenderer::new);
    }

    @SubscribeEvent public static void reload(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener)resources->{
            var id=new ResourceLocation("stardewcraft:monster_native/blue_squid.json");
            try(var reader=resources.getResourceOrThrow(id).openAsReader()) {
                var loaded=new Gson().fromJson(reader,NativeNpcModel.class);
                if(loaded==null || loaded.version()!=1 || loaded.quads().isEmpty()
                        || !TEXTURE.toString().equals(loaded.texture()) || ACTIONS.stream().anyMatch(clip->!loaded.clips().containsKey(PREFIX+clip)))
                    throw new IllegalArgumentException("Incomplete blue squid asset");
                resources.getResourceOrThrow(TEXTURE);
                resources.getResourceOrThrow(BUBBLE);
                model=loaded;
            } catch(Exception e) {
                throw new IllegalStateException("Cannot reload "+id,e);
            }
        });
    }

    @Override public ResourceLocation getTextureLocation(MineBlueSquidEntity entity) { return TEXTURE; }
    @Override protected boolean shouldShowName(MineBlueSquidEntity entity) { return false; }

    @Override public void render(MineBlueSquidEntity entity,float yaw,float partialTick,PoseStack stack,
                                 MultiBufferSource buffers,int light) {
        var current=model;
        if(current==null || entity.isInvisible()) return;
        double dying=entity.deathTime>0?(entity.deathTime+partialTick)/20.:0;
        if(dying>=.55) return;
        if(previousModel!=current) { motions.clear();previousModel=current; }
        var motion=motions.computeIfAbsent(entity,key->new Motion(current));
        motion.sample(entity,partialTick,dying);
        var matrices=motion.pose.matrices();
        stack.pushPose();
        stack.mulPose(Axis.YP.rotationDegrees(180-Mth.rotLerp(partialTick,entity.yRotO,entity.getYRot())));
        stack.pushPose();
        stack.scale(1F/16,1F/16,1F/16);
        var draw=buffers.getBuffer(dying>0?RenderType.entityTranslucent(TEXTURE):RenderType.entityCutout(TEXTURE));
        int overlay=OverlayTexture.pack(0,OverlayTexture.v(entity.hurtTime>0));
        int alpha=dying>0?(int)(255*(1-dying/.55)):255;
        for(var quad:current.quads()) {
            var transform=matrices[quad.bone()];
            transform.normal(normalMatrix).transform(normal.set(quad.normal())).normalize();
            for(var v:quad.vertices()) {
                transform.transformPosition(vertex.set(v[0],v[1],v[2]));
                PortVertex.of(draw).addVertex(stack.last().pose(),vertex.x,vertex.y,vertex.z).setColor(255,255,255,alpha)
                        .setUv(v[3],v[4]).setLight(light).setOverlay(overlay).setNormal(stack.last(),normal.x,normal.y,normal.z).endVertex();
            }
        }
        stack.popPose();
        double charge=entity.animationTime(partialTick);
        if(dying==0 && entity.phase()==MineBlueSquidEntity.CHARGE && charge>.35) {
            float forming=(float)com.stardew.craft.port.PortJava.clamp((charge-.35)/.65,0,1);
            BubbleRenderer.drawAt(stack,buffers,new Vec3(0,.38,-.36),charge*18,.32F+.58F*forming,.28F+.54F*forming);
        }
        stack.popPose();
        super.render(entity,yaw,partialTick,stack,buffers,light);
    }

    private static final class Motion {
        private final NativeNpcPose pose, previous;
        private int sequence=-1;
        private boolean wasDying;
        private double changeTime;

        Motion(NativeNpcModel model) {
            pose=new NativeNpcPose(model);
            previous=new NativeNpcPose(model);
        }

        void sample(MineBlueSquidEntity entity,float partial,double dying) {
            double time=(entity.level().getGameTime()+(double)partial)/20.;
            if(sequence!=entity.actionSequence() || wasDying!=(dying>0)) {
                previous.copyFrom(pose);
                changeTime=sequence<0?time-.15:time;
                sequence=entity.actionSequence();wasDying=dying>0;
            }
            int phase=entity.phase();
            pose.reset();
            String clip=PREFIX+ACTIONS.get(dying>0?5:phase);
            pose.apply(clip,dying>0?dying:phase==MineBlueSquidEntity.HOVER?time:entity.animationTime(partial));
            double blend=com.stardew.craft.port.PortJava.clamp((time-changeTime)/.12,0,1);
            pose.blendFrom(previous,1-blend*blend*(3-2*blend));
        }
    }

    private static final class BubbleRenderer extends EntityRenderer<BlueSquidBubbleEntity> {
        BubbleRenderer(EntityRendererProvider.Context context) { super(context); }
        @Override public ResourceLocation getTextureLocation(BlueSquidBubbleEntity entity) { return BUBBLE; }
        @Override public void render(BlueSquidBubbleEntity entity,float yaw,float partial,PoseStack stack,
                                     MultiBufferSource buffers,int light) {
            double time=(entity.tickCount+partial);
            Vec3 origin=new Vec3(Mth.lerp(partial,entity.xOld,entity.getX()),Mth.lerp(partial,entity.yOld,entity.getY()),Mth.lerp(partial,entity.zOld,entity.getZ()));
            var positions=entity.tail();
            for(int i=positions.size()-1;i>=1;i--)
                drawAt(stack,buffers,positions.get(i).subtract(origin),time-i,.64F-i*.13F,1-i*.13F);
            drawAt(stack,buffers,Vec3.ZERO,time,1,1);
        }
        private static void drawAt(PoseStack stack,MultiBufferSource buffers,Vec3 offset,double time,float alpha,float size) {
            stack.pushPose();
            stack.translate(offset.x,offset.y+.16,offset.z);
            stack.mulPose(Axis.YP.rotationDegrees((float)(time*10)));
            stack.scale(size*.82F/16,size*.82F/16,size*.82F/16);
            NativeShamanCurseRenderer.drawGeometry(stack,buffers.getBuffer(RenderType.entityTranslucentCull(BUBBLE)),alpha);
            stack.popPose();
        }
    }
}
