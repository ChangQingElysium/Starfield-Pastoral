package com.stardew.craft.gingerisland;

import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.mining.GoldenWalnutData;
import com.stardew.craft.sound.ModSounds;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.LevelTickEvent;

@EventBusSubscriber(modid="stardewcraft")
public final class MermaidPuzzle {
    public static final BlockPos REEF = new BlockPos(232,63,1913);
    public static final BlockPos SCORE = new BlockPos(217,60,1900);
    private static final UUID ACTOR = UUID.nameUUIDFromBytes("stardewcraft:IslandSouthEast.mermaid".getBytes(java.nio.charset.StandardCharsets.UTF_8));
    static final String KEY = "Mermaid";
    private MermaidPuzzle() {}

    /** The authored copy keeps its original actor; each instance site gets its own. */
    private static UUID actor(ServerLevel level, BlockPos offset) {
        return level.dimension() != IslandInstanceSlots.DIMENSION ? ACTOR : UUID.nameUUIDFromBytes(("stardewcraft:IslandSouthEast.mermaid:instance:" + offset.asLong())
                .getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    private static Optional<com.stardew.craft.farm.FarmInstance> resortHost(ServerLevel level, BlockPos offset) {
        var farm = level.dimension() == IslandInstanceSlots.DIMENSION
                ? IslandContext.farm(level, IslandParrotWorks.RESORT.perch.offset(offset)) : IslandParrotWorks.RESORT.farm(level);
        return farm.filter(IslandParrotWorks.RESORT::completed);
    }

    @SubscribeEvent public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.getGameTime()%5!=0) return;
        if (level.dimension() == ModDimensions.STARDEW_VALLEY) {
            if (level.isPositionEntityTicking(REEF)) tick(level, BlockPos.ZERO);
        } else if (level.dimension() == IslandInstanceSlots.DIMENSION) {
            var seen = new java.util.HashSet<BlockPos>();
            for (var player : level.players()) {
                var offset = IslandInstanceSlots.translation(level, player.blockPosition());
                if (IslandInstanceSlots.get(level.getServer()).owner(player.blockPosition()).isEmpty() || !seen.add(offset)) continue;
                var reef = REEF.offset(offset);
                if (level.hasChunkAt(reef) && level.isPositionEntityTicking(reef)) tick(level, offset);
            }
        }
    }

    private static void tick(ServerLevel level, BlockPos offset) {
        var reef = REEF.offset(offset);
        var actor = level.getEntity(actor(level, offset)) instanceof IslandMermaid m ? m : null;
        boolean present = level.getNearestPlayer(reef.getX()+.5,reef.getY(),reef.getZ()+.5,72,false)!=null;
        var host = present ? resortHost(level, offset) : Optional.<com.stardew.craft.farm.FarmInstance>empty();
        if (host.isEmpty() || !IslandWeather.forecast(level,host.get().getInstanceId()).rain()) {
            if (actor!=null) actor.discard();
            return;
        }
        var farm = host.get().getInstanceId();
        if (actor==null) {
            actor = ModEntities.ISLAND_MERMAID.get().create(level);
            if (actor==null) return;
            actor.setUUID(actor(level, offset));
            actor.moveTo(reef.getX()+.5,reef.getY(),reef.getZ()+.5,151,0);
            if (!level.addFreshEntity(actor)) return;
        }
        boolean wave = GoldenWalnutData.get(level.getServer(),farm).isCollected(KEY) && level.players().stream()
                .anyMatch(p -> !p.isSpectator() && SoutheastBeachPassage.onSoutheastShore(p.blockPosition().subtract(offset))
                        && p.getX()-offset.getX()>=226 && p.getZ()-offset.getZ()>=1899);
        actor.rest(wave);
    }

    static void play(ServerPlayer player, BlockPos pos, int note, int repeatDelay) {
        var level = player.serverLevel();
        var offset = IslandInstanceSlots.translation(level, pos);
        if (!IslandFluteBlock.beach(level,pos) || !(level.getEntity(actor(level, offset)) instanceof IslandMermaid actor)) return;
        var farm = resortHost(level, offset).map(com.stardew.craft.farm.FarmInstance::getInstanceId);
        if (farm.isEmpty() || !IslandContext.canModify(player,farm.get()) || !IslandWeather.forecast(level,farm.get()).rain()) return;
        if (!actor.note(player, pos, note, repeatDelay)) return;
        level.playSound(null,REEF.offset(offset),ModSounds.YOBA.get(),SoundSource.NEUTRAL,1,1);
        var ledger = GoldenWalnutData.get(player.server,farm.get());
        if (ledger.isCollected(KEY)) return;
        while (ledger.limitedDrops(KEY)<5) {
            BlockPos landing = SCORE.offset(offset).offset(9 + ledger.limitedDrops(KEY) % 3, 0, 2);
            if (!WalnutDebris.tossToShore(level, REEF.offset(offset).north().above(), landing, farm.get())) return;
            ledger.reserveLimitedDrop(KEY,5);
        }
        ledger.markCollectedNut(KEY);
    }
}
