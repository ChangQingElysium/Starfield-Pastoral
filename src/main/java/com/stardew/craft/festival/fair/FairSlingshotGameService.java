package com.stardew.craft.festival.fair;

import com.stardew.craft.port.PortItemData;
import com.stardew.craft.server.ServerScopedState;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.entity.projectile.SlingshotProjectile;
import com.stardew.craft.festival.FairBoothVendor;
import com.stardew.craft.festival.FairFestivalService;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.item.weapon.SlingshotItem;
import com.stardew.craft.network.ObjectDialogueService;
import com.stardew.craft.network.payload.FairGalleryPosePayload;
import com.stardew.craft.network.payload.FairGameHudPayload;
import com.stardew.craft.network.payload.FairTargetHitPayload;
import com.stardew.craft.network.payload.OpenFairSlingshotGamePayload;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.sound.ModSounds;
import com.stardew.craft.warp.ModTeleport;
import net.minecraft.core.BlockPos;
import com.stardew.craft.port.net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import com.stardew.craft.port.net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.PlayerTickEvent;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.util.*;

@EventBusSubscriber(modid = StardewCraft.MODID)
public final class FairSlingshotGameService {
    public static final String TARGET_ID = "fair_slingshot_game";
    public static final String MARKER_TAG = TARGET_ID;
    public static final String SHOT = "stardewcraft:fair_gallery_shot";
    private static final String PLATE = "stardewcraft:fair_gallery_target";
    private static final String RETURN = "stardewcraft:fair_gallery_return";
    private static final int[] ROOMS = {-34,-14,6,26};
    private static final FairTargetCourse COURSE = new FairTargetCourse();
    private static final Map<UUID, Game> games = ServerScopedState.track("FairSlingshotGameService.games", new HashMap<>());

    private FairSlingshotGameService() {}

    public static void open(ServerPlayer player) {
        if (!FairFestivalService.canUseFairInteraction(player) || !FairBoothVendor.SLINGSHOT.atCounter(player)) return;
        PacketDistributor.sendToPlayer(player, OpenFairSlingshotGamePayload.prompt());
    }

    public static void start(ServerPlayer player) {
        if (!FairFestivalService.canUseFairInteraction(player) || !FairBoothVendor.SLINGSHOT.atCounter(player)
                || games.containsKey(player.getUUID())) return;
        var level = player.serverLevel();
        for (int room : ROOMS) {
            if (games.values().stream().anyMatch(g -> g.room == room)) continue;
            var floor = new BlockPos(room+8,52,-27);
            if (!level.getBlockState(floor).is(net.minecraft.world.level.block.Blocks.BRICKS)
                    || !level.noCollision(player, player.getBoundingBox().move(Vec3.atBottomCenterOf(floor.above()).subtract(player.position())))) continue;
            if (!PlayerStardewDataAPI.removeMoney(player, 50)) {
                ObjectDialogueService.show(player, "stardewcraft.fair.slingshot.no_money");
                return;
            }
            Game game = new Game(room);
            games.put(player.getUUID(),game);
            var tag = new CompoundTag();
            tag.putDouble("x",player.getX()); tag.putDouble("y",player.getY()); tag.putDouble("z",player.getZ());
            tag.putFloat("yaw",player.getYRot()); tag.putFloat("pitch",player.getXRot());
            player.getPersistentData().put(RETURN,tag);
            FairBoothVendor.SLINGSHOT.gesture(level);
            ModTeleport.to(player,level,floor.above(),180,0);
            PacketDistributor.sendToPlayer(player,OpenFairSlingshotGamePayload.enter());
            sendPose(player, FairGalleryPosePayload.HOLDING);
            return;
        }
        player.displayClientMessage(Component.translatable("building.stardewcraft.occupied"),true);
    }

