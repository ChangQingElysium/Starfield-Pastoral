package com.stardew.craft.client.weapon;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.stardew.craft.Config;
import com.stardew.craft.client.weapon.glow.DendriteMesh;
import net.minecraft.client.renderer.MultiBufferSource;
import com.stardew.craft.client.weapon.glow.FxMesh;
import com.stardew.craft.client.weapon.glow.PixelNoise;
import com.stardew.craft.combat.skill.WeaponGroundContact;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import com.stardew.craft.port.net.neoforged.neoforge.client.event.ClientTickEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.stardew.craft.port.PortVertex;
/**
 * The steel falchion's marks on the actual sampled ground, in temper colours; gameplay still owns the line and the trace.
 * The carving line is a groove cut along the ground: a white core, a row of temper colour each side, char flecks at
 * the lips, carved end to end in a breath and cooling white to gold to violet to blue over its five seconds; where an
 * enemy steps on it that stretch heats white again and throws sparks; at the end the groove closes from the sides.
 * The echo's trace is a row of short slanted slash marks laid along the path as the player runs, each born white and
 * cooling the same way; when the echo ends every mark flashes and a ghost falchion ({@code falchion_ghost}, built in
 * Blockbench) erupts point first out of it, holds, and breaks into sparks. The carving itself is done by that ghost
 * falchion dragged through the ground hilt first. The groove and the marks are hand-drawn grids ({@link FalchionArt}).
 */
