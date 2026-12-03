package com.stardew.craft.farm;

import com.stardew.craft.sound.ModSounds;
import com.stardew.craft.time.ServerRealTickTaskScheduler;
import java.util.Comparator;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import java.util.Set;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;

/** Paired entries from Data/HomeRenovations. Each bit belongs to one residence. */
public enum FarmhouseRenovation {
    CRIB("remove_crib", "build_crib", 0),
    BEDROOM("open_bedroom", "close_bedroom", 10_000),
    SOUTHERN("add_southern_room", "remove_southern_room", 30_000),
    CORNER("add_corner_room", "remove_corner_room", 20_000),
    DINING("add_dining_room", "remove_dining_room", 150_000),
    CUBBY("add_cubby", "remove_cubby", 10_000),
    ATTIC("add_farupperroom", "remove_farupperroom", 60_000),
    EXTENDED("add_extendedcorner", "remove_extendedcorner", 100_000),
    DINING_WALL("add_diningroomwall", "remove_diningroomwall", 10_000);

    public static final int PLAN_WIDTH = 77, PLAN_HEIGHT = 50;

    public byte[] preview(ServerLevel level, int tier, int flags) {
        return FarmhouseFloorPlan.preview(level,tier,flags,this);
    }

    public Set<ChunkPos> affectedChunks(ServerLevel level, FarmInstance farm, int tier, int flags) {
        return affectedChunks(level,farm,null,tier,flags);
    }

    public Set<ChunkPos> affectedChunks(ServerLevel level,
            FarmInstance farm, CabinRoom cabin, int tier, int flags) {
        return FarmhouseFloorPlan.renovationChunks(level,farm,tier,flags,this,cabin);
    }

    private static final TicketType<ChunkPos> SITE_TICKET = TicketType.create("stardewcraft_renovation",
            Comparator.comparingLong(ChunkPos::toLong),160);

    /** A remote quote must wait for saved occupants as well as the block data. */
    public static boolean prepareSite(ServerLevel level, Set<ChunkPos> chunks) {
        boolean ready = true;
        for (var chunk : chunks) {
            if (FarmhouseFloorPlan.entitiesReady(level,chunk.getMiddleBlockPosition(0))) continue;
            level.getChunkSource().addRegionTicket(SITE_TICKET,chunk,2,chunk);
            ready = false;
        }
        return ready;
    }

    private final String forward;
    private final String reverse;
    private final int price;

    FarmhouseRenovation(String forward, String reverse, int price) {
        this.forward = forward;
        this.reverse = reverse;
        this.price = price;
    }

    public int bit() { return 1 << ordinal(); }
    public boolean installed(int flags) { return (flags & bit()) != 0; }

    public boolean available(int flags) {
        return switch (this) {
            case CORNER -> !EXTENDED.installed(flags);
            case EXTENDED -> CORNER.installed(flags);
            case DINING -> !DINING_WALL.installed(flags);
            case DINING_WALL -> DINING.installed(flags);
            default -> true;
        };
    }

    /** HomeRenovations.AnimationType; the bedroom wall uses demolition in both directions. */
    boolean demolishes(int flags) {
        if (this == BEDROOM) return true;
        if (this == CRIB) return !installed(flags);
        return installed(flags);
    }

    public int animationTicks(int flags) { return demolishes(flags) ? 12 : 30; }

    void playAtSite(ServerPlayer buyer, ServerLevel level, FarmInstance farm, CabinRoom cabin, int tier, int flags) {
        var sites = FarmhouseFloorPlan.renovationEffectSites(level, farm, tier, flags, this,cabin);
        boolean destroy = demolishes(flags);
        int bursts = destroy ? 10 : 3;
        int interval = destroy ? 1 : 10;
        for (int i = 0; i < bursts; i++) {
            boolean audible = !destroy || i == 0;
            Runnable pulse = () -> {
                var sound = destroy ? ModSounds.EXPLOSION.get() : ModSounds.AXE.get();
                var eye = com.stardew.craft.shop.RenovationVisit.eye(buyer);
                if (audible && !buyer.hasDisconnected() && buyer.serverLevel() == level) {
                    if (eye == null) buyer.playNotifySound(sound,SoundSource.BLOCKS,1,1);
                    else buyer.connection.send(new net.minecraft.network.protocol.game.ClientboundSoundPacket(
                            destroy ? ModSounds.EXPLOSION : ModSounds.AXE,SoundSource.BLOCKS,eye.x,eye.y,eye.z,1,1,level.random.nextLong()));
                }
                if (sites.isEmpty()) return;
                var random = level.getRandom();
                var center = sites.get(random.nextInt(sites.size()));
                if (!level.hasChunkAt(center)) return;
                if (audible) level.playSound(buyer, center, sound, SoundSource.BLOCKS, 1, 1);
                int samples = destroy ? 5 : 20;
                for (int j = 0; j < samples; j++) {
                    var pos = sites.get(random.nextInt(sites.size()));
                    level.sendParticles(ParticleTypes.POOF, pos.getX() + .5, pos.getY() + .5,
                            pos.getZ() + .5, 2, .25, .2, .25, .025);
                    if (eye != null && !buyer.blockPosition().closerThan(pos,32)) {
                        buyer.connection.send(new net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket(
                                ParticleTypes.POOF,false,pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5,.25f,.2f,.25f,.025f,2));
                        if (destroy) buyer.connection.send(new net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket(
                                ParticleTypes.SMOKE,false,pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5,.18f,.15f,.18f,.018f,1));
                    }
                    if (destroy) level.sendParticles(ParticleTypes.SMOKE, pos.getX() + .5, pos.getY() + .5,
                            pos.getZ() + .5, 1, .18, .15, .18, .018);
                }
            };
            if (i == 0) pulse.run();
            else ServerRealTickTaskScheduler.schedule(level.getServer(), i * interval, pulse);
        }
    }

    public int cost(int flags, int paid) {
        return installed(flags) ? (installed(paid) ? -price : 0) : price;
    }

    public String textKey(int flags) {
        return "stardewcraft.robin.renovation." + (installed(flags) ? reverse : forward);
    }
}