    private static void sendPose(ServerPlayer player, int pose) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new FairGalleryPosePayload(player.getId(), pose));
    }

    @SubscribeEvent
    public static void track(PlayerEvent.StartTracking event) {
        if (event.getEntity() instanceof ServerPlayer viewer && event.getTarget() instanceof ServerPlayer shooter) {
            Game game = games.get(shooter.getUUID());
            if (game != null) PacketDistributor.sendToPlayer(viewer, new FairGalleryPosePayload(shooter.getId(),
                    game.drawTick >= 0 ? FairGalleryPosePayload.DRAWING : FairGalleryPosePayload.HOLDING));
        }
    }

    public static void draw(ServerPlayer p) {
        Game g = games.get(p.getUUID());
        if (g != null && g.tick < 1000 && g.drawTick < 0 && g.atLine(p)) {
            g.drawTick = Math.max(0, g.tick);
            sendPose(p, FairGalleryPosePayload.DRAWING);
        }
    }
    public static void release(ServerPlayer p) {
        Game g=games.get(p.getUUID());
        if (g==null || g.drawTick<0) return;
        int held = g.tick - g.drawTick;
        g.drawTick = -1;
        sendPose(p, FairGalleryPosePayload.HOLDING);
        if (!g.playing() || !g.atLine(p) || held<SlingshotItem.CHARGE_TICKS) return;
        var shot=new SlingshotProjectile(p.level(),p,ModItems.SLINGSHOT.toStack(),ModItems.STONE.toStack(),0);
        shot.addTag(SHOT);
        var look=p.getLookAngle();
        shot.shoot(look.x,look.y,look.z,(19+p.getRandom().nextInt(2))*3f/64f,0);
        if (p.serverLevel().addFreshEntity(shot)) {
            g.shots.put(shot,false);
            g.fired++;
            p.playNotifySound(ModSounds.SLINGSHOT.get(), SoundSource.PLAYERS, .8f,1);
        }
    }

    private static final class Game {
        final int room;
        final List<Plate> plates=new ArrayList<>();
        final Map<SlingshotProjectile,Boolean> shots=new HashMap<>();
        int tick=-20, next, fired, hits, score, drawTick=-1;
        Game(int room) {this.room=room;}
        boolean playing() {return tick>=0 && tick<1000;}
        boolean atLine(ServerPlayer p) {
            return p.level().dimension()==ModDimensions.STARDEW_VALLEY && p.getX()>room+1 && p.getX()<room+17
                    && p.getY()>=53 && p.getY()<57 && p.getZ()>=-27.75 && p.getZ()<-25.75;
        }
    }

    private static final class Plate {
        final Display.ItemDisplay display;
        final ItemStack item=ModItems.STONE.toStack();
        final int type;
        int x, speed, pause, wait;
        final int delay;
        Vec3 previous;

        Plate(ServerLevel level,int room,FairTargetCourse.Wave wave) {
            type=wave.type(); speed=wave.velocity(); x=speed>0 ? 0 : 960;
            pause=wave.pauseX(); delay=wave.pauseTicks();
            display=new Display.ItemDisplay(EntityType.ITEM_DISPLAY, level);
            PortItemData.set(item, DataComponents.CUSTOM_MODEL_DATA,new CustomModelData(16160+type));
            var nbt=new CompoundTag();
            display.saveWithoutId(nbt);
            nbt.put("item",com.stardew.craft.port.PortItemStacks.save(item, level.registryAccess())); nbt.putString("item_display","fixed");
            nbt.putInt("teleport_duration",1);
            display.load(nbt);
            display.addTag(PLATE);
            double z = wave.lane()==832 ? -24.25 : -39+(wave.lane()+28)/64.;
            display.setYRot(wave.lane()==832 ? 180 : 0);
            display.setPos(room+1+(x+28)/64.,54.25 + (1 - wave.lane()/832.)*1.55,z);
            previous=display.position();
            level.addFreshEntity(display);
            if (wave.lane() == 832) {
                level.playSound(null, display.blockPosition(), net.minecraft.sounds.SoundEvents.WOODEN_BUTTON_CLICK_ON,
                        SoundSource.BLOCKS, .8f, .8f);
            }
        }
        boolean advance(int room) {
            previous=display.position();
            if (wait>0) {
                if (--wait==0) {speed=-speed;pause=-1;}
            } else {
                for(int i=0;i<3;i++) {
                    x+=speed;
                    if(pause>=0 && Math.abs(x-pause)<=Math.abs(speed)) {wait=delay;break;}
                }
            }
            display.setPos(room+1+(x+28)/64.,display.getY(),display.getZ());
            return x<0 || x+56>1024 || display.isRemoved();
        }
        double contact(Vec3 start, Vec3 end, double flightFraction) {
            Vec3 from = start.subtract(previous);
            Vec3 to = end.subtract(previous.lerp(display.position(), flightFraction));
            // Native plate silhouette in sixteenths; test all stepped solid bands, swept by the pellet.
            double nearest=Double.POSITIVE_INFINITY;
            for (AABB band : TARGET_SHAPE) {
                if (band.contains(from)) return 0;
                var hit=band.clip(from,to);
                if (hit.isPresent()) nearest=Math.min(nearest,from.distanceToSqr(hit.get())/Math.max(1e-12,from.distanceToSqr(to)));
            }
            return nearest;
        }
    }
    // Half widths/heights of the 24-pixel plate. Its FIXED transform draws it 14 model units across.
    private static final List<AABB> TARGET_SHAPE = List.of(band(3, 12), band(6, 11), band(7, 10), band(8, 9),
            band(9, 8), band(10, 7), band(11, 5), band(12, 3));

    private static AABB band(int x, int y) {
        double unit = 14.0 / (24 * 16);
        return new AABB(-x*unit, -y*unit, -1.5*unit, x*unit, y*unit, 1.5*unit).inflate(.12);
    }
    private record Hit(Plate plate,double distance) {}

    public static void moveShot(SlingshotProjectile shot) {
        if (!(shot.level() instanceof ServerLevel level)) return;
        Game g=shot.getOwner() instanceof ServerPlayer player ? games.get(player.getUUID()) : null;
        if (g==null || !g.playing() || !g.shots.containsKey(shot)) {shot.discard();return;}
        Vec3 from=shot.position(),to=from.add(shot.getDeltaMovement());
        var wall=level.clip(new ClipContext(from,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,shot));
        Vec3 end = wall.getLocation();
        double distance = from.distanceTo(to);
        double flightFraction = distance > 0 ? Math.min(1, from.distanceTo(end) / distance) : 0;
        var contacts=new ArrayList<Hit>();
        for (Plate plate:g.plates) {
            double contact = plate.contact(from, end, flightFraction);
            if (Double.isFinite(contact)) contacts.add(new Hit(plate, contact));
        }
        contacts.sort(Comparator.comparingDouble(Hit::distance));
        for (Hit hit:contacts) {
            Plate plate=hit.plate();
            if(!g.shots.put(shot,true)) g.hits++;
            g.score+=switch(plate.type){case 1->2;case 2->5;default->1;};
            var where=plate.display.position();
            PacketDistributor.sendToPlayersTrackingEntity(plate.display, new FairTargetHitPayload(where.x, where.y, where.z, plate.type));
            level.playSound(null,plate.display.blockPosition(),plate.type==0 ? ModSounds.BREAKING_GLASS.get()
                    : ModSounds.POTTERY_SMASH.get(),SoundSource.PLAYERS,.8f,1);
            g.plates.remove(plate);plate.display.discard();
            if(plate.type!=0){shot.discard();break;}
        }
        if(wall.getType()!=HitResult.Type.MISS || shot.tickCount>60) shot.discard();
        if(shot.isRemoved()) g.shots.remove(shot);
        else shot.setPos(to);
    }

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post event) {
        if(!(event.getEntity() instanceof ServerPlayer p)) return;
        Game g=games.get(p.getUUID());
        if(g==null) {
            if(p.getPersistentData().contains(RETURN)) returnToBooth(p);
            return;
        }
        if (!FairFestivalService.canUseFairInteraction(p) || !p.isAlive()) {finish(p,false);return;}
        if (!new AABB(g.room + 1, 53, -39, g.room + 17, 58, -23).contains(p.position())
                || p.level().dimension() != ModDimensions.STARDEW_VALLEY) {
            finish(p, false);
            return;
        }
        if (!g.atLine(p)) ModTeleport.to(p,p.serverLevel(),g.room+8.5,53,-26.5,p.getYRot(),p.getXRot());
        if (++g.tick==0 || g.tick==1000) p.playNotifySound(ModSounds.WHISTLE.get(),SoundSource.PLAYERS,1,1);
        if (g.tick>=1020) {finish(p,true);return;}
        if (!g.playing()) return;
        while(g.next<COURSE.waves.size() && COURSE.waves.get(g.next).tick()<=g.tick)
            g.plates.add(new Plate(p.serverLevel(),g.room,COURSE.waves.get(g.next++)));
        g.plates.removeIf(plate->{
            if (!plate.advance(g.room)) return false;
            plate.display.discard();return true;
        });
        if (g.tick % 10 == 0) {
            PacketDistributor.sendToPlayer(p, new FairGameHudPayload(FairGameHudPayload.GALLERY,
                    1000 - g.tick, g.score, g.fired > 1 ? FairTargetCourse.accuracy(g.hits, g.fired) : -1));
        }
    }
    private static void returnToBooth(ServerPlayer p) {
        var data=p.getPersistentData();
        if (!data.contains(RETURN)) return;
        var tag=data.getCompound(RETURN);data.remove(RETURN);
        if(p.level().dimension()==ModDimensions.STARDEW_VALLEY && p.isAlive())
            ModTeleport.to(p,p.serverLevel(),tag.getDouble("x"),tag.getDouble("y"),tag.getDouble("z"),tag.getFloat("yaw"),tag.getFloat("pitch"));
    }
    public static void finish(ServerPlayer p,boolean reward) {
        Game g=games.remove(p.getUUID());
        if (g==null) return;
        g.plates.forEach(t->t.display.discard());g.shots.keySet().forEach(SlingshotProjectile::discard);
        PacketDistributor.sendToPlayer(p, FairGameHudPayload.HIDDEN);
        sendPose(p, FairGalleryPosePayload.FINISHED);
        returnToBooth(p);
        int accuracy=FairTargetCourse.accuracy(g.hits,g.fired);
        int finalScore=(int)(g.score*FairTargetCourse.multiplier(accuracy));
        int tokens=reward ? FairTargetCourse.tokens(finalScore) : 0;
        if(tokens>0) PlayerStardewDataAPI.addFairStarTokens(p,tokens);
        PacketDistributor.sendToPlayer(p,new OpenFairSlingshotGamePayload(reward ? 2 : 3,g.score,g.hits,g.fired,tokens,PlayerStardewDataAPI.getFairStarTokens(p)));
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if(event.getEntity() instanceof ServerPlayer p) finish(p,false);
    }
    @SubscribeEvent public static void reloadEntity(EntityJoinLevelEvent event) {
        if(event.loadedFromDisk() && (event.getEntity().getTags().contains(PLATE) || event.getEntity().getTags().contains(SHOT))) event.setCanceled(true);
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event) {games.clear();}
}
