package com.stardew.craft.client.gingerisland;

import com.stardew.craft.port.PortCamera;
import com.google.gson.Gson;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.gingerisland.GingerIslandBlocks;
import com.stardew.craft.gingerisland.IslandParrotWorks;
import com.stardew.craft.gingerisland.IslandTraderBlock;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.model.ModelAnimation;
import com.stardew.craft.sound.ModSounds;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Random;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;

import com.stardew.craft.port.PortVertex;
/** Plays the authored construction showcase in site-local tiles, using the server's purchase and build clocks. */
@EventBusSubscriber(modid="stardewcraft", value=Dist.CLIENT)
public final class ParrotConstruction {
    private record Leg(double start, double end, String kind, int[] origin, int[] dest, Vec3 approach, Vec3 exit) {}
    private record Bird(String variant, double birth, Leg[] legs) {}
    private record Debris(String kind, int[] tile, double birth, double life, double vx, double vy,
                          double gravity, double spin, boolean bounce) {}
    private record Area(int left, int north, int width, int depth) {
        int[] tile(Random rng, int margin) {
            return new int[]{left-margin+rng.nextInt(width+2*margin), north+rng.nextInt(depth)};
        }
    }
    private record Cue(double time, int x, int z, String sound) {}
    private record Scene(float yaw, Bird[] birds, Debris[] particles, Area area, Cue[] cues) {}
    private record Performance(long start, Scene scene) {}
    private static final Map<BlockPos,Performance> performances = new HashMap<>();
    private static final List<String> VARIANTS = List.of("green_crested","green_small","macaw_large","macaw_small");
    private record Cursor(long purchase, double age) {}
    private static final Map<BlockPos,Cursor> cursors = new HashMap<>();
    private static java.lang.ref.WeakReference<ClientLevel> world = new java.lang.ref.WeakReference<>(null);
    private static Map<String,HutActors.Actor> actors = Map.of();
    private static Scene bridge, exit, turtle, resort, farmhouse, mailbox, obelisk, trader, digBridge, express;
    private static final ResourceLocation CRUMB = id("textures/particle/ginger_island/walnut_crumb.png");
    private static final ResourceLocation DUST = id("textures/particle/ginger_island/completion-dust-native.png");
    private static final ModelResourceLocation CHUNK = new ModelResourceLocation(id("block/ginger_island/construction_chunk_3d"),"standalone");
    static final ModelResourceLocation CHIP = new ModelResourceLocation(id("block/ginger_island/construction_chip_3d"),"standalone");
    private static final ModelResourceLocation WOOD = new ModelResourceLocation(id("block/ginger_island/construction_wood_3d"),"standalone");
    private static long flashTick = -100;
    private static BlockPos flashSite = BlockPos.ZERO;

    private static ResourceLocation id(String path) { return new ResourceLocation("stardewcraft",path); }

    static void load(ResourceManager resources, HutActors.Actor leader, HutActors.Actor green,
                     HutActors.Actor macaw, HutActors.Actor smallMacaw) {
        performances.clear();
        bridge = read(resources,"bridge");
        // Fit the original work rectangle to the bar and lodge foundations in the builder map.
        resort = new Scene(180, bridge.birds, new Debris[0], new Area(-7,-6,22,9), new Cue[0]);
        farmhouse = new Scene(180,bridge.birds,new Debris[0],new Area(-10,-6,10,7),new Cue[0]);
        mailbox = new Scene(180,bridge.birds,new Debris[0],new Area(-1,0,2,1),new Cue[0]);
        obelisk = new Scene(180,bridge.birds,new Debris[0],new Area(-1,-3,2,3),new Cue[0]);
        trader = new Scene(180,bridge.birds,new Debris[0],new Area(IslandTraderBlock.BASE.getX()-IslandParrotWorks.TRADER.perch.getX()-3,
                IslandTraderBlock.BASE.getZ()-IslandParrotWorks.TRADER.perch.getZ()-1,7,3),new Cue[0]);
        express = new Scene(180,bridge.birds,new Debris[0],new Area(1,-1,3,2),new Cue[0]);
        digBridge = new Scene(180,bridge.birds,new Debris[0],new Area(-4,1,4,1),new Cue[0]);
        exit = read(resources,"exit");
        turtle = read(resources,"west_turtle");
        actors = Map.of("green_crested",leader,"green_small",green,"macaw_large",macaw,"macaw_small",smallMacaw);
    }

