package com.stardew.craft.gingerisland;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.cutscene.server.EventSeenData;
import com.stardew.craft.mining.GoldenWalnutData;
import com.stardew.craft.sound.ModSounds;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.PlayerTickEvent;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

/** Personal sightings in IslandSouth and IslandNorth, on the continuous authored island. */
@EventBusSubscriber(modid = StardewCraft.MODID)
public final class IslandFlameGuide {
    public enum Site {
        BEACH("Saw_Flame_Sprite_South", 175.15, 60, 1883.5, 175.15, 62, 1860.5),
        BEND("Saw_Flame_Sprite_North_South", 175.5, 62, 1857.5, 188.5, 62, 1845.5),
        VOLCANO("Saw_Flame_Sprite_North_North", 174.5, 62, 1811.5, 174.5, 62, 1798.5),
        RIVER("Saw_Flame_Sprite_Volcano", 30.5, 162.2, 38.5, 30.5, 164.2, 31.5);

        final String flag;
        public final Vec3 feet;
        public final Vec3 end;
        Site(String flag, double x, double y, double z, double ex, double ey, double ez) {
            this.flag = flag;
            feet = new Vec3(x, y, z);
            end = new Vec3(ex, ey, ez);
        }
        public int bit() { return 1 << ordinal(); }

        boolean within(Vec3 player, int radius) {
            double dx = player.x - feet.x, dz = player.z - feet.z;
            return Math.abs(player.y - feet.y) < 4 && dx * dx + dz * dz <= radius * radius;
        }
    }

    private static final WeakHashMap<ServerPlayer, Integer> lastWaiting = new WeakHashMap<>();
    private IslandFlameGuide() {}

    @SubscribeEvent public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 2 != 0) return;
        var level = player.serverLevel();
        int waiting = 0, departing = 0;
        // Instance copies compare in authored coordinates; the translation is zero elsewhere.
        var offset = IslandInstanceSlots.translation(level, player.blockPosition());
        var local = player.position().subtract(Vec3.atLowerCornerOf(offset));
        if (!player.isSpectator() && player.isAlive() && (level.dimension().equals(ModDimensions.STARDEW_VALLEY)
                || level.dimension().equals(Level.OVERWORLD) || level.dimension().equals(IslandInstanceSlots.DIMENSION))
                && local.x > 142 && local.x < 211 && local.z > 1778 && local.z < 1916 && local.y > 53 && local.y < 75) {
            var anchor = NorthTurtlePassage.FEET.offset(offset);
            var farm = IslandContext.isBound(level, anchor) ? IslandContext.farmInstance(level, anchor)
                    : WillyDockLanding.recordedOwner(level);
            if (farm.isPresent() && NorthTurtlePassage.open(GoldenWalnutData.get(player.server, farm.get()), level.getGameTime())) {
                var seen = EventSeenData.get(level);
                for (var site : Site.values()) {
                    if (site == Site.RIVER || site.feet.distanceToSqr(local) > 32 * 32 || seen.hasSeen(player.getUUID(), site.flag)) continue;
                    if (site.within(local, 5)) {
                        seen.markSeen(player.getUUID(), site.flag);
                        departing |= site.bit();
                        player.playNotifySound(ModSounds.MAGMA_SPRITE_SPOT.get(), SoundSource.NEUTRAL, .85F, 1F);
                    } else waiting |= site.bit();
                }
            }
        }
        boolean inVolcano = VolcanoPassages.inside(player.blockPosition().subtract(offset),VolcanoPassages.ZERO) && VolcanoPassages.room(level,player.blockPosition());
        var riverPosition = inVolcano ? local.subtract(Vec3.atLowerCornerOf(VolcanoPassages.WORKSHOP_OFFSET)) : player.position();
        if (!player.isSpectator() && player.isAlive() && Site.RIVER.within(riverPosition,24)
                && (inVolcano || VolcanoEntranceBridge.workshop(level))) {
            var seen = EventSeenData.get(level);
            var site = Site.RIVER;
            if (!seen.hasSeen(player.getUUID(), site.flag)) {
                if (site.within(riverPosition, 3)) {
                    seen.markSeen(player.getUUID(), site.flag);
                    departing |= site.bit();
                    player.playNotifySound(ModSounds.MAGMA_SPRITE_SPOT.get(), SoundSource.NEUTRAL, .85F, 1F);
                } else waiting |= site.bit();
            }
        }
        int previous = lastWaiting.getOrDefault(player, 0);
        if (waiting != previous || departing != 0 || (waiting != 0 && player.tickCount % 40 == 0)) {
            PacketDistributor.sendToPlayer(player, new WillyDockNetwork.Flames(waiting, departing));
            if (waiting == 0) lastWaiting.remove(player);
            else lastWaiting.put(player, waiting);
        }
    }
}
