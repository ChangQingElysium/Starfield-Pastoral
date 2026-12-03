package com.stardew.craft.client.gingerisland;

import com.stardew.craft.port.PortCamera;
import com.google.gson.Gson;
import com.mojang.math.Axis;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.model.nativebb.BlockbenchPlayback;
import com.stardew.craft.client.npcnative.NativeNpcModel;
import com.stardew.craft.client.npcnative.NativeNpcPoseRenderer;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import com.stardew.craft.gingerisland.HutFirstParrot;
import com.stardew.craft.gingerisland.LeoTreehouseTrail;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.model.ModelAnimation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;

@EventBusSubscriber(modid=StardewCraft.MODID,value=Dist.CLIENT)
public final class HutActors {
    record Actor(NativeNpcModel model, BlockbenchPlayback playback) {}
    static final NativeNpcPoseRenderer geometry=new NativeNpcPoseRenderer();
    private static volatile Actor bird, boy;
    static volatile Actor trader, treehouseBird;
    private static java.lang.ref.WeakReference<ClientLevel> buildingWorld = new java.lang.ref.WeakReference<>(null);
    private static long bridgeStart = -1;
    private static java.lang.ref.WeakReference<ClientLevel> world=new java.lang.ref.WeakReference<>(null);
    private static long start=-1, expires, chomped=-1;
    private static int birdCue=-1000, boyCue=-1000, curiousCue=-1000;
    private static boolean showBoy;
    private static String mimickedLine = "";
    private static int mimickedUntil;
    public static void parrotLine(String key, int ticks) {
        mimickedLine = key;
        mimickedUntil = EventPlayer.get().presentationTick() + ticks;
    }
    private static long hintStart = -1000;
    private static int hintCount;

    private static String hintName = "";

