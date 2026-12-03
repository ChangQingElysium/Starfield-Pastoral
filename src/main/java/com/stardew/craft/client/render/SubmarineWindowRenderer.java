package com.stardew.craft.client.render;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.client.fishpond.ClientFishPondFishRenderer;
import com.stardew.craft.festival.SubmarineReef;
import com.stardew.craft.festival.nightmarket.SubmarineVoyage;
import com.stardew.craft.item.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import java.util.ArrayList;
import java.util.List;

import com.stardew.craft.port.PortVertex;
/** The viewing windows share a world-space reef. Glints and silhouettes follow the source's
 * independent per-frame rolls, so two spectators see the same passing animal. */
final class SubmarineWindowRenderer {
    private enum Effect {
        GLOW(.001,598), FLASH(.001,18), MERMAID(.00005,192), FISH(.00035,982);
        final double probability;
        final int lifetime;
        Effect(double roll, int lifetime) {
            this.probability = 1-Math.pow(1-roll,3); // Three 60 Hz game frames per server tick.
            this.lifetime = lifetime;
        }
    }
    private record Sighting(Effect effect, long birth, long seed) {}
    private static final int[] MERMAID_FRAMES = {0,1,2,1};
    private static final List<Sighting> visible = new ArrayList<>();
    private static long previous = -1, trip = -1;

    private static final MultiBufferSource.BufferSource scenery = MultiBufferSource.immediate(new BufferBuilder(16384));

    static void reset() {
        visible.clear();
        trip = previous = -1;
    }

    static void draw(PoseStack pose, MultiBufferSource.BufferSource buffers, Vec3 eye,
                     SubmarineVoyage voyage, long diveStart, double time) {
        if (!voyage.docked()) {
            drawScenery(pose,scenery,eye,voyage,diveStart,time);
            scenery.endBatch();
        } else if (trip != -1) {
            reset();
        }
        // The tint is between the eye and the reef. Flush the fauna first so its depth
        // test sees the actual rocks, and the same water colour covers both.
        water(pose,buffers,eye,voyage,time);
    }

    private static void drawScenery(PoseStack pose, MultiBufferSource.BufferSource buffers, Vec3 eye,
                                    SubmarineVoyage voyage, long diveStart, double time) {
        var mc = Minecraft.getInstance();
        var level = mc.level;
        if (level == null) return;
        long tick = level.getGameTime();
        double elapsed = time-voyage.startedAt();
        boolean travelling = !voyage.docked() && (voyage.returning() || elapsed < SubmarineVoyage.TRAVEL_TICKS);
        double bow = SubmarineReef.height(voyage,time,false), pilot = SubmarineReef.height(voyage,time,true);
        if (bow>0 && bow<1 || pilot>0 && pilot<1) {
            for (var cell : SubmarineReef.CELLS) {
                double lift = cell.pilot() ? pilot : bow;
                if (lift<=0 || lift>=1 || level.getBlockState(cell.pos()).is(cell.state().getBlock())) continue;
                var p = cell.pos();
                pose.pushPose();
                pose.translate(p.getX()-eye.x,p.getY()-eye.y-(1-lift)*(cell.pilot()?2.125:1.625),p.getZ()-eye.z);
                mc.getBlockRenderer().renderSingleBlock(cell.state(),pose,buffers,LevelRenderer.getLightColor(level,p),OverlayTexture.NO_OVERLAY);
                pose.popPose();
            }
        }
        drawBubbles(pose,buffers,eye,voyage,time);
        if (voyage.returning()) {
            if (elapsed<110 && trip==diveStart) {
                // Existing silhouettes sink with the bottom on ascent, independently of the bubbles.
                pose.pushPose();pose.translate(0,-elapsed*6/64,0);
                for (var sighting:visible) drawSighting(sighting,voyage.startedAt()-sighting.birth(),pose,buffers,eye);
                pose.popPose();
            }
            return;
        }
        if (travelling || diveStart<0) return;
        long bottom=diveStart+SubmarineVoyage.TRAVEL_TICKS;
        if (trip!=diveStart || previous<tick-982 || tick<previous) {
            visible.clear(); previous=Math.max(bottom,tick-982)-1; trip=diveStart;
        }
        for (long t=Math.max(bottom,previous+1);t<=tick;t++) {
            for (var effect : Effect.values()) {
                long seed=hash(t ^ hash(diveStart + effect.ordinal()));
                if (unit(seed)<effect.probability) visible.add(new Sighting(effect,t,hash(seed)));
            }
        }
        previous=tick;
        visible.removeIf(s -> tick-s.birth()>=s.effect().lifetime);
        for (var event:visible) drawSighting(event,time-event.birth(),pose,buffers,eye);
    }

