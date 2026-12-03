package com.stardew.craft.client.gingerisland;

import com.mojang.math.Axis;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import com.stardew.craft.gingerisland.WillyRepairNight;
import com.stardew.craft.gingerisland.LeoMountainHouse;
import com.stardew.craft.model.ModelAnimation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;

@EventBusSubscriber(modid="stardewcraft",value=Dist.CLIENT)
public final class LeoMountainFlock {
    private static final Vec3 PERCH = new Vec3(34.5,87.5,-155.5);
    private static final int LIGHT = LightTexture.pack(12,6);
    private record Worker(Vec3 start, Vec3 work, double bounce, int variant) {
        Vec3 working(double age) {
            Vec3 offset = start.subtract(work);
            if (age < 20) {
                double u = com.stardew.craft.port.PortJava.clamp(age / 20, 0, 1);
                return work.add(offset.x * (1-u), offset.y * (1-u)*(1-u),
                        offset.z * (1-u) + .4 * Math.sin(Math.PI*u));
            }
            double phase = (age-20)/(13+bounce*3);
            double u = phase - Math.floor(phase);
            return work.add(.45*Math.sin(Math.PI*phase), 4*u*(1-u)*bounce, .26*Math.sin(2*Math.PI*phase));
        }
        Vec3 position(double age, double exitAge) {
            if (age <= exitAge) return working(age);
            double t = (age-exitAge)/20;
            var origin = working(exitAge);
            var outward = new Vec3(start.x-work.x,0,start.z-work.z).normalize();
            return origin.add(outward.scale(t*(1.1+.38*t))).add(-outward.z*.45*t, t*(1.5+.23*t), outward.x*.45*t);
        }
    }
    private static final Worker[] flock = new Worker[20];
    static {
        var random = new java.util.Random(6497428L);
        for (int i=0;i<flock.length;i++) {
            var work = new Vec3(34.2+random.nextDouble()*2.7,85.4+random.nextDouble()*1.5,-156+random.nextDouble()*1.6);
            var start = work.add((random.nextDouble()-.5)*9,5+random.nextDouble()*2,(random.nextDouble()-.5)*5);
            flock[i] = new Worker(start,work,1.2+random.nextDouble(),random.nextInt(4));
        }
    }
    private LeoMountainFlock() {}

    public static boolean playing() {
        var ep=EventPlayer.get();
        return ep.isRunning() && WillyRepairNight.TREE_EVENT.equals(ep.currentEvent().id());
    }

    private static net.minecraft.client.multiplayer.ClientLevel treeLevel;
    private static boolean treeVisible;

    // Already-streamed terrain can have a compiled grass/cliff mesh when the landmark is first installed.
    @SubscribeEvent public static void siteChanged(com.stardew.craft.port.net.neoforged.neoforge.client.event.ClientTickEvent.Post event) {
        var mc=Minecraft.getInstance();
        var level=mc.level;
        if (treeLevel!=level) { treeLevel=level; treeVisible=false; calledAt=Long.MIN_VALUE; }
        if (mc.player==null || level==null || level.dimension()!=com.stardew.craft.core.ModDimensions.STARDEW_VALLEY
                || level.getGameTime()%10!=0) return;
        var root=com.stardew.craft.gingerisland.LeoMountainHouse.DOOR.north();
        boolean present=root.closerToCenterThan(mc.player.position(),80) && level.hasChunkAt(root)
                && com.stardew.craft.tree.WildTrees.OAK.isModernRoot(level.getBlockState(root));
        if (present && !treeVisible) {
            mc.levelRenderer.setBlocksDirty(root.getX()-5,root.getY()-1,root.getZ()-5,
                    root.getX()+5,root.getY()+12,root.getZ()+5);
        }
        treeVisible=present;
    }

    private static long calledAt = Long.MIN_VALUE;
    public static void called() {
        var level=Minecraft.getInstance().level;
        if (level!=null) calledAt=level.getGameTime();
    }

