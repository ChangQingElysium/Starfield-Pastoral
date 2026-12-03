package com.stardew.craft.gingerisland;

import com.stardew.craft.api.v1.world.StardewWorldAnchor;
import com.stardew.craft.api.v1.world.StardewWorldAnchors;
import com.stardew.craft.mining.GoldenWalnutData;
import com.stardew.craft.sound.ModSounds;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.LevelTickEvent;

@EventBusSubscriber(modid = "stardewcraft")
public final class StardropPool {
    private static final ResourceLocation ANCHOR = new ResourceLocation("stardewcraft", "stardrop_pool");
    private static final String KEY = "StardropPool";

    public enum Catch { EMPTY, CAUGHT, DROPPED }

    private StardropPool() {}

    private static Optional<BlockPos> center(ServerLevel level, BlockPos at) {
        var dimension = level.dimension() == IslandInstanceSlots.DIMENSION ? com.stardew.craft.core.ModDimensions.STARDEW_VALLEY : level.dimension();
        return StardewWorldAnchors.get(ANCHOR).filter(a -> a.dimension().equals(dimension.location()))
                .map(StardewWorldAnchor::position).map(BlockPos::containing).map(pos -> pos.offset(IslandInstanceSlots.translation(level,at)));
    }

    /** The original tests a 3x3 square. Only the actual water surface can receive a cast. */
    public static boolean containsFloat(ServerLevel level, BlockPos bobber) {
        return center(level,bobber).filter(c -> Math.abs(bobber.getX() - c.getX()) <= 1
                && Math.abs(bobber.getZ() - c.getZ()) <= 1
                && (bobber.getY() == c.getY() || bobber.getY() == c.getY() + 1)
                && level.getFluidState(bobber.atY(c.getY())).is(FluidTags.WATER)).isPresent();
    }

    /** GetFish is resolved when the player takes the bite. A missed bite leaves the reward in place. */
    public static Catch reel(ServerPlayer player, BlockPos bobber) {
        var level = player.serverLevel();
        if (player.isSpectator() || !containsFloat(level, bobber)) return Catch.EMPTY;
        var resort = IslandParrotWorks.RESORT;
        var farm = IslandWeather.host(level,bobber).map(id -> com.stardew.craft.farm.FarmInstanceRegistry.get(player.server).getFarmByInstanceId(id)).filter(resort::completed);
        if (farm.isEmpty()) return Catch.EMPTY;
        var id = farm.get().getInstanceId();
        var ledger = GoldenWalnutData.get(player.server, id);
        if (ledger.isCollected(KEY) || !IslandContext.canModify(player, id)) return Catch.EMPTY;
        var center = center(level,bobber).orElseThrow();
        boolean multiplayer = player.server.isDedicatedServer() || player.server.isPublished() || player.server.getPlayerCount() > 1;
        if (multiplayer) {
            if (!WalnutDebris.tryReward(level, center.south().above(), 1, Optional.of(id))) return Catch.EMPTY;
        } else {
            com.stardew.craft.mining.WalnutFeedback.collect(player, Optional.of(id), 1, false, true);
        }
        ledger.markCollectedNut(KEY);
        splash(level, center, true);
        return multiplayer ? Catch.DROPPED : Catch.CAUGHT;
    }

    @SubscribeEvent
    public static void hint(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.getGameTime() % 10 != 0) return;
        var seen = new java.util.HashSet<BlockPos>();
        for (var player : level.players()) {
            var site = center(level,player.blockPosition());
            if (site.isEmpty()) continue;
            var pos = site.get();
            if (!player.blockPosition().closerThan(pos,18) || !seen.add(pos) || !level.isPositionEntityTicking(pos)
                    || !level.getFluidState(pos).is(FluidTags.WATER) || level.random.nextFloat() >= .14F) continue;
            IslandWeather.host(level,pos).map(id -> com.stardew.craft.farm.FarmInstanceRegistry.get(level.getServer()).getFarmByInstanceId(id))
                    .filter(IslandParrotWorks.RESORT::completed)
                    .filter(farm -> !GoldenWalnutData.get(level.getServer(), farm.getInstanceId()).isCollected(KEY))
                    .ifPresent(farm -> splash(level, pos, false));
        }
    }

    private static void splash(ServerLevel level, BlockPos pos, boolean reward) {
        level.sendParticles(ParticleTypes.SPLASH, pos.getX() + .5, pos.getY() + 1.02, pos.getZ() + .5,
                reward ? 14 : 6, .18, .03, .18, .07);
        level.playSound(null, pos, reward ? ModSounds.DROP_ITEM_IN_WATER.get() : ModSounds.WATER_SLOSH.get(),
                SoundSource.BLOCKS, reward ? 1F : .55F, 1F);
    }
}