    private static void drawBubbles(PoseStack pose, MultiBufferSource.BufferSource buffers, Vec3 eye,
                                    SubmarineVoyage voyage,double time) {
        // Positions and birth times are sampled in world coordinates, including on late join.
        long tick=(long)time;
        for (long birth=Math.max(voyage.startedAt(),tick-110);birth<=tick;birth++) {
            long seed=hash(birth ^ hash(voyage.startedAt()));
            boolean moving=voyage.returning() || birth-voyage.startedAt()<SubmarineVoyage.TRAVEL_TICKS;
            if (unit(seed)>=(moving ? 1-.89*.89*.89 : 1-.99*.99*.99)) continue;
            int kind=(int)((seed>>>17)%3);
            double age=time-birth;
            double speed=(moving ? 3-kind : 1-.2*kind)*3/64;
            double y=voyage.returning()?50-age*speed:43+age*speed;
            if (y<43 || y>50) continue;
            double x=17.5+22*unit(seed>>>25)+.19*Math.sin(age*2*Math.PI/30);
            double z=143.1+2.5*unit(seed>>>41);
            NightMarketSprite.draw(pose,buffers,eye,x,y,z,132+kind*8,20,8,8,.4f,0xff517deb);
        }
    }

    // Water extinction in front of the real reef. Three nested contours follow the turn
    // of the bow and the recessed pilot window. The two shelf silhouettes rise through it.
    private static final double[][] COAST={{12.7,157},{12.7,151},{18.2,150.8},{20.1,148.1},
            {22.8,146.55},{35.2,146.55},{38,148.1},{40,150.8},{40,155}};
    private static void water(PoseStack pose,MultiBufferSource.BufferSource buffers,Vec3 eye,SubmarineVoyage v,double time) {
        double d=v.depth(time), lift=SubmarineReef.height(v,time,false);
        int green=(int)(50*(1-d)), blue=(int)(255*Math.max(.2,1-d));
        var layer=RenderType.debugQuads();
        var out=buffers.getBuffer(layer);
        pose.pushPose();pose.translate(-eye.x,-eye.y,-eye.z);
        for(int n=3;n>=1;n--) {
            double a=(.65-.51*lift)/n;
            int color=((int)(255*a)<<24)|(green<<8)|blue;
            for (int i=1;i<COAST.length;i++) {
                var p=COAST[i-1];var q=COAST[i];
                float x1=(float)(p[0]+(p[0]-28)*n*.035),x2=(float)(q[0]+(q[0]-28)*n*.035);
                float z1=(float)(p[1]-n*.36),z2=(float)(q[1]-n*.36);
                PortVertex.of(out).addVertex(pose.last(),x1,41,z1).setColor(color).endVertex();
                PortVertex.of(out).addVertex(pose.last(),x2,41,z2).setColor(color).endVertex();
                PortVertex.of(out).addVertex(pose.last(),x2,51,z2).setColor(color).endVertex();
                PortVertex.of(out).addVertex(pose.last(),x1,51,z1).setColor(color).endVertex();
            }
        }
        pose.popPose();buffers.endBatch(layer);
    }

    private static void drawSighting(Sighting s,double age,PoseStack pose,MultiBufferSource.BufferSource buffers,Vec3 eye) {
        if (age<0 || age>=s.effect().lifetime) return;
        double t=age/s.effect().lifetime;
        double x=20+18*unit(s.seed()), y=45.4+1.6*unit(s.seed()>>>16), z=142.5+2.8*unit(s.seed()>>>32);
        switch(s.effect()) {
            case FLASH -> NightMarketSprite.draw(pose,buffers,eye,x,y,z,16*(int)(age/2),146,16,13,.85f,0xff638bea);
            case GLOW -> NightMarketSprite.draw(pose,buffers,eye,34.5-11*t,42.6+.24*Math.sin(age*2*Math.PI/110),
                    152.5+3.8*unit(s.seed()),3,194,16,16,.43f,0x80ffffff);
            case MERMAID -> NightMarketSprite.draw(pose,buffers,eye,15.8+.19*Math.sin(age*2*Math.PI/70),42+9*t,150.5,
                    67+24*MERMAID_FRAMES[(int)(age/3.84)%4],189,24,53,1.45f,0xff1848a2);
            case FISH -> {
                var level=Minecraft.getInstance().level;
                int kind=(int)((s.seed()>>>17)%3);
                var item=switch(kind){case 0->ModItems.MIDNIGHT_SQUID;case 1->ModItems.EEL;default->ModItems.SHRIMP;};
                x=41-28*t;y+=.18*Math.sin(age*2*Math.PI/70);
                pose.pushPose();pose.translate(x-eye.x,y-eye.y,z-eye.z);
                ClientFishPondFishRenderer.renderFish(new ItemStack(item.get()),pose,buffers,level,
                        LevelRenderer.getLightColor(level,BlockPos.containing(x,y,z)),180,0,(float)(3*Math.sin(age*.08)),.85f);
                pose.popPose();
            }
        }
    }

    private static double unit(long n) {return (n&65535)/65536.0;}
    private static long hash(long n) {
        n=(n^(n>>>30))*0xbf58476d1ce4e5b9L;
        n=(n^(n>>>27))*0x94d049bb133111ebL;
        return n^(n>>>31);
    }
}
