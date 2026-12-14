package com.stardew.craft.client.cutscene;

import com.google.gson.Gson;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.gui.common.StardewObjectDialogueScreen;
import com.stardew.craft.client.npcnative.NativeNpcModel;
import com.stardew.craft.client.npcnative.NativeNpcPose;
import com.stardew.craft.client.npcnative.NativeNpcPoseRenderer;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.cutscene.network.ClientEventSeenCache;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.model.data.ModelData;

import com.stardew.craft.cutscene.runtime.EventActorEntity;
import org.joml.Vector3f;

import java.util.List;
import java.util.UUID;

import com.stardew.craft.port.PortVertex;
@EventBusSubscriber(modid=StardewCraft.MODID,value=Dist.CLIENT)
public final class EmilyRescuedParrot {
    private static final String EVENT = "emily_four_hearts_parrot";
    // The radio and rescued bird share a footprint. Retain the east-wall spot on protected old saves.
    private static BlockPos roomOrigin(ClientLevel level) {
        return level.getBlockState(new BlockPos(3,23,21)).is(com.stardew.craft.block.ModBlocks.HALEY_HOUSE.get())
                ? new BlockPos(3,24,21) : new BlockPos(12,24,22);
    }
    private static final ModelResourceLocation STAND = model("event/emily_parrot/perch");
    private static final ModelResourceLocation RADIO = model("decor/common/radio_1");
    private static final Vec3 WINDOW = new Vec3(-5.46,66.02,38.12);
    private static final Vec3 LANDED = new Vec3(-5.402,65.048,39.837);
    private static final ResourceLocation FEATHER = id("textures/event/emily_parrot/feather.png");
    private static final int CONTACT_TICK = 33;
    private static final NativeNpcPoseRenderer renderer = new NativeNpcPoseRenderer();
    private static NativeNpcModel bird;
    private static NativeNpcPose pose;
    private static UUID actorId;
    private static String cue = "";
    private static int started, impact;
    private static long reacted = Long.MIN_VALUE, lookTick = Long.MIN_VALUE;
    private static float lastYaw, nextYaw, lastPitch, nextPitch;
    private static java.lang.ref.WeakReference<ClientLevel> roomLevel = new java.lang.ref.WeakReference<>(null);

    private EmilyRescuedParrot() {}
    private static ModelResourceLocation model(String path) {
        return new ModelResourceLocation(id(path),"standalone");
    }
    private static ResourceLocation id(String path) { return new ResourceLocation(StardewCraft.MODID,path); }