public final class SteelFalchionLineEffectClient {
    private static final Map<Integer,Line> LINES=new LinkedHashMap<>();
    private static final List<Spark> SPARKS=new ArrayList<>();
    private static final DendriteMesh GHOST=new DendriteMesh("falchion_ghost","falchion_ghost_paint","falchion_ghost_hot");
    /** The ghost falchion's model units to blocks: its 34-unit length is about a block. */
    private static final float GS=0.031f,GHOST_LEN=26*GS;
    private static final float T=1/16f;
    /** Cold to hot: steel, steel light, gold light, pale gold, white, white. */
    private static final int[] CORE={0xA9AFBA,0xD5D9E0,0xF3DE9A,0xFFF3C4,0xFFFFFF,0xFFFFFF};
    /** Cold to hot: blue, violet, bronze, gold, gold light, pale gold. */
    private static final int[] INNER={0x3E4FA6,0x8A4F8E,0xB9784A,0xDDB45E,0xF3DE9A,0xFFF3C4};
    private static final int[] OUTER={0x263066,0x3E4FA6,0x8A4F8E,0xB9784A,0xDDB45E,0xF3DE9A};
    private static final int[] LIP={0x1C2033,0x1C2033,0x1C2033,0x263066,0x263066,0x3E4FA6};
    /** A spark's colour as it cools in flight. */
    private static final int[] SPARK={0xFFFFFF,0xFFF3C4,0xF3DE9A,0xDDB45E,0xB9784A,0x8A4F8E};
    private static ClientLevel level;
    private SteelFalchionLineEffectClient(){}
    public static void ensureLevel(){var next=Minecraft.getInstance().level;if(next!=level){level=next;LINES.clear();SPARKS.clear();SteelFalchionTraceClientState.clear();}}
    public static void create(int id,double x,double y,double z,int duration,float width){
        ensureLevel();Vec3 p=new Vec3(x,y,z);if(level==null||!finite(p)||duration<=0)return;
        LINES.put(id,new Line(p,level.getGameTime(),com.stardew.craft.port.PortJava.clamp(duration,1,120),nowMs(0)));
        while(LINES.size()>32)LINES.remove(LINES.keySet().iterator().next());
    }
    public static void addPoint(int id,double x,double y,double z){
        ensureLevel();Line line=LINES.get(id);var actor=Minecraft.getInstance().player;Vec3 p=new Vec3(x,y,z);
        if(line==null||actor==null||!finite(p))return;
        Vec3 old=line.previous;line.previous=p;
        // The carving line arrives as one long jump; the trace comes in small steps behind the runner
        if(line.carve==null){line.carve=old.distanceTo(p)>2;line.cutAt=nowMs(0);}
        if(!validSegment(old,p)){line.add(null,0);trim(line);return;}
        int steps=Math.max(1,(int)Math.ceil(old.distanceTo(p)/.35));
        double now=nowMs(0);
        for(int i=0;i<=steps;i++){
            Vec3 probe=old.lerp(p,i/(double)steps);var hit=WeaponGroundContact.find(level,actor,probe);
            Vec3 point=hit==null?null:hit.getLocation().add(0,.03,0);
            Vec3 prior=line.points.isEmpty()?null:com.stardew.craft.port.PortJava.getLast(line.points);
            if(point!=null&&prior!=null&&Math.abs(point.y-prior.y)>.55)line.add(null,now);
            if(point==null||prior==null||point.distanceToSqr(prior)>.0001)line.add(point,now);
        }
        trim(line);
    }
    private static void trim(Line line){while(line.points.size()>256){com.stardew.craft.port.PortJava.removeFirst(line.points);com.stardew.craft.port.PortJava.removeFirst(line.born);}}
    public static void pulse(int id,int duration){
        ensureLevel();Line l=LINES.get(id);if(l==null)return;
        l.pulseUntil=level.getGameTime()+com.stardew.craft.port.PortJava.clamp(duration,0,10);
        // The packet only names the line: heat the stretch nearest whoever just stepped on it
        double best=1.2*1.2,bs=-1;Vec3 at=null;var me=Minecraft.getInstance().player;
        for(Entity e:level.entitiesForRendering()){
            if(!(e instanceof LivingEntity)||!e.isAlive()||e==me)continue;
            double[] near=l.nearest(e.position());
            if(near!=null&&near[0]<best*(e instanceof Player?0.5:1)){best=near[0];bs=near[1];at=new Vec3(near[2],near[3],near[4]);}
        }
        if(at==null)return;
        double now=nowMs(0);l.reheats.add(new double[]{bs,now});if(l.reheats.size()>12)com.stardew.craft.port.PortJava.removeFirst(l.reheats);
        burstSparks(at,14,now,0.11,(int)bs*31+id);
    }
    public static void burst(int id){
        ensureLevel();Line l=LINES.get(id);if(l==null)return;l.burstUntil=level.getGameTime()+8;l.burstMs=nowMs(0);
        Vec3 last=null;for(Vec3 p:l.points)if(p!=null)last=p;
        if(last!=null){
            level.playLocalSound(last.x,last.y,last.z,net.minecraft.sounds.SoundEvents.ANVIL_PLACE,net.minecraft.sounds.SoundSource.PLAYERS,0.3f,1.7f,false);
            level.playLocalSound(last.x,last.y,last.z,net.minecraft.sounds.SoundEvents.FIRE_EXTINGUISH,net.minecraft.sounds.SoundSource.PLAYERS,0.25f,1.6f,false);
        }
    }
    public static void remove(int id){ensureLevel();LINES.remove(id);}
    public static void onClientTick(ClientTickEvent.Post event){
        ensureLevel();if(level==null||Minecraft.getInstance().isPaused())return;long now=level.getGameTime();
        LINES.values().removeIf(l->now>Math.max(l.end+4,l.burstUntil+16));
        double ms=nowMs(0);
        SPARKS.removeIf(s->ms-s.born>s.life);
        // The carving head throws sparks while it runs along the groove
        for(Line l:LINES.values()){
            if(!Boolean.TRUE.equals(l.carve)||ms-l.cutAt>200)continue;
            double[] head=l.at(l.length()*Math.min(1,(ms-l.cutAt)/160));
            if(head!=null)burstSparks(new Vec3(head[0],head[1],head[2]),3,ms,0.09,(int)(ms/50));
        }
    }
    private static void burstSparks(Vec3 at,int n,double now,double speed,int seed){
        for(int i=0;i<n&&SPARKS.size()<400;i++){
            double a=PixelNoise.h32(i,3,seed)*Math.PI*2,up=0.5+0.6*PixelNoise.h32(i,5,seed),v=speed*(0.5+0.7*PixelNoise.h32(i,7,seed));
            SPARKS.add(new Spark(at,new Vec3(Math.cos(a)*v*0.5,up*v,Math.sin(a)*v*0.5),now+i*6,280+180*PixelNoise.h32(i,9,seed)));
        }
    }
    private static double nowMs(float partial){return level==null?0:(level.getGameTime()+partial)*50.0;}
    public static void onRenderLevel(RenderLevelStageEvent event){
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES)return;ensureLevel();
        if(level==null||!Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()||(LINES.isEmpty()&&SPARKS.isEmpty()))return;
        var mc=Minecraft.getInstance();var cam=event.getCamera();Vec3 eye=cam.getPosition();float partial=event.getPartialTick();
        double now=nowMs(partial);var buffers=mc.renderBuffers().bufferSource();Matrix4f m=event.getPoseStack().last().pose();
        VertexConsumer body=buffers.getBuffer(WeaponEffectRenderTypes.PROJECTILE_BODY);
        List<Runnable> glows=new ArrayList<>();List<Line> bursting=new ArrayList<>();
        for(Line l:LINES.values()){
            if(l.points.stream().noneMatch(p->p!=null&&p.distanceToSqr(eye)<48*48))continue;
            if(Boolean.TRUE.equals(l.carve))groove(body,glows,m,eye,l,now);
            else{marks(body,glows,m,eye,l,now);if(l.burstMs>=0)bursting.add(l);}
        }
        Vector3f right=new Vector3f(cam.getLeftVector()).negate(),up=new Vector3f(cam.getUpVector());
        for(Spark s:SPARKS){
            double age=now-s.born;if(age<0)continue;double t=age/1000;
            Vec3 p=s.at.add(s.v.scale(age/50)).add(0,-4.5*t*t,0);
            int c=SPARK[Math.min(5,(int)(age/s.life*6))];
            square(body,m,p.subtract(eye),right,up,age<s.life*0.5?1.3f:1f,c);
        }
        buffers.endBatch(WeaponEffectRenderTypes.PROJECTILE_BODY);
        if(!glows.isEmpty()){VertexConsumer g=buffers.getBuffer(WeaponEffectRenderTypes.MOLTEN_GLOW);glowOut=g;glows.forEach(Runnable::run);buffers.endBatch(WeaponEffectRenderTypes.MOLTEN_GLOW);}
        for(Line l:LINES.values())if(Boolean.TRUE.equals(l.carve))carver(buffers,m,eye,l,now);
        for(Line l:bursting)blades(buffers,m,eye,l,now);
    }
    private static VertexConsumer glowOut;
    /** How hot a stretch at {@code s} is: its own heat, raised where the line was stepped on lately. */
    private static double heat(Line l,double s,double own,double now){
        double h=own;
        for(double[] r:l.reheats){double age=now-r[1];if(age<0||age>1400)continue;h=Math.max(h,Math.exp(-Math.pow((s-r[0])/0.7,2))*(age<300?1:1-(age-300)/1100));}
        return h;
    }
    private static int band(double h){return Math.max(0,Math.min(5,(int)(h*5.99)));}
    private static void groove(VertexConsumer out,List<Runnable> glows,Matrix4f m,Vec3 eye,Line l,double now){
        double age=now-l.start*50.0,dur=(l.end-l.start)*50.0,len=l.length();
        double cut=len*Math.min(1,(now-l.cutAt)/160);
        double base=age<300?1:Math.max(0.12,1-(age-300)/3400);
        double close=Math.max(0,(age-(dur-600))/600);
        int cols=(int)(cut/T);
        for(int c=0;c<cols;c++){
            double s=(c+0.5)*T;double[] at=l.at(s);if(at==null)continue;
            double h=heat(l,s,cut-s<0.6&&now-l.cutAt<400?1:base,now);int b=band(h);
            Vec3 p=new Vec3(at[0],at[1],at[2]);float dx=(float)at[3],dz=(float)at[4];
            // The groove's cross-section from the hand-drawn grid, sixteen columns a round; it closes from the lips in
            for(int j=-3;j<=3;j++){
                int a=Math.abs(j);
                if(close>0&&a>(1-close)*3.6)continue;
                int[] ramp=ramp(FalchionArt.GROOVE[j+3].charAt(c%16));
                if(ramp!=null)flat(out,m,p.subtract(eye),dx,dz,0,j*T,T,ramp[b]);
            }
            if(h>0.55&&c%4==0){final double hh=h;final Vec3 q=p;glows.add(()->flatGlow(glowOut,m,q.subtract(eye),dx,dz,4*T,5*T,0xFFE9B0,(float)(0.14*(hh-0.55)/0.45)));}
        }
    }
    private static void marks(VertexConsumer out,List<Runnable> glows,Matrix4f m,Vec3 eye,Line l,double now){
        double len=l.length();int n=(int)Math.floor((len-0.1)/0.5);
        for(int k=0;k<n;k++){
            double s=0.25+0.5*k;double[] at=l.at(s);if(at==null)continue;
            double born=l.bornAt(s),age=now-born;if(age<0)continue;
            double own=age<120?1:Math.max(0.12,1-(age-120)/2600);
            double bt=l.burstMs<0?-1:now-l.burstMs-delay(l,k,n);
            if(bt>=0)own=bt<320?1:Math.max(0,1-(bt-320)/300);
            if(bt>620)continue;
            int b=band(heat(l,s,own,now));
            float dx=(float)at[3],dz=(float)at[4];
            // The slash axis: 50 degrees off the path, and a little to one side by turns
            double ca=Math.cos(0.87),sa=Math.sin(0.87);
            float ax=(float)(dx*ca-dz*sa),az=(float)(dx*sa+dz*ca);
            float side=(float)((PixelNoise.h32(k,2,l.seed)-0.5)*3*T);
            Vec3 p=new Vec3(at[0]-dz*side,at[1],at[2]+dx*side).subtract(eye);
            // The hand-drawn slash mark, opening from its middle out
            String[] mk=FalchionArt.MARK;int w=mk[0].length(),half=w/2,grow=(int)Math.min(half,age/10);
            for(int r=0;r<mk.length;r++)for(int i=-grow;i<=grow;i++){
                int[] ramp=ramp(mk[r].charAt(i+half));
                if(ramp!=null)flat(out,m,p,ax,az,i*T,(1-r)*T,T,ramp[b]);
            }
            double hh=heat(l,s,own,now);
            if(hh>0.45){final Vec3 q=p;glows.add(()->flatGlow(glowOut,m,q,ax,az,12*T,3*T,0xFFE9B0,(float)(0.14*(hh-0.45)/0.55)));}
        }
    }
    /** The echo's blades rise from the oldest end of the path to the newest, in a fifth of a second. */
    private static int[] ramp(char ch){return switch(ch){case 'c'->CORE;case 'i'->INNER;case 'o'->OUTER;case 'l'->LIP;default->null;};}
    private static double delay(Line l,int k,int n){return n<=1?0:200.0*k/(n-1);}
    /**
     * The echo's blades: ghost falchions erupting point first out of the trace, from its oldest end to its newest, white
     * hot as they come up; they hold and break into sparks.
     */
    private static void blades(MultiBufferSource buffers,Matrix4f m,Vec3 eye,Line l,double now){
        Matrix4f[] pose=GHOST.pose("idle",0);if(pose==null)return;
        double len=l.length();int n=(int)Math.floor((len-0.1)/0.5);int every=Math.max(1,(int)Math.ceil(n/28.0));
        for(int k=0;k<n;k+=every){
            double bt=now-l.burstMs-delay(l,k,n);if(bt<0||bt>470)continue;
            double s=0.25+0.5*k;double[] at=l.at(s);if(at==null)continue;
            float dx=(float)at[3],dz=(float)at[4];
            double ca=Math.cos(0.87),sa=Math.sin(0.87);
            Vector3f ax=new Vector3f((float)(dx*ca-dz*sa),0,(float)(dx*sa+dz*ca)),up=new Vector3f(0,1,0);
            if(((k/every)&1)==1)ax.negate();
            Vector3f across=new Vector3f(ax).cross(up);
            float rise=(float)(bt<110?back(bt/110):1);
            int alpha=bt<300?255:(int)(255*Math.max(0,1-(bt-300)/170));
            if(bt>=300&&!l.shattered.contains(k)){l.shattered.add(k);burstSparks(new Vec3(at[0],at[1]+0.45,at[2]),8,now,0.1,k*13+l.seed);}
            float size=GS*1.3f*(0.85f+0.25f*PixelNoise.h32(k,4,l.seed));
            // Up out of the ground, the hilt still under it
            Vector3f pos=new Vector3f((float)(at[0]-eye.x),(float)(at[1]-eye.y-(1-rise)*GHOST_LEN*1.3f-0.12),(float)(at[2]-eye.z));
            GHOST.draw(buffers,bt<130?1:0,m,FxMesh.frame(pos,ax,up,across,size),pose,i->true,0xFFFFFF,alpha);
        }
    }
    /**
     * The carving line's ghost falchion: point down in the ground at the start, white hot, dragged hilt first to the end
     * of the line in the carving's 160 ms with the point trailing under the ground; then it pulls up out and fades.
     */
    private static void carver(MultiBufferSource buffers,Matrix4f m,Vec3 eye,Line l,double now){
        double t=now-l.cutAt;if(t<0||t>410)return;
        Matrix4f[] pose=GHOST.pose("idle",0);if(pose==null)return;
        double len=l.length();double[] at=l.at(Math.max(0.01,Math.min(len-0.01,len*Math.min(1,t/160))));if(at==null)return;
        Vector3f along=new Vector3f((float)at[3],0,(float)at[4]);
        Vector3f u=new Vector3f(along).mul(-0.6f).add(0,-0.8f,0).normalize();
        // Turned 60 degrees about its own length so the flat shows to whoever carved it, who looks along the line
        Vector3f side=new Vector3f(along).cross(0,1,0).normalize();
        Vector3f r=new Vector3f(along).mul(0.5f).add(new Vector3f(side).mul(0.87f));
        r.sub(new Vector3f(u).mul(r.dot(u))).normalize();
        Vector3f f=new Vector3f(r).cross(u).normalize();
        double lift=t<160?0:(t-160)/250;
        Vector3f ground=new Vector3f((float)(at[0]-eye.x),(float)(at[1]-eye.y+0.8*lift),(float)(at[2]-eye.z));
        Vector3f origin=new Vector3f(ground).sub(new Vector3f(u).mul(GHOST_LEN-0.28f));
        int alpha=t<160?255:(int)(255*Math.max(0,1-lift));
        GHOST.draw(buffers,t<220?1:0,m,FxMesh.frame(origin,r,u,f,GS),pose,i->true,0xFFFFFF,alpha);
    }
    private static double back(double x){double c=1.9;x-=1;return 1+(c+1)*x*x*x+c*x*x;}
    /** A flat texel on the ground: {@code along} and {@code side} in blocks from {@code p} along (dx,dz) and across it. */
    private static void flat(VertexConsumer out,Matrix4f m,Vec3 p,float dx,float dz,float along,float side,float size,int rgb){
        float nx=-dz,nz=dx,h=size/2;
        float cx=(float)p.x+dx*along+nx*side,cy=(float)p.y,cz=(float)p.z+dz*along+nz*side;
        int r=rgb>>16&255,g=rgb>>8&255,b=rgb&255;
        PortVertex.of(out).addVertex(m,cx-dx*h-nx*h,cy,cz-dz*h-nz*h).setColor(r,g,b,255).endVertex();
        PortVertex.of(out).addVertex(m,cx-dx*h+nx*h,cy,cz-dz*h+nz*h).setColor(r,g,b,255).endVertex();
        PortVertex.of(out).addVertex(m,cx+dx*h+nx*h,cy,cz+dz*h+nz*h).setColor(r,g,b,255).endVertex();
        PortVertex.of(out).addVertex(m,cx+dx*h-nx*h,cy,cz+dz*h-nz*h).setColor(r,g,b,255).endVertex();
    }
    private static void flatGlow(VertexConsumer out,Matrix4f m,Vec3 p,float dx,float dz,float lenAlong,float wide,int rgb,float a){
        float nx=-dz,nz=dx,hl=lenAlong/2,hw=wide/2;float cx=(float)p.x,cy=(float)p.y+0.005f,cz=(float)p.z;
        int r=rgb>>16&255,g=rgb>>8&255,b=rgb&255,al=(int)(255*com.stardew.craft.port.PortJava.clamp(a,0,1));
        PortVertex.of(out).addVertex(m,cx-dx*hl-nx*hw,cy,cz-dz*hl-nz*hw).setColor(r,g,b,al).endVertex();
        PortVertex.of(out).addVertex(m,cx-dx*hl+nx*hw,cy,cz-dz*hl+nz*hw).setColor(r,g,b,al).endVertex();
        PortVertex.of(out).addVertex(m,cx+dx*hl+nx*hw,cy,cz+dz*hl+nz*hw).setColor(r,g,b,al).endVertex();
        PortVertex.of(out).addVertex(m,cx+dx*hl-nx*hw,cy,cz+dz*hl-nz*hw).setColor(r,g,b,al).endVertex();
    }
    private static void square(VertexConsumer out,Matrix4f m,Vec3 p,Vector3f r,Vector3f u,float k,int rgb){
        float h=T*0.6f*k;int cr=rgb>>16&255,cg=rgb>>8&255,cb=rgb&255;float x=(float)p.x,y=(float)p.y,z=(float)p.z;
        PortVertex.of(out).addVertex(m,x-r.x*h-u.x*h,y-r.y*h-u.y*h,z-r.z*h-u.z*h).setColor(cr,cg,cb,255).endVertex();
        PortVertex.of(out).addVertex(m,x+r.x*h-u.x*h,y+r.y*h-u.y*h,z+r.z*h-u.z*h).setColor(cr,cg,cb,255).endVertex();
        PortVertex.of(out).addVertex(m,x+r.x*h+u.x*h,y+r.y*h+u.y*h,z+r.z*h+u.z*h).setColor(cr,cg,cb,255).endVertex();
        PortVertex.of(out).addVertex(m,x-r.x*h+u.x*h,y-r.y*h+u.y*h,z-r.z*h+u.z*h).setColor(cr,cg,cb,255).endVertex();
    }
    static boolean validSegment(Vec3 a,Vec3 b){double d=a.distanceToSqr(b);return Double.isFinite(d)&&d>.0001&&d<=64;}
    private static boolean finite(Vec3 p){return Double.isFinite(p.x)&&Double.isFinite(p.y)&&Double.isFinite(p.z);}
    static float opacity(float age,int duration){return age<0||age>=duration?0:Math.min(1,age/2)*Math.min(1,(duration-age)/10);}
    private record Spark(Vec3 at,Vec3 v,double born,double life){}
    private static final class Line{
        final List<Vec3> points=new ArrayList<>();final List<Double> born=new ArrayList<>();final List<double[]> reheats=new ArrayList<>();
        final Set<Integer> shattered=new HashSet<>();
        final long start,end;final int seed;Vec3 previous;long pulseUntil,burstUntil;double burstMs=-1,cutAt;Boolean carve;
        Line(Vec3 p,long start,int duration,double ms){this.previous=p;this.start=start;this.end=start+duration;this.cutAt=ms;this.seed=(int)(start*7919);}
        void add(Vec3 p,double ms){points.add(p);born.add(ms);}
        double length(){double s=0;Vec3 prev=null;for(Vec3 p:points){if(p!=null&&prev!=null)s+=p.distanceTo(prev);prev=p;}return s;}
        /** The point {@code s} blocks along the path and the unit ground direction there: {x, y, z, dx, dz}. */
        double[] at(double s){
            Vec3 prev=null;double acc=0;
            for(Vec3 p:points){
                if(p!=null&&prev!=null){double d=p.distanceTo(prev);
                    if(acc+d>=s&&d>1e-6){double f=(s-acc)/d;Vec3 q=prev.lerp(p,f);double hx=p.x-prev.x,hz=p.z-prev.z,hl=Math.hypot(hx,hz);
                        if(hl<1e-6)return null;return new double[]{q.x,q.y,q.z,hx/hl,hz/hl};}
                    acc+=d;}
                prev=p;
            }
            return null;
        }
        /** When the path reached {@code s} blocks along. */
        double bornAt(double s){
            Vec3 prev=null;double acc=0;
            for(int i=0;i<points.size();i++){Vec3 p=points.get(i);
                if(p!=null&&prev!=null){acc+=p.distanceTo(prev);if(acc>=s)return born.get(i);}
                prev=p;}
            return born.isEmpty()?0:com.stardew.craft.port.PortJava.getLast(born);
        }
        /** The squared ground distance from {@code q} to the path and where: {d2, s, x, y, z}. */
        double[] nearest(Vec3 q){
            Vec3 prev=null;double acc=0;double[] best=null;
            for(Vec3 p:points){
                if(p!=null&&prev!=null){double hx=p.x-prev.x,hz=p.z-prev.z,l2=hx*hx+hz*hz,d=Math.sqrt(l2);
                    double f=l2<1e-9?0:com.stardew.craft.port.PortJava.clamp(((q.x-prev.x)*hx+(q.z-prev.z)*hz)/l2,0,1);
                    double x=prev.x+hx*f,z=prev.z+hz*f,d2=(q.x-x)*(q.x-x)+(q.z-z)*(q.z-z);
                    if(best==null||d2<best[0])best=new double[]{d2,acc+d*f,x,prev.y+(p.y-prev.y)*f,z};
                    acc+=d;}
                prev=p;
            }
            return best;
        }
    }
}