    static HutActors.Actor parrot(int variant) {
        return actors.get(VARIANTS.get(variant));
    }

    private static Scene read(ResourceManager resources,String site) {
        try (var reader=resources.getResourceOrThrow(id("island_actor_native/volcano_"+site+"_scene.json")).openAsReader()) {
            return new Gson().fromJson(reader,Scene.class);
        } catch (Exception e) { throw new IllegalStateException("Invalid parrot construction scene for "+site,e); }
    }

    /** A late observer reconstructs the same flight from the broadcast purchase tick.
     * The showcase supplies the stagger and leg durations. The TMX work area supplies
     * new ground targets on every landing, including the final hop before departure. */
    private static Scene flight(Scene source, BlockPos perch, long start) {
        var cached = performances.get(perch);
        if (cached != null && cached.start == start) return cached.scene;
        var rng = new Random(start ^ Long.rotateLeft(perch.asLong(), 21));
        var birds = new Bird[source.birds.length];
        var debris = new ArrayList<Debris>();
        var cues = new ArrayList<Cue>();
        var area = source.area;
        for (int i = 0; i < birds.length; i++) {
            var timing = source.birds[i];
            var legs = new Leg[timing.legs.length];
            int[] from = i == 0 ? new int[]{0,0} : area.tile(rng,5);
            String variant = i == 0 ? timing.variant : VARIANTS.get(rng.nextInt(VARIANTS.size()));
            Vec3 approach = Vec3.ZERO;
            for (int j = 0; j < legs.length; j++) {
                var clock = timing.legs[j];
                boolean departing = clock.kind.equals("fly_away");
                int[] to = area.tile(rng,departing ? 5 : 0);
                if (clock.kind.equals("hop")) {
                    // A worker covers its patch in short hops; a large lodge still gets a crew across its full width.
                    to[0] = Mth.clamp(to[0], from[0] - 3, from[0] + 3);
                    to[1] = Mth.clamp(to[1], from[1] - 2, from[1] + 2);
                }
                // Small MC props have fewer solid landing squares than their SDV work rectangles.
                // Rotate the active workers; the rest approach over the shoulders of the site.
                Vec3 exit = Vec3.ZERO;
                int lane = (i + j) % 4;
                if (!departing && area.width * area.depth <= 24 && lane != 0) {
                    double angle = Math.toRadians(i * 137.5 + j * 51);
                    double radius = .65 + lane * .55;
                    exit = new Vec3(radius * Math.cos(angle), .72 + .75 * lane,
                            radius * Math.sin(angle));
                }
                legs[j] = new Leg(clock.start,clock.end,clock.kind,from,to,approach,exit);
                approach = exit;
                if (!departing && exit == Vec3.ZERO) {
                    var fragment = chip(rng,to,clock.end,false);
                    if ((source == resort || source == farmhouse || source == mailbox || source == trader || source == digBridge || source == express)) fragment = new Debris(List.of("wood","chip","chunk").get(rng.nextInt(3)),
                            to,fragment.birth,fragment.life,fragment.vx,fragment.vy,fragment.gravity,fragment.spin,false);
                    debris.add(fragment);
                }
                from = to;
            }
            birds[i] = new Bird(variant,timing.birth,legs);
            wingSounds(legs,i == 10 || i == 20,(source == resort || source == farmhouse || source == mailbox || source == trader || source == digBridge || source == express),rng,cues);
        }
        for (int i = 0; source != resort && source != farmhouse && source != mailbox && source != express && i < 16; i++) {
            debris.add(new Debris("dust",area.tile(rng,0),8+i*.015,.8,
                    (rng.nextInt(3)-1)/4.,.25,0,0,false));
            debris.add(chip(rng,area.tile(rng,0),8,true));
            debris.add(chip(rng,area.tile(rng,0),8,true));
        }
        var scene = new Scene(source.yaw,birds,debris.toArray(Debris[]::new),area,cues.toArray(Cue[]::new));
        performances.put(perch,new Performance(start,scene));
        return scene;
    }

    private static Debris chip(Random rng,int[] tile,double at,boolean completion) {
        return new Debris("chunk",tile,at,1+rng.nextInt(500)/1000.,
                (rng.nextInt(5)-2)/4.,completion ? 4 : 3,completion ? .125 : .0625,
                (rng.nextInt(9)-4)*.05,completion);
    }