    public static void hint(String name, int count) {
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        hintName = name;
        hintCount = count;
        hintStart = level.getGameTime();
        level.playLocalSound(229.5, 49.625, 1822.5, com.stardew.craft.sound.ModSounds.PARROT_SQUAWK.get(),
                net.minecraft.sounds.SoundSource.NEUTRAL, .8F, 1.2F, false);
    }
    @SubscribeEvent public static void hintVoice(com.stardew.craft.port.net.neoforged.neoforge.client.event.ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || world.get() != mc.level || !HutFirstParrot.inside(mc.player)) return;
        long age = mc.level.getGameTime() - hintStart;
        if (!mc.isPaused() && !hintName.isEmpty() && (age == 30 || age == 90))
            mc.level.playLocalSound(229.5, 49.625, 1822.5, com.stardew.craft.sound.ModSounds.PARROT_SQUAWK.get(),
                    net.minecraft.sounds.SoundSource.NEUTRAL, .8F, 1.2F, false);
    }

    private HutActors() {}

    @EventBusSubscriber(modid=StardewCraft.MODID,bus=EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
    public static final class Assets {
        @SubscribeEvent public static void reload(RegisterClientReloadListenersEvent event) {
            event.registerReloadListener((ResourceManagerReloadListener) resources->{
                GoldenParrotView.bird=read(resources,"golden_parrot");
                trader=read(resources,"island_trader");
                treehouseBird=read(resources,"treehouse_bird");
                bird=read(resources,"hut_parrot"); boy=read(resources,"hut_leo");
                ParrotConstruction.load(resources, bird, read(resources,"bridge_green"),
                        read(resources,"bridge_macaw"), read(resources,"bridge_macaw_small"));
            });
        }
        private static Actor read(ResourceManager resources,String name) {
            var location=new ResourceLocation("stardewcraft","island_actor_native/"+name+".json");
            try (var reader=resources.getResourceOrThrow(location).openAsReader()) {
                var model=new Gson().fromJson(reader,NativeNpcModel.class);
                resources.getResourceOrThrow(new ResourceLocation(model.texture()));
                return new Actor(model,new BlockbenchPlayback(model));
            } catch(Exception error) { throw new IllegalStateException("Cannot load treehouse actor "+name,error); }
        }
    }

    private static java.lang.ref.WeakReference<ClientLevel> shoreWorld = new java.lang.ref.WeakReference<>(null);
    private static long shoreStart, shoreExpires;

    public static void shoreBoy(long started) {
        var level=Minecraft.getInstance().level;
        if (level==null) return;
        shoreWorld=new java.lang.ref.WeakReference<>(level);
        shoreStart=started;
        shoreExpires=level.getGameTime()+15;
    }

    @SubscribeEvent public static void renderShoreBoy(RenderLevelStageEvent event) {
        var mc=Minecraft.getInstance();
        var level=mc.level;
        if (event.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES || level==null || level!=shoreWorld.get()
                || boy==null || level.getGameTime()>shoreExpires) return;
        var pos=com.stardew.craft.gingerisland.SouthShoreLeo.PEEK;
        var cam=event.getCamera().getPosition();
        double now=level.getGameTime()+event.getPartialTick();
        double t=shoreStart<0 ? -1 : (now-shoreStart)/20;
        double phase=0;
        float yaw=65;
        String action="arrival_peek";
        if (t>=0 && t<LeoTreehouseTrail.JUMP_SECONDS) {
            pos=LeoTreehouseTrail.jump(t);
            yaw+=(360+LeoTreehouseTrail.facing(0)-yaw)*Math.min(1,t/.6);
            action="arrival_jump";
            phase=t;
        } else if (t>=LeoTreehouseTrail.JUMP_SECONDS) {
            double distance=LeoTreehouseTrail.distance(t);
            if (distance>=LeoTreehouseTrail.LENGTH) return;
            pos=LeoTreehouseTrail.at(distance);
            yaw=LeoTreehouseTrail.facing(distance);
            double run=t-LeoTreehouseTrail.JUMP_SECONDS;
            boolean starting=run<LeoTreehouseTrail.START_SECONDS;
            action=starting ? "arrival_run_start" : "arrival_run";
            phase=starting ? run : (run-LeoTreehouseTrail.START_SECONDS)%.4;
        }
        if (mc.player == null || HutFirstParrot.inside(mc.player)) return;
        pos = pos.add(net.minecraft.world.phys.Vec3.atLowerCornerOf(HutFirstParrot.offset(mc.player)));
        if (cam.distanceToSqr(pos)>48*48) return;
        double x=pos.x, y=pos.y, z=pos.z;
        var pose=boy.playback().sample(ModelAnimation.at("animation.leo."+action,phase),now/20,0);
        var ps=event.getPoseStack();
        ps.pushPose(); ps.translate(x-cam.x,y-cam.y,z-cam.z); ps.mulPose(Axis.YP.rotationDegrees(yaw));
        ps.scale(1F/16,1F/16,1F/16);
        var buffers=mc.renderBuffers().bufferSource();
        geometry.renderGeometry(ps,buffers,LevelRenderer.getLightColor(level,net.minecraft.core.BlockPos.containing(x,y+1,z)),boy.model(),pose);
        ps.popPose();
    }

    private static boolean hitTree;
    private static long treeStart = -1;
    public static void sync(long started,boolean visible,boolean hit,long treeTick) {
        var level=Minecraft.getInstance().level;
        if (world.get()!=level) { chomped=-1; hintStart=-1000; birdCue=boyCue=curiousCue=-1000; }
        world=new java.lang.ref.WeakReference<>(level);
        hitTree=hit; treeStart=treeTick;
        start=started; showBoy=visible; expires=level==null?0:level.getGameTime()+45;
    }

    public static void cue(String actor) {
        int tick=EventPlayer.get().presentationTick();
        switch (actor) {
            case "parrot" -> birdCue = tick;
            case "leo" -> boyCue = tick;
            case "curious" -> curiousCue = tick;
        }
    }

    @SubscribeEvent public static void useBird(net.minecraftforge.client.event.InputEvent.InteractionKeyMappingTriggered event) {
        var player = Minecraft.getInstance().player;
        if (!event.isUseItem() || event.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND || player == null
                || player.isSpectator() || EventPlayer.get().isRunning() ) return;
        if (com.stardew.craft.gingerisland.AuthoredEastJungle.targetedFruit(player).isPresent()) {
            event.setCanceled(true);
            com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor.sendToServer(new com.stardew.craft.gingerisland.WillyDockNetwork.ShakeFruit());
            return;
        }
        if (!GoldenParrotView.aims(player) && !HutFirstParrot.aimsAtBird(player)
                && !com.stardew.craft.gingerisland.IslandParrotWorks.aimsAtBird(player,com.stardew.craft.gingerisland.LeoMountainHouse.PERCH) && !(stationWorld.get()==player.level() && stations.entrySet().stream()
                .anyMatch(e->e.getValue().expires>=player.level().getGameTime()
                        && com.stardew.craft.gingerisland.IslandParrotWorks.aimsAtBird(player,e.getKey())))) return;
        event.setCanceled(true);
        event.setSwingHand(false);
        com.stardew.craft.gingerisland.WillyDockNetwork.useHutBird();
    }

    public static void bridgeWork(long started) {
        buildingWorld = new java.lang.ref.WeakReference<>(Minecraft.getInstance().level);
        bridgeStart = started;
    }

    private record Station(long started, long finished, long expires) {}
    private static final java.util.Map<net.minecraft.core.BlockPos,Station> stations=new java.util.HashMap<>();
    private static java.lang.ref.WeakReference<ClientLevel> stationWorld=new java.lang.ref.WeakReference<>(null);

    public static boolean crewDeparted(net.minecraft.core.BlockPos perch) {
        var level=Minecraft.getInstance().level;
        var station=stations.get(perch);
        return level!=null && level==stationWorld.get() && station!=null && station.finished>=0
                && level.getGameTime()-station.finished>=120;
    }

    public static void station(net.minecraft.core.BlockPos pos, long started, long finished) {
        var level=Minecraft.getInstance().level;
        if (level==null) return;
        if (stationWorld.get()!=level) {
            stations.clear();
            stationWorld=new java.lang.ref.WeakReference<>(level);
        }
        long expires = finished >= 0 ? finished+240 : level.getGameTime()+25;
        stations.put(pos,new Station(started,finished,expires));
    }

    @SubscribeEvent public static void renderBridgeParrot(RenderLevelStageEvent event) {
        var level=Minecraft.getInstance().level;
        if (event.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES || level==null || bird==null) return;
        if (level==stationWorld.get()) {
            stations.values().removeIf(row->level.getGameTime()>row.expires);
            for (var entry:stations.entrySet()) {
                var row=entry.getValue();
                ParrotConstruction.render(event,level,entry.getKey(),row.started,row.finished);
            }
        }
        if (level.dimension().equals(net.minecraft.world.level.Level.OVERWORLD)) {
            var perch=new net.minecraft.core.BlockPos(27,161,39);
            if (!perch.closerToCenterThan(event.getCamera().getPosition(),36)) return;
            long start=buildingWorld.get()==level ? bridgeStart : -1;
            if (start < 0 && level.getEntitiesOfClass(net.minecraft.world.entity.Interaction.class,
                    new net.minecraft.world.phys.AABB(perch.above()).inflate(.5)).isEmpty()) return;
            ParrotConstruction.render(event,level,perch,start,start<0 ? -1 : start+160);
        }
    }

    private static void barkPiece(com.mojang.blaze3d.vertex.PoseStack pose, net.minecraft.client.renderer.MultiBufferSource buffers,
            int light, double x, double y, double z, float width, float height, float depth) {
        pose.pushPose();
        pose.translate(x,y,z);
        pose.scale(width,height,depth);
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(com.stardew.craft.block.ModBlocks.PALM_WOOD.get().defaultBlockState(),
                pose,buffers,light,net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }

    @SubscribeEvent public static void render(RenderLevelStageEvent event) {
        var mc=Minecraft.getInstance(); var level=mc.level;
        if (event.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES || level==null || mc.player==null
                || level!=world.get() || level.getGameTime()>expires || !(HutFirstParrot.inside(mc.player)
                || HutFirstParrot.ROOM.move(HutFirstParrot.offset(mc.player)).contains(event.getCamera().getPosition()))
                || bird==null || boy==null) return;
        var story=EventPlayer.get();
        boolean playing=story.isRunning() && story.currentEvent().id().equals(HutFirstParrot.INTRO);
        boolean meeting = story.isRunning() && HutFirstParrot.MEETING.equals(story.currentEvent().id());
        if (!meeting) mimickedUntil = 0;
        if (!playing && !meeting) birdCue=boyCue=curiousCue=-1000;
        double time=level.getGameTime()+event.getPartialTick();
        double age=start<0?-1:time-start;
        double beat=playing || meeting ? story.presentationTick() : 0;
        boolean respond=(playing || meeting) && beat>=birdCue && beat-birdCue<10;
        boolean mimic=playing && beat>=boyCue && beat-boyCue<14;
        var offset=HutFirstParrot.offset(mc.player);
        var ps=event.getPoseStack(); var cam=event.getCamera().getPosition().subtract(net.minecraft.world.phys.Vec3.atLowerCornerOf(offset));
        var buffers=mc.renderBuffers().bufferSource();
        int light=LevelRenderer.getLightColor(level,HutFirstParrot.PERCH.offset(offset).above());
        double treeAge = treeStart < 0 ? -1 : time - treeStart;
        if ((!hitTree || treeAge >= 0 && treeAge < 25) && com.stardew.craft.gingerisland.HutWalnutTree.present(level,offset)) {
            // The bark bulge from Cursors2 moves up the trunk before the real walnut emerges.
            // Use the trunk's own block material, including its end and side faces.
            double shift = treeAge < 0 ? 0 : Math.min(1, treeAge / 18);
            double shake = treeAge < 0 ? 0 : .035 * Math.sin(treeAge * 2.3);
            ps.pushPose();
            ps.translate(232.5 + shake - cam.x, 48.48 + shift - cam.y, 1822.73 - cam.z);
            int barkLight = LevelRenderer.getLightColor(level, com.stardew.craft.gingerisland.HutWalnutTree.ROOT.offset(offset).south());
            barkPiece(ps,buffers,barkLight,-.13,0,-.11,.26F,.10F,.22F);
            barkPiece(ps,buffers,barkLight,-.19,.09,-.13,.38F,.31F,.33F);
            barkPiece(ps,buffers,barkLight,-.14,.39,-.12,.28F,.12F,.24F);
            ps.popPose();
        }
        ps.pushPose(); ps.translate(229.5-cam.x,49.625-cam.y,1822.5-cam.z);
        ps.pushPose();
        ps.mulPose(Axis.YP.rotationDegrees(164)); ps.scale(1F/16,1F/16,1F/16);
        double sinceHint = time - hintStart;
        double squawkAge = sinceHint;
        if (!hintName.isEmpty() && sinceHint >= 30) squawkAge -= sinceHint < 90 ? 30 : 90;
        boolean hintSquawk = !playing && squawkAge >= 0 && squawkAge < 10;
        String clip=age>=18 && age<30?"chomp":age>=0 && age<10 || respond || hintSquawk?"squawk":"perched_idle";
        double seconds=clip.equals("chomp")?(age-18)/20:respond?(beat-birdCue)/20:hintSquawk?squawkAge/20:clip.equals("squawk")?age/20:(time%80)/20;
        geometry.renderGeometry(ps,buffers,light,bird.model(),bird.playback().sample(ModelAnimation.at("animation.parrot."+clip,seconds),time/20,0));
        ps.popPose();
        if (age>=0 && age<20) {
            double progress=age/20;
            ps.pushPose(); ps.translate(.25-.335*progress, -.3+.98*progress+3.9*progress*(1-progress), 1.25-.94*progress);
            ps.mulPose(Axis.YP.rotationDegrees((float)(32 + 180*progress)));
            ps.mulPose(Axis.ZP.rotationDegrees((float)(-18 + 62*progress)));
            float size = (float)(.48 - .22*progress*progress);
            ps.scale(size,size,size);
            mc.getItemRenderer().renderStatic(new ItemStack(ModItems.GOLDEN_WALNUT.get()),ItemDisplayContext.FIXED,light,OverlayTexture.NO_OVERLAY,ps,buffers,level,0);
            ps.popPose();
        }
        if (age>=20 && age<30 && chomped!=start) {
            chomped=start;
            level.playLocalSound(229.5+offset.getX(),50,1822.7+offset.getZ(),com.stardew.craft.sound.ModSounds.EAT.get(),SoundSource.NEUTRAL,.8F,1,false);
            for (int crumb=0;crumb<6;crumb++) level.addParticle(new ItemParticleOption(ParticleTypes.ITEM,new ItemStack(ModItems.GOLDEN_WALNUT.get())),
                    229.415+offset.getX(),50.375,1822.81+offset.getZ(),(level.random.nextDouble()-.5)*.1,.075,(level.random.nextDouble()-.5)*.1);
        }
        if ((showBoy || playing) && !meeting) {
            ps.pushPose(); ps.translate(1,1,-1.34); ps.mulPose(Axis.YP.rotationDegrees(mimic?151:165));

            ps.scale(1F/16,1F/16,1F/16);
            var pose = boy.playback().sample(ModelAnimation.at("animation.leo.arrival_peek", 1), time/20, 0);
            if (mimic) pose.addRotation("head", 9*Math.sin((beat-boyCue)/14*Math.PI), 0, 0);
            geometry.renderGeometry(ps,buffers,light,boy.model(),pose);
            ps.popPose();
        }
        int questionAge = (int)beat - curiousCue;
        if (playing && questionAge >= 0 && questionAge < 28) {
            ps.pushPose();
            ps.translate(1, 3.12, -1.34);
            ps.mulPose(PortCamera.rotation(event.getCamera()));
            ps.scale(.62F,.62F,.62F);
            var frame = com.stardew.craft.client.emote.EmoteBubbleClientState.frameAt(8, questionAge);
            com.stardew.craft.client.emote.EmoteBubbleWorldRenderer.renderFrame(ps,buffers,frame);
            ps.popPose();
        }
        double hintAge = sinceHint;
        int hintDuration = hintName.isEmpty() ? 30 : 120;
        boolean mimicLine = meeting && beat < mimickedUntil;
        if (mimicLine || !playing && !meeting && hintAge >= 0 && hintAge < hintDuration) {
            var line = mimicLine ? net.minecraft.network.chat.Component.translatable(mimickedLine) : hintAge < 30 || hintAge >= 90
                    ? net.minecraft.network.chat.Component.translatable("ginger.hut.squawk")
                    : net.minecraft.network.chat.Component.translatable("ginger.hut.clue." + hintName, hintCount);
            ps.pushPose();
            ps.translate(0, 1.35, 0);
            ps.mulPose(PortCamera.cameraOrientation(mc.getEntityRenderDispatcher()));
            ps.scale(.0125F, -.0125F, .0125F);
            if (!mimicLine && squawkAge < 10) {
                ps.translate(Math.sin(squawkAge * 1.8), Math.cos(squawkAge * 2.1), 0);
            }
            double phaseEnd = hintAge < 30 ? 30 : hintAge < 90 ? 90 : 120;
            float opacity = (float) Math.min(1, mimicLine ? (mimickedUntil - beat) / 4 : (phaseEnd - hintAge) / 10);
            com.stardew.craft.client.render.CutsceneTextAboveHeadRenderer.renderBubble(ps, buffers, line, opacity);
            ps.popPose();
        }
        ps.popPose();
        buffers.endBatch();
    }
}