    @SubscribeEvent public static void houseBird(RenderLevelStageEvent e) {
        if (e.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        var level=Minecraft.getInstance().level;
        var perch=com.stardew.craft.gingerisland.LeoMountainHouse.PERCH;
        var cam=e.getCamera().getPosition();
        if (level==null || level.dimension()!=com.stardew.craft.core.ModDimensions.STARDEW_VALLEY
                || !perch.closerToCenterThan(cam,17) || !level.hasChunkAt(perch)) return;
        double time=level.getGameTime()+e.getPartialTick();
        var buffers=Minecraft.getInstance().renderBuffers().bufferSource();
        var smallBird = HutActors.treehouseBird;
        if (smallBird != null) {
            for (var roost : LeoMountainHouse.ROOSTS) {
                var pos = roost.block();
                if (!LeoMountainHouse.supportsBird(level.getBlockState(pos))) continue;
                double phase = (time / roost.ticksPerFrame()) % 3;
                var pose = smallBird.playback().sample(ModelAnimation.at("animation.treehouse_bird." + roost.clip(), phase), phase, 0);
                var stack = e.getPoseStack();
                stack.pushPose();
                stack.translate(pos.getX() + .5 - cam.x, pos.getY() + 10/16.0 - cam.y, pos.getZ() + .81 - cam.z);
                stack.mulPose(Axis.YP.rotationDegrees(roost.yaw()));
                float scale = .69F / 16;
                stack.scale(scale, scale, scale);
                HutActors.geometry.renderGeometry(stack, buffers, net.minecraft.client.renderer.LevelRenderer.getLightColor(level,pos),
                        smallBird.model(), pose);
                stack.popPose();
            }
        }
        if (!level.getBlockState(perch).is(com.stardew.craft.gingerisland.GingerIslandBlocks.get("ginger_parrot_perch"))) {
            buffers.endBatch();
            return;
        }
        double reaction=time-calledAt;
        int phase=(int)(time%740);
        String clip="perched_idle";
        double y=0,x=0,yaw=45;
        if (reaction>=0 && reaction<16) {
            clip="squawk";
            x=.025*Math.sin(reaction*Math.PI*.75);
        } else if (phase<100) {
            clip="fly_slow"; y=.11*Math.abs(Math.sin(time*.11));
        } else if (phase<180) {
            double hop = ((time % 740 - 100) % 40) / 12;
            if (hop < 1) y = .15 * 4 * hop * (1 - hop);
        } else if (phase<340) yaw+=35*Math.sin(time*.035);
        var actor=ParrotConstruction.parrot(0);
        if(actor==null) return;
        var origin=Vec3.atBottomCenterOf(perch).add(x,1.625+y,0).subtract(cam);
        var animation = actor.model().clips().get("animation.parrot." + clip);
        if (animation == null || animation.length() <= 0) return;
        double duration = animation.length();
        ParrotConstruction.drawBird(actor,e.getPoseStack(),buffers,net.minecraft.client.renderer.LevelRenderer.getLightColor(level,perch.above(2)),
                origin.x,origin.y,origin.z,yaw,clip,((reaction>=0 && reaction<16?reaction:time)/20)%duration,1);
        buffers.endBatch();
    }

    @SubscribeEvent public static void render(RenderLevelStageEvent e) {
        if (e.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES || !playing()) return;
        double t = EventPlayer.get().presentationTick()+e.getPartialTick();
        var cam=e.getCamera().getPosition();
        var mc=Minecraft.getInstance();
        var buffers=mc.renderBuffers().bufferSource();
        var stack=e.getPoseStack();
        stack.pushPose();
        stack.translate(-cam.x,-cam.y,-cam.z);
        double rise=Math.max(0,t-220);
        boolean call=t>=40 && t<50 || t>=180 && t<190;
        String leader=rise>0 ? "fly_fast" : call ? "squawk" : "perched_idle";
        bird(e,0,PERCH.add(-rise*.12,rise*.18,-rise*.09),-65,leader,call?(t<100?t-40:t-180):t);
        for (int i=0;i<flock.length;i++) {
            Worker w=flock[i];
            double elapsed=t-(70+i*5);
            if (elapsed < 0) continue;
            double exitAge = Math.max(23, 160 - (70 + i*5));
            Vec3 point = w.position(elapsed,exitAge);
            var flight = ParrotFlight.along(w.position(elapsed-1,exitAge), point, w.position(elapsed+1,exitAge), -65);
            var actor = ParrotConstruction.parrot(w.variant);
            if (actor != null) {
                double contact = elapsed < 17 || elapsed > exitAge ? 0
                        : com.stardew.craft.port.PortJava.clamp(1-(point.y-w.work.y)/.35,0,1);
                flight.draw(actor,stack,buffers,net.minecraft.client.renderer.LevelRenderer.getLightColor(mc.level,
                        net.minecraft.core.BlockPos.containing(point)),(elapsed+i*1.7)/20,contact,(float)Math.min(1,elapsed/3));
            }
        }
        for (int i=0;i<32;i++) {
            double dt=t-80-(i%16)*5-(i/16)*10;
            if(dt<0 || dt>34) continue;
            var w=flock[i%20];
            double y=dt*.23-.008*dt*dt;
            if (y<0) y=-y*.24;
            stack.pushPose();
            stack.translate(w.work.x+Math.sin(i*2.4)*dt*.032,w.work.y+y,w.work.z+Math.cos(i*2.4)*dt*.021);
            stack.mulPose(Axis.ZP.rotation((float)(i+dt*.12)));
            stack.translate(-.5,-.4375,-.53);
            mc.getItemRenderer().renderModelLists(mc.getModelManager().getModel(ParrotConstruction.CHIP),
                    ItemStack.EMPTY,LIGHT,OverlayTexture.NO_OVERLAY,stack,buffers.getBuffer(RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS)));
            stack.popPose();
        }
        stack.popPose();
        buffers.endBatch();
    }

    private static void bird(RenderLevelStageEvent e,int index,Vec3 p,double yaw,String clip,double ticks) {
        var actor=ParrotConstruction.parrot(index);
        if (actor==null) return;
        var animation = actor.model().clips().get("animation.parrot." + clip);
        if (animation == null || animation.length() <= 0) return;
        double duration = animation.length();
        ParrotConstruction.drawBird(actor,e.getPoseStack(),Minecraft.getInstance().renderBuffers().bufferSource(),
                LIGHT,p.x,p.y,p.z,yaw,clip,(ticks/20)%duration,1);
    }

    @SubscribeEvent public static void flash(RenderGuiEvent.Post event) {
        if(!playing()) return;
        double age=EventPlayer.get().presentationTick()-160+event.getPartialTick();
        if(age>=0 && age<6) {
            var g=event.getGuiGraphics();
            g.fill(0,0,g.guiWidth(),g.guiHeight(),((int)((1-age/6)*255)<<24)|0xfff4cc);
        }
    }
}