    private static void wingSounds(Leg[] legs, boolean soundBird, boolean beach, Random rng, List<Cue> cues) {
        int frame = 0;
        double at = legs[0].start;
        for (var leg : legs) {
            boolean arrival = leg.kind.equals("first_descent");
            boolean away = leg.kind.equals("fly_away");
            while (at < leg.end - 1.e-7) {
                double t = (at-leg.start)/(leg.end-leg.start);
                boolean fast = arrival || away || t < .5 || t > .8535533906
                        || leg.kind.equals("leader_descent");
                frame = (frame+1)%3;
                if (frame == 0) {
                    int x = (int)Math.round(Mth.lerp(t,leg.origin[0],leg.dest[0]));
                    int z = (int)Math.round(Mth.lerp(t,leg.origin[1],leg.dest[1]));
                    if (soundBird && (!away || t < .5)) cues.add(new Cue(at,x,z,"wing"));
                    if (fast && !arrival && !away && (leg.exit == null || leg.exit.y == 0)) {
                        if (beach) {
                            for (var sound : List.of("axe","dirty","craft"))
                                if (rng.nextDouble() < .05) cues.add(new Cue(at,x,z,sound));
                        } else if (rng.nextDouble() < .15) cues.add(new Cue(at,x,z,"hammer"));
                    }
                }
                at += fast ? (frame == 0 ? .1 : .05) : (frame == 0 ? .3 : .2);
            }
        }
    }