    @EventBusSubscriber(modid=StardewCraft.MODID,bus=EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
    public static final class Assets {
        @SubscribeEvent public static void models(ModelEvent.RegisterAdditional e) {e.register(STAND);e.register(RADIO);}
        @SubscribeEvent public static void reload(RegisterClientReloadListenersEvent e) {
            e.registerReloadListener((ResourceManagerReloadListener) resources -> {
                try (var r = resources.getResourceOrThrow(id("island_actor_native/bridge_macaw_small.json")).openAsReader()) {
                    var base = new Gson().fromJson(r,NativeNpcModel.class);
                    var skin = id("textures/entity/event/emily_rescued_parrot.png");
                    resources.getResourceOrThrow(skin);
                    bird = new NativeNpcModel(base.version(),skin.toString(),base.bones(),base.quads(),base.clips(),base.profile());
                    pose = new NativeNpcPose(bird);
                } catch (Exception ex) { throw new IllegalStateException("Cannot load Emily's rescued macaw",ex); }
            });
        }
    }

    public static void cue(EventPlayer story,String next) {
        var emily=story.getActor("emily");
        if (emily==null) return;
        actorId=emily.getUUID();
        started=story.presentationTick();
        if ("impact".equals(next)) impact=started;
        cue=next;
    }

    @SubscribeEvent public static void draw(RenderLevelStageEvent e) {
        if (e.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES || bird==null) return;
        var mc=Minecraft.getInstance();
        if (mc.level==null || mc.level.dimension()!=ModDimensions.STARDEW_VALLEY) return;
        var eye=e.getCamera().getPosition();
        var story=EventPlayer.get();
        boolean showing=story.isRunning() && EVENT.equals(story.currentEvent().id());
        boolean visiting=story.isRunning() && EmilyDancePerformance.ID.equals(story.currentEvent().id());
        if (!showing && eye.distanceToSqr(Vec3.atCenterOf(roomOrigin(mc.level)))>14*14) return;
        var stack=e.getPoseStack(); var buffers=mc.renderBuffers().bufferSource();
        stack.pushPose();
        stack.translate(-eye.x,-eye.y,-eye.z);
        float partial=e.getPartialTick();
        if (showing) {
            var actor=story.getActor("emily");
            if (actor!=null && actor.getUUID().equals(actorId))
                scene(stack,buffers,mc.level,story.presentationTick()+partial);
        } else if ((!story.isRunning() || visiting) && eye.y<32) {
            room(stack,buffers,mc.level,partial);
        }
        stack.popPose();
        buffers.endBatch();
    }

    private static void scene(PoseStack stack,MultiBufferSource buffers,ClientLevel level,double now) {
        double t=now-started;
        if ("flock".equals(cue)) {
            for (int i=0;i<3;i++) {
                double age=t-i*12;
                if (age<0 || age>132) continue;
                var pos=new Vec3(1.8-.147*age,68.25+(i==1?.65:i==2?-.65:0)+.27*Math.sin(age*Math.PI/20),40.1+i*.25);
                flying(stack,buffers,level,pos,90,age+i*2.3,1);
            }
        } else if ("approach".equals(cue)) {
            double u=com.stardew.craft.port.PortJava.clamp(t/CONTACT_TICK,0,1);
            var from=new Vec3(1,68.3,42.7);
            var pos=new Vec3(Mth.lerp(u*u,from.x,WINDOW.x),Mth.lerp(u,from.y,WINDOW.y),Mth.lerp(u,from.z,WINDOW.z));
            flying(stack,buffers,level,pos,61,t,.70F);
        } else if ("impact".equals(cue) || "slide".equals(cue)) {
            double slide = "slide".equals(cue) ? com.stardew.craft.port.PortJava.clamp(t / 15, 0, 1) : 0;
            Vec3 contact = WINDOW.lerp(LANDED, slide).add(0, .16 * Math.sin(Math.PI * slide), 0);
            injured(t, slide);
            stack.pushPose();
            stack.translate(contact.x, contact.y, contact.z);
            restingBird(stack, buffers, LevelRenderer.getLightColor(level, BlockPos.containing(contact)),
                    90, .70F, -60, (1 - slide) * 42);
            stack.popPose();
            feathers(stack,buffers,level,now-impact);
        } else if ("lift".equals(cue) && t < 9) {
            injured(t, 1);
            stack.pushPose();
            stack.translate(LANDED.x, LANDED.y, LANDED.z);
            restingBird(stack,buffers,LevelRenderer.getLightColor(level,BlockPos.containing(LANDED)),90,.70F,-60,0);
            stack.popPose();
        }
    }

    private static void injured(double ticks, double settled) {
        sample("perched_idle", ticks / 20);
        double flutter = Math.exp(-.20 * Math.max(0,ticks)) * Math.cos(ticks * 1.8);
        pose.addRotation("wing_right",0,0,12 + 22*flutter);
        pose.addRotation("wing_left",0,0,-4 - 9*flutter);
        pose.addRotation("head",-9*settled,0,5 + 2*Math.sin(ticks*.24));
    }

    // Called in Emily's own render pass, with the final pose including idle and acting layers.
    public static void renderHeld(EventActorEntity actor, NativeNpcPose emily, float bodyYaw, float groundOffset,
                                  double clipSeconds, float partial, PoseStack stack, MultiBufferSource buffers, int light) {
        var story = EventPlayer.get();
        if (bird == null || !"lift".equals(cue) || !actor.getUUID().equals(actorId)
                || !story.isRunning() || !EVENT.equals(story.currentEvent().id())) return;
        double age = story.presentationTick() + partial - started;
        if (age < 9) return;
        // Palm surface, in the bind-pose coordinates of the left forearm.
        var palm = emily.boneMatrix("forearm_left").transformPosition(new Vector3f(5.5F,13.5F,-1));
        stack.pushPose();
        stack.mulPose(Axis.YP.rotationDegrees(180 - bodyYaw));
        stack.translate(palm.x/16, (palm.y+groundOffset)/16, palm.z/16);
        injured(age, 1);
        if (actor.getCustomAnimationName().equals("parrot_stroke")) {
            // Her right hand comes down over the crown late in each 1.2 second stroke.
            double touch = (1 - Math.cos(clipSeconds / 1.2 * 2 * Math.PI)) * .5;
            pose.addRotation("head",5*touch,-13*touch,8*touch);
            pose.addRotation("crest",9*touch,0,0);
        }
        float raised=(float)Mth.smoothstep(com.stardew.craft.port.PortJava.clamp((age-10)/13,0,1));
        restingBird(stack,buffers,light,90-23*raised,.70F,-60+28*raised,0);
        stack.popPose();
    }

    private static void restingBird(PoseStack stack, MultiBufferSource buffers, int light,
                                    float yaw, float size, float pitch, double roll) {
        stack.mulPose(Axis.YP.rotationDegrees(yaw));
        stack.mulPose(Axis.XP.rotationDegrees(pitch));
        stack.mulPose(Axis.ZP.rotationDegrees((float)roll));
        stack.scale(size/16,size/16,size/16);
        stack.translate(0,-3,-1); // belly above the supporting palm or sill
        renderer.renderGeometry(stack,buffers,light,bird,pose);
    }

    private static void feathers(PoseStack stack,MultiBufferSource buffers,ClientLevel level,double age) {
        if (age<0||age>30) return;
        int light=LevelRenderer.getLightColor(level,BlockPos.containing(WINDOW));
        for (int i=0;i<4;i++) {
            stack.pushPose();
            double vx=i%2==0?.034:-.041,vy=i==2?.018:.049;
            stack.translate(WINDOW.x+vx*age,WINDOW.y+.12+vy*age-.0023*age*age,WINDOW.z+.22+i*.045);
            stack.mulPose(Minecraft.getInstance().gameRenderer.getMainCamera().rotation());
            stack.mulPose(Axis.ZP.rotationDegrees((float)(i*42+age*6)));
            float width=(float)Math.min(.18,(30-age)*.022), height=width*11/4;
            var vertices=buffers.getBuffer(RenderType.entityCutoutNoCull(FEATHER));
            var mat=stack.last();
            for (int corner=0;corner<4;corner++) {
                int u=(corner==1||corner==2)?1:0, v=corner<2?1:0;
                PortVertex.of(vertices).addVertex(mat,(u-.5F)*width,(.5F-v)*height,0).setColor(-1)
                        .setUv(u,v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(mat,0,0,1).endVertex();
            }
            stack.popPose();
        }
    }

    private static void flying(PoseStack stack, MultiBufferSource buffers, ClientLevel level, Vec3 at,
                               double yaw, double ticks, float size) {
        // An airborne MC parrot advances its flap phase by 2 * .9 radians per tick.
        double beat = ticks * 1.8;
        double cycle = beat / (2*Math.PI);
        sample("fly_slow", .7 * (cycle-Math.floor(cycle)));
        pose.addRotation("tail",4*Math.cos(beat-.55),0,0);
        drawBird(stack,buffers,level,at.add(0,(1+Math.sin(beat))*.018,0),yaw,size,0);
    }

    private static void sample(String clip,double seconds) {
        String name="animation.parrot."+clip;
        pose.reset();
        pose.apply(name,seconds % bird.clips().get(name).length());
    }

    private static void drawBird(PoseStack stack,MultiBufferSource buffers,ClientLevel level,Vec3 at,double yaw,float size,float roll) {
        stack.pushPose();stack.translate(at.x,at.y,at.z);
        stack.mulPose(Axis.YP.rotationDegrees((float)yaw));stack.mulPose(Axis.ZP.rotationDegrees(roll));
        stack.scale(size/16,size/16,size/16);
        renderer.renderGeometry(stack,buffers,LevelRenderer.getLightColor(level,BlockPos.containing(at)),bird,pose);
        stack.popPose();
    }

    private static void room(PoseStack stack,MultiBufferSource buffers,ClientLevel level,float partial) {
        if (!ClientEventSeenCache.isSynced()) return;
        boolean rescued=ClientEventSeenCache.hasSeen("463391");
        var origin=roomOrigin(level);
        stack.pushPose();stack.translate(origin.getX(),origin.getY(),origin.getZ());
        var mc=Minecraft.getInstance();var object=rescued?STAND:RADIO;
        int light=LevelRenderer.getLightColor(level,origin.above());
        mc.getBlockRenderer().getModelRenderer().renderModel(stack.last(),buffers.getBuffer(Sheets.cutoutBlockSheet()),
                Blocks.AIR.defaultBlockState(),mc.getModelManager().getModel(object),1,1,1,light,OverlayTexture.NO_OVERLAY,ModelData.EMPTY,RenderType.cutout());
        stack.popPose();
        if (!rescued) return;
        perched(stack,buffers,level,partial,Vec3.atBottomCenterOf(origin).add(0,1.375,0),171,reacted);
    }

    public static final class FarmhouseRenderer implements net.minecraft.client.renderer.blockentity.BlockEntityRenderer<com.stardew.craft.blockentity.EmilyPerchBlockEntity> , com.stardew.craft.port.net.neoforged.neoforge.client.extensions.IBlockEntityRendererExtension<com.stardew.craft.blockentity.EmilyPerchBlockEntity> {
        @Override public AABB getRenderBoundingBox(com.stardew.craft.blockentity.EmilyPerchBlockEntity perch) {
            return new AABB(perch.getBlockPos()).expandTowards(0,2,0);
        }

        @Override public void render(com.stardew.craft.blockentity.EmilyPerchBlockEntity perch, float partial,
            PoseStack stack, MultiBufferSource buffers, int light, int overlay) {
            if (bird==null || !(perch.getLevel() instanceof ClientLevel level)
                    || !perch.getBlockState().getValue(com.stardew.craft.block.decor.EmilyPerchBlock.RESIDENT)
                    || !ClientEventSeenCache.isSynced() || !ClientEventSeenCache.hasSeen("463391")) return;
            var pos=perch.getBlockPos();
            stack.pushPose();
            stack.translate(-pos.getX(),-pos.getY(),-pos.getZ());
            var facing=perch.getBlockState().getValue(com.stardew.craft.block.decor.MapDecorStaticBlock.FACING);
            perched(stack,buffers,level,partial,Vec3.atBottomCenterOf(pos).add(0,1.375,0),
                    171+facing.toYRot(),perch.lastCall());
            stack.popPose();
        }
    }

    private static void perched(PoseStack stack, MultiBufferSource buffers, ClientLevel level, float partial,
            Vec3 at, float yaw, long callTick) {
        var mc=Minecraft.getInstance();
        if (roomLevel.get()!=level) {
            roomLevel=new java.lang.ref.WeakReference<>(level);
            reacted=lookTick=Long.MIN_VALUE;
            lastYaw=nextYaw=lastPitch=nextPitch=0;
        }
        double tick=level.getGameTime() + (double)partial;
        var player=mc.player;
        double look=0, pitch=0, interest=0;
        if (player!=null) {
            Vec3 delta=player.getEyePosition(partial).subtract(at.add(0,.64,0));
            interest=Mth.smoothstep(com.stardew.craft.port.PortJava.clamp((6-delta.length())/2,0,1));
            look=com.stardew.craft.port.PortJava.clamp(Mth.wrapDegrees(Math.toDegrees(Math.atan2(-delta.x,delta.z))+yaw-180),-56,56);
            pitch=com.stardew.craft.port.PortJava.clamp(Math.toDegrees(Math.atan2(delta.y,delta.horizontalDistance())),-26,26);
        }
        double age=callTick==Long.MIN_VALUE ? 200 : tick-callTick;
        // Perched feet stay on the bar. A call prompts one hop with a short flap, then the wings fold.
        double hop=age>=0 && age<11 ? Math.sin(Math.PI*age/11) : 0;
        double beat=hop*(1+Math.sin(age*1.8))*.5;
        sample("perched_idle",tick/20);
        long gameTick=level.getGameTime();
        if (gameTick != lookTick) {
            lookTick=gameTick;
            lastYaw=nextYaw;
            lastPitch=nextPitch;
            // Like LookControl, turn toward a nearby target at a bounded rate per game tick.
            nextYaw=Mth.approachDegrees(nextYaw,(float)-Mth.lerp(interest,22*Math.sin(tick*.043),look),7);
            nextPitch=Mth.approach(nextPitch,(float)Mth.lerp(interest,5*Math.sin(tick*.085),pitch),4);
        }
        pose.addRotation("head",Mth.lerp(partial,lastPitch,nextPitch)+9*hop,
                Mth.rotLerp(partial,lastYaw,nextYaw),6*Math.sin(tick*.08));
        pose.addRotation("beak_lower",age>=0 && age<9 ? -17*Math.sin(Math.PI*age/9) : 0,0,0);
        pose.addRotation("wing_right",0,0,beat*74);
        pose.addRotation("wing_left",0,0,-beat*74);
        pose.addRotation("tail",-15*hop,0,0);
        pose.addRotation("foot_left",-38*hop,0,0);
        pose.addRotation("foot_right",-38*hop,0,0);
        drawBird(stack,buffers,level,at.add(0,.16*hop,0),yaw,1,0);
    }

    static void respond() {
        var mc=Minecraft.getInstance();
        if (mc.level==null || !ClientEventSeenCache.hasSeen("463391")) return;
        reacted=mc.level.getGameTime();
        mc.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.PARROT_CALL.get(),1));
    }