    static void render(RenderLevelStageEvent event, ClientLevel level, BlockPos perch, long start, long finished) {
        var camera=event.getCamera().getPosition();
        if (!perch.closerToCenterThan(camera,36)) return;
        if (world.get()!=level) {
            world=new java.lang.ref.WeakReference<>(level);
            cursors.clear();
            performances.clear();
            flashTick=-100;
        }
        double time=level.getGameTime()+event.getPartialTick();
        if (finished>=0 && time-finished>=120) return;
        boolean idle=start<0;
        // Island instance perches are shifted by their site; identify the work in authored coordinates.
        var site=perch.subtract(com.stardew.craft.gingerisland.IslandInstanceSlots.translation(level, perch));
        boolean west=site.equals(IslandParrotWorks.WEST.perch);
        boolean house = site.equals(IslandParrotWorks.HOUSE.perch);
        boolean post = site.equals(IslandParrotWorks.MAILBOX.perch);
        boolean tower = site.equals(IslandParrotWorks.OBELISK.perch);
        boolean shop = site.equals(IslandParrotWorks.TRADER.perch);
        boolean dig = site.equals(IslandParrotWorks.DIG_SITE.perch);
        boolean station = site.equals(IslandParrotWorks.EXPRESS.perch);
        boolean beach = station || dig || shop || post || tower || house || site.equals(IslandParrotWorks.RESORT.perch);
        if (idle && !level.getBlockState(perch).is(GingerIslandBlocks.get(west || beach ?"ginger_parrot_perch":"ginger_volcano_parrot_perch"))) return;
        boolean shortcut=perch.subtract(com.stardew.craft.gingerisland.IslandInstanceSlots.translation(level, perch)).equals(IslandParrotWorks.EXIT.perch);
        Scene scene=station ? express : dig ? digBridge : shop ? trader : post ? mailbox : tower ? obelisk : house ? farmhouse : beach ? resort : west ? turtle : shortcut ? exit : bridge;
        if (!west && !idle) scene=flight(scene,perch,start);
        double age=idle ? -1 : Math.max(0,(time-start)/20);
        if (finished>=0 && time>=finished) age=8+(time-finished)/20;
        else if (age>=8) age=7.999;
        var stack=event.getPoseStack();
        var buffers=Minecraft.getInstance().renderBuffers().bufferSource();
        int light=LevelRenderer.getLightColor(level,perch.above(2));
        stack.pushPose();
        stack.translate(perch.getX()+.5-camera.x,perch.getY()-camera.y,perch.getZ()+.5-camera.z);
        // The river surface is one block below the completed deck. Bring the flock up
        // on its last stroke so feet meet the bridge when the server places it.
        double height=(shortcut || west || beach) ? .04 : Mth.lerp(ease(Mth.clamp((age-7.65)/.35,0,1)),.015,1.02);
        if (age<3) {
            String clip="perched_idle";
            double phase=(time%80)/20;
            if (age>=0 && age<1) { clip="squawk"; phase=age*.5; }
            else if (age>=1 && age<1.6) { clip="chomp"; phase=age-1; }
            else if (age>=2 && age<2.5) { clip="squawk"; phase=age-2; }
            drawBird(actors.get("green_crested"),stack,buffers,light,0,1.625,0,scene.yaw,clip,phase,1);
            if (!idle) feed(event,stack,buffers,light,age,scene.yaw);
        }
        if (!idle) {
            var previous=cursors.get(perch);
            double from=previous!=null && previous.purchase==start ? previous.age : age-.075;
            if (age<.2 && (previous==null || previous.purchase!=start)) sound(level,perch,ModSounds.PARROT_SQUAWK.get(),.85F,1);
            if (from<1 && age>=1) sound(level,perch,ModSounds.EAT.get(),.9F,1);
            if (from<2 && age>=2) sound(level,perch,ModSounds.PARROT_SQUAWK.get(),.9F,1.05F);
            if (!west && finished>=0 && age>=8 && age<8.2) { flashTick=finished; flashSite=perch; }
            if (from < 8.8 && age >= 8.8 && age-from < .5) sound(level,perch,ModSounds.SECRET1.get(),.9F,1);
            if (age>=3) {
                for (int i=0;i<scene.birds.length;i++) fly(scene.birds[i],i,scene.yaw,age,height,stack,buffers,level,perch);
                for (int i=0;i<scene.particles.length;i++) {
                    var fx=scene.particles[i];
                    if (!west && age>=fx.birth && age<fx.birth+fx.life) debris(event,stack,buffers,light,fx,age-fx.birth,height + (beach ? workHeight(perch,fx.tile,fx.birth) : 0));
                    if (west && from<fx.birth && age>=fx.birth && age-from<.5 && !fx.bounce && fx.kind.equals("chunk") && i%7==0)
                        sound(level,perch.offset(fx.tile[0],0,fx.tile[1]),ModSounds.HIT_ENEMY.get(),.6F,.94F+(i%5)*.035F);
                }
                int flap=(int)Math.floor((age-3)*5);
                if (west && age<10.5 && Math.floor((from-3)*5)<flap && age-from<.5 && flap%2==0)
                    sound(level,perch,ModSounds.PARROT_FLAP.get(),.38F,1+(flap%3)*.05F);
            }
            if (!west && age>from && age-from<.5) {
                for (var cue : scene.cues) {
                    if (from<cue.time && cue.time<=age)
                        sound(level,perch.offset(cue.x,0,cue.z),switch (cue.sound) {
                            case "axe" -> ModSounds.AXCHOP.get();
                            case "dirty" -> ModSounds.DIRTY_HIT.get();
                            case "craft" -> ModSounds.CRAFTING.get();
                            case "hammer" -> ModSounds.HAMMER.get();
                            default -> ModSounds.PARROT_FLAP.get();
                        }, "wing".equals(cue.sound) ? .38F : .6F,1);
                }
            }
            cursors.put(perch,new Cursor(start,age));
        }
        stack.popPose();
        buffers.endBatch();
    }

    private static void sound(ClientLevel level, BlockPos pos, SoundEvent sound, float volume, float pitch) {
        level.playLocalSound(pos.getX()+.5,pos.getY()+1,pos.getZ()+.5,sound,SoundSource.BLOCKS,volume,pitch,false);
    }
    private static double ease(double t) { return t<.5 ? 2*t*t : 1-2*(1-t)*(1-t); }
    private static double wingCycles(double t) {
        return Math.min(t,.5)/.2 + Mth.clamp(t-.5,0,.3535533906)/.7 + Math.max(0,t-.8535533906)/.2;
    }

    private static void fly(Bird bird,int index,float perchYaw,double t,double floor,PoseStack stack,
                            MultiBufferSource buffers,ClientLevel level,BlockPos perch) {
        if (t<bird.birth) return;
        double previousYaw=index==0 ? perchYaw : Double.NaN;
        double cycles=index==0 ? -1.25 : 0;
        for (var leg:bird.legs) {
            double dx=leg.dest[0]-leg.origin[0], dz=leg.dest[1]-leg.origin[1];
            double yaw=dx==0 && dz==0 ? previousYaw : Math.toDegrees(Math.atan2(-dx,-dz));
            if (!Double.isFinite(yaw)) yaw=perchYaw;
            if (!Double.isFinite(previousYaw)) previousYaw=yaw;
            boolean hop=leg.kind.equals("hop");
            double elapsed=Mth.clamp(t-leg.start,0,leg.end-leg.start);
            cycles+=hop ? wingCycles(elapsed) : elapsed/.2;
            if (t>=leg.end) {
                Vec3 end = flightPoint(leg,index,1,0,0,previousYaw);
                Vec3 prior = flightPoint(leg,index,.94,0,0,previousYaw);
                previousYaw = ParrotFlight.along(prior,end,end,yaw).yaw();
                continue;
            }
            if (t<leg.start) return;
            double u=elapsed/(leg.end-leg.start);
            double fromHeight = floor + workHeight(perch, leg.origin, t);
            double toHeight = floor + workHeight(perch, leg.dest, t);
            boolean away = leg.kind.equals("fly_away");
            // Once the crew has touched down it gathers lift before the next working pass.
            double contact = hop ? Math.max(1 - u / .18, (u - .83) / .17)
                    : away ? 1 - u / .07 : (u - .83) / .17;
            if (leg.kind.equals("leader_descent")) contact = Math.max(contact, 1 - u / .22);
            if (u < .5 && leg.approach != null && leg.approach.y > 0
                    || u >= .5 && leg.exit != null && leg.exit.y > 0) contact = 0;
            contact = Mth.clamp(contact, 0, 1);
            Vec3 before = flightPoint(leg, index, u - .035, fromHeight, toHeight, previousYaw);
            Vec3 at = flightPoint(leg, index, u, fromHeight, toHeight, previousYaw);
            Vec3 after = flightPoint(leg, index, u + .035, fromHeight, toHeight, previousYaw);
            if (perch.subtract(com.stardew.craft.gingerisland.IslandInstanceSlots.translation(level, perch)).equals(IslandParrotWorks.WEST.perch)) {
                double centerX = -3 - Math.max(0,t-8)*1.875;
                double sx = (at.x-centerX)/1.8, sz = (at.z-3)/1.5;
                double shell = 1.54*Math.sqrt(Math.max(0,1-sx*sx-sz*sz));
                at = at.add(0,shell,0); before = before.add(0,shell,0); after = after.add(0,shell,0);
            }
            var flight = ParrotFlight.along(before, at, after, yaw);
            double heading = previousYaw + Mth.wrapDegrees(flight.yaw() - previousYaw) * ease(Math.min(1, elapsed / .21));
            float opacity = (float)(away ? 1-Mth.clamp((u-.84)/.16,0,1)
                    : index==0 ? 1 : Mth.clamp((t-bird.birth)/.25,0,1));
            int light = LevelRenderer.getLightColor(level, BlockPos.containing(perch.getX()+.5+at.x,
                    perch.getY()+at.y+.3,perch.getZ()+.5+at.z));
            new ParrotFlight(at, heading, flight.pitch(), flight.bank()).draw(actors.get(bird.variant), stack,
                    buffers, light, cycles * .2 + index * .073, contact, opacity);
            return;
        }
    }

    private static Vec3 flightPoint(Leg leg, int index, double phase, double base, double landing, double entryYaw) {
        double u = com.stardew.craft.port.PortJava.clamp(phase, 0, 1);
        double dx = leg.dest[0] - leg.origin[0], dz = leg.dest[1] - leg.origin[1];
        double length = Math.hypot(dx, dz);
        double sign = (index % 2 == 0 ? 1 : -1);
        double progress = u * u * (3 - 2 * u);
        double bend = sign * Math.min(.65, length * .13) * Math.sin(Math.PI * progress);
        double x = leg.origin[0] + dx * progress - dz / Math.max(1,length) * bend;
        double z = leg.origin[1] + dz * progress + dx / Math.max(1,length) * bend;
        double y = Mth.lerp(progress,base,landing);
        switch (leg.kind) {
            case "fly_away" -> {
                // Carry the existing heading into a climbing turn, then disperse beyond the worksite.
                double yaw = Math.toRadians(entryYaw + sign * (18 + index % 5 * 4) * u);
                double run = 13 * u * u + 3 * u;
                x = leg.origin[0] - Math.sin(yaw) * run;
                z = leg.origin[1] - Math.cos(yaw) * run;
                y = base + 8 * u * u + 2.8 * u;
            }
            case "first_descent" -> y += 4 * (1 - progress);
            case "leader_descent" -> y += (1.625 - base) * (1 - progress) + .30 * Math.sin(Math.PI*u);
            default -> y += (.75 + Math.min(length,3) * .22) * Math.sin(Math.PI*u);
        }
        Vec3 point = new Vec3(x,y,z);
        if (leg.approach == null || leg.exit == null) return point;
        if (leg.kind.equals("fly_away")) return point.add(leg.approach);
        return point.add(leg.approach.lerp(leg.exit, progress));
    }