    @SubscribeEvent public static void interact(InputEvent.InteractionKeyMappingTriggered e) {
        if (!e.isUseItem() || e.getHand()!=InteractionHand.MAIN_HAND || EventPlayer.get().isRunning()) return;
        var mc=Minecraft.getInstance();
        if (mc.player==null || mc.level==null || mc.level.dimension()!=ModDimensions.STARDEW_VALLEY) return;
        if (!ClientEventSeenCache.isSynced()) return;
        boolean rescued=ClientEventSeenCache.hasSeen("463391");
        var eye=mc.player.getEyePosition();
        var origin=roomOrigin(mc.level);
        if (eye.distanceToSqr(Vec3.atCenterOf(origin))>36) return;
        var box=new AABB(.13,0,.18,.87,rescued?2.19:.82,.82).move(origin);
        var hit=box.clip(eye,eye.add(mc.player.getLookAngle().scale(mc.player.getBlockReach())));
        if (hit.isEmpty() || mc.hitResult!=null && eye.distanceToSqr(mc.hitResult.getLocation())+.01<eye.distanceToSqr(hit.get())) return;
        e.setCanceled(true);e.setSwingHand(false);
        if (rescued) {
            respond();
        } else mc.setScreen(new StardewObjectDialogueScreen(List.of(Component.translatable("stardewcraft.locations.emily_room_object"))));
    }
}