    // In the last stroke the birds lift to the incoming roof. Interpolate the
    // landing endpoints across the span; a column beneath a path cannot jerk a bird up.
    private static double workHeight(BlockPos perch, int[] tile, double time) {
        // Compare in authored coordinates: island instance perches are shifted by their site.
        var level = net.minecraft.client.Minecraft.getInstance().level;
        if (level != null) perch = perch.subtract(com.stardew.craft.gingerisland.IslandInstanceSlots.translation(level, perch));
        int x = perch.getX() + tile[0], z = perch.getZ() + tile[1];
        if (perch.equals(IslandParrotWorks.EXPRESS.perch)) return tile[0]>=1 && tile[0]<=3 && tile[1]>=-1 && tile[1]<=0 ? 3.6875 : 0;
        if (perch.equals(IslandParrotWorks.DIG_SITE.perch)) return tile[1] == 1 && tile[0] >= -4 && tile[0] <= -1 ? .5 : 0;
        if (perch.equals(IslandParrotWorks.HOUSE.perch)) {
            if (x<129 || x>137 || z<1874 || z>1880) return 0;
            return Mth.lerp(ease(Mth.clamp((time-7.35)/.65,0,1)),1,6);
        }
        if (perch.equals(IslandParrotWorks.OBELISK.perch) || perch.equals(IslandParrotWorks.MAILBOX.perch)) {
            boolean tower = perch.equals(IslandParrotWorks.OBELISK.perch);
            BlockPos target = tower ? com.stardew.craft.gingerisland.IslandFarmServices.OBELISK
                    : com.stardew.craft.gingerisland.IslandFarmServices.MAILBOX;
            if (x != target.getX() || z != target.getZ()) return 0;
            return (tower ? 3.94 : 1.5) * ease(Mth.clamp((time-7.35)/.65,0,1));
        }
        if (perch.equals(IslandParrotWorks.TRADER.perch)) return Math.abs(x-IslandTraderBlock.BASE.getX())<=3
                && Math.abs(z-IslandTraderBlock.BASE.getZ())<=1
                ? 4.4 * ease(Mth.clamp((time-7.35)/.65,0,1)) : 0;
        boolean bar = x >= 168 && x <= 176 && z >= 1887 && z <= 1893;
        boolean lodge = x >= 179 && x <= 189 && z >= 1886 && z <= 1893;
        if (!bar && !lodge) return 0;
        double roof = (lodge ? 7 : 5.5) - .55 * Math.abs(z - 1890);
        return roof * ease(Mth.clamp((time - 7.35) / .65, 0, 1));
    }

    static void drawBird(HutActors.Actor actor,PoseStack stack,MultiBufferSource buffers,int light,
                                 double x,double y,double z,double yaw,String clip,double sample,float opacity) {
        stack.pushPose();
        stack.translate(x,y,z);
        stack.mulPose(Axis.YP.rotationDegrees((float)yaw));
        stack.scale(1/16F,1/16F,1/16F);
        String name = "animation.parrot." + clip;
        var animation = actor.model().clips().get(name);
        var request = animation.loop() ? ModelAnimation.loop(name).withTime(sample) : ModelAnimation.at(name, sample);
        var pose = actor.playback().sample(request, sample, 0);
        HutActors.geometry.renderGeometry(stack,buffers,light,actor.model(),pose,opacity);
        stack.popPose();
    }

    private static void feed(RenderLevelStageEvent event,PoseStack stack,MultiBufferSource buffers,int light,double t,float yaw) {
        double rad=Math.toRadians(yaw);
        stack.pushPose();
        stack.translate(-.375*Math.sin(rad),2.375,-.375*Math.cos(rad));
        if (t<1) {
            // Throw from the player's side; the last frame meets the beak.
            stack.translate(.3*(1-t),-.68*(1-t)+2.7*t*(1-t),.72*(1-t));
            stack.mulPose(Axis.YP.rotationDegrees((float)(35+150*t)));
            stack.mulPose(Axis.ZP.rotationDegrees((float)(-36+48*t)));
            float size=(float)(.48-.14*t);
            stack.scale(size,size,size);
            var mc=Minecraft.getInstance();
            mc.getItemRenderer().renderStatic(ModItems.GOLDEN_WALNUT.get().getDefaultInstance(),ItemDisplayContext.FIXED,
                    light,OverlayTexture.NO_OVERLAY,stack,buffers,mc.level,0);
        } else {
            double tick=(t-1)*60;
            for (int i=0;i<6;i++) {
                if (tick>=33+i*4.8) continue;
                stack.pushPose();
                stack.translate(((i%3)-1)*.015625*tick, (1.5*tick-.03125*tick*(tick-1))/16,(i/3-.5)*.009*tick);
                quad(event,stack,buffers,light,CRUMB,0,1,.1875F,(float)((i-2)*.07*tick));
                stack.popPose();
            }
        }
        stack.popPose();
    }

    private static void debris(RenderLevelStageEvent event,PoseStack stack,MultiBufferSource buffers,int light,
                               Debris e,double age,double floor) {
        double n=age*60;
        double x=n*e.vx;
        double y=e.vy*n-e.gravity*n*(n-1)/2;
        stack.pushPose();
        stack.translate(e.tile[0]+x/16,floor+y/16,e.tile[1]);
        if (e.kind.equals("dust")) {
            int frame=Math.min(7,(int)(age*10));
            quad(event,stack,buffers,light,DUST,frame/8F,(frame+1)/8F,1,0);
        } else {
            // The source burst lasts under 1.5 s, so only the first ground bounce is visible.
            if (e.bounce && y<0) {
                double hit=1+2*e.vy/e.gravity;
                double dt=Math.max(0,n-hit);
                stack.translate(-e.vx*dt/32,(-y+Math.max(0,dt*e.vy*.5-.0875*dt*dt))/16,0);
            }
            stack.translate(0,.16,0);
            stack.mulPose(Axis.XP.rotation((float)(.25+e.spin*n*.6)));
            stack.mulPose(Axis.YP.rotation((float)(-.65+e.spin*n*.37)));
            stack.mulPose(Axis.ZP.rotation((float)(-.7+e.spin*n)));
            stack.translate(-.5,-.4375,-.53);
            var mc=Minecraft.getInstance();
            mc.getItemRenderer().renderModelLists(mc.getModelManager().getModel(switch(e.kind) { case "wood" -> WOOD; case "chip" -> CHIP; default -> CHUNK; }),ItemStack.EMPTY,light,
                    OverlayTexture.NO_OVERLAY,stack,buffers.getBuffer(RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS)));
        }
        stack.popPose();
    }

    private static void quad(RenderLevelStageEvent event,PoseStack stack,MultiBufferSource buffers,int light,
                             ResourceLocation texture,float u,float end,float size,float spin) {
        stack.mulPose(PortCamera.rotation(event.getCamera()));
        stack.mulPose(Axis.ZP.rotation(spin));
        var out=buffers.getBuffer(RenderType.entityTranslucent(texture));
        for (int i=0;i<4;i++) {
            boolean right=i==1 || i==2, top=i>=2;
            PortVertex.of(out).addVertex(stack.last().pose(),(right?.5F:-.5F)*size,(top?.5F:-.5F)*size,0)
                    .setColor(-1).setUv(right?end:u,top?0:1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                    .setNormal(stack.last(),0,0,1).endVertex();
        }
    }

    @SubscribeEvent public static void flash(RenderGuiEvent.Post event) {
        var mc=Minecraft.getInstance();
        if (mc.level==null || mc.level!=world.get() || mc.player==null || !flashSite.closerToCenterThan(mc.player.position(),36)) return;
        double ticks=mc.level.getGameTime()-flashTick+event.getPartialTick();
        if (ticks<0 || ticks>=10/3.) return;
        int alpha=(int)((1-ticks*.3)*255);
        var g=event.getGuiGraphics();
        g.fill(0,0,g.guiWidth(),g.guiHeight(),(alpha<<24)|0xFFFFFF);
    }
}
