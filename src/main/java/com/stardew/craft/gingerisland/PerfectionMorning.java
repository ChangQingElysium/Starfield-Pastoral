package com.stardew.craft.gingerisland;

import com.stardew.craft.network.GlobalHudMessagePayload;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.api.v1.farm.StardewFarmPersistentData;
import com.stardew.craft.block.utility.WizardBuildingKind;
import com.stardew.craft.communitycenter.state.CCStoryFlags;
import com.stardew.craft.farm.FarmInstance;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.mining.GoldenWalnutData;
import com.stardew.craft.network.overnight.OvernightSettlementTracker;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.sound.ModSounds;
import java.util.EnumSet;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundStopSoundPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.entity.player.PlayerEvent;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Game1.UpdateFarmPerfection. The team's achievement survives later changes in friendship or buildings. */
@EventBusSubscriber(modid = "stardewcraft")
public final class PerfectionMorning {
    private static final String PERFECT = "FarmPerfect";
    private static final String MORNING = "EternalMorning";
    private static final String ETERNAL = "Farm_Eternal";
    private static final Map<ServerPlayer, Integer> nextMessage = new WeakHashMap<>();

    public static void settle(ServerLevel level) {
        var server = level.getServer();
        var registry = FarmInstanceRegistry.get(server);
        for (var farm : registry.getAllFarms()) {
            var owner = PlayerDataManager.getPlayerData(farm.getOwnerUUID());
            if (owner.hasMailFlag(ETERNAL)) continue;
            UUID key = registry.getRegistryKey(farm);
            if (key == null) continue;
            var state = state(server, key);
            if (!state.getBoolean(PERFECT)) {
                int waivers = PerfectionTracker.waivers(server, farm);
                if (waivers == 0 && GoldenWalnutData.get(server, farm.getInstanceId()).found() < 130) continue;
                if (!hasReachedPerfection(level, farm, waivers)) continue;
                state.putBoolean(PERFECT, true);
                StardewFarmPersistentData.write(server, key, PerfectionTracker.STATE, state);
            }
            if (!CCStoryFlags.finishedCommunityCenter(owner) && !CCStoryFlags.finishedJojaRoute(owner)) continue;

            var pending = new CompoundTag();
            for (UUID member : farm.getAllFarmers()) {
                pending.putInt(member.toString(), 1);
                var online = server.getPlayerList().getPlayer(member);
                if (online != null) nextMessage.putIfAbsent(online, online.tickCount + 1);
            }
            state.put(MORNING, pending);
            StardewFarmPersistentData.write(server, key, PerfectionTracker.STATE, state);
            owner.addMailFlag(ETERNAL);
        }
    }

    private static boolean hasReachedPerfection(ServerLevel level, FarmInstance farm, int waivers) {
        // Only inspect saved farm chunks when the buildings could change the verdict.
        var maximum = PerfectionProgress.read(level, farm, EnumSet.allOf(WizardBuildingKind.class), null);
        if (!maximum.perfectWith(waivers)) return false;
        var minimum = PerfectionProgress.read(level, farm, EnumSet.noneOf(WizardBuildingKind.class), null);
        if (minimum.perfectWith(waivers)) return true;
        var survey = PerfectionBuildings.survey(level, farm);
        level.getServer().managedBlock(survey::isDone);
        try {
            return PerfectionProgress.read(level, farm, survey.join(), null).perfectWith(waivers);
        } catch (java.util.concurrent.CompletionException ex) {
            StardewCraft.LOGGER.error("Could not survey farm {} for overnight perfection", farm.getInstanceId(), ex);
            return false;
        }
    }

    private static CompoundTag state(MinecraftServer server, UUID key) {
        return StardewFarmPersistentData.read(server, key, PerfectionTracker.STATE)
                .map(v -> v.payload().copy()).orElseGet(CompoundTag::new);
    }

    // The original morning gives each participant personal mail. A member may later
    // own another farm, where a global owner flag would incorrectly unlock perfection.
    private static String personalReceipt(FarmInstance farm) {
        return ETERNAL + ":" + farm.getInstanceId();
    }

    public static boolean receivedAnnouncement(ServerPlayer player) {
        var data = PlayerDataManager.getPlayerData(player);
        if (data.hasMailFlag(ETERNAL)) return true;
        var farm = FarmInstanceRegistry.get(player.server).getFarmForPlayer(player.getUUID());
        return farm != null && data.hasMailFlag(personalReceipt(farm));
    }

    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) nextMessage.put(p, p.tickCount + 20);
    }

    @SubscribeEvent public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var due = nextMessage.get(player);
        if (due == null || player.tickCount < due || OvernightSettlementTracker.peekPendingSettlement(player) != null) return;
        var registry = FarmInstanceRegistry.get(player.server);
        for (var farm : registry.getFarmsForPlayer(player.getUUID())) {
            var key = registry.getRegistryKey(farm);
            if (key == null) continue;
            var data = state(player.server, key);
            var pending = data.getCompound(MORNING);
            String id = player.getStringUUID();
            int step = pending.getInt(id);
            if (step < 1 || step > 3) continue;
            // Also repair an interrupted announcement saved by an older version at step 2 or 3.
            PlayerDataManager.getPlayerData(player).addMailFlag(personalReceipt(farm));
            if (step == 1) {
                player.connection.send(new ClientboundStopSoundPacket(null, SoundSource.MUSIC));
                player.playNotifySound(ModSounds.DISCOVER_MINERAL.get(), SoundSource.PLAYERS, 1, 1);
            } else if (step == 3) {
                player.playNotifySound(ModSounds.THUNDER_SMALL.get(), SoundSource.PLAYERS, 1, 1);
            }
            var message = Component.translatable("ginger.perfection.morning_" + step, farm.getFarmName());
            GlobalHudMessagePayload.sendTo(player, message);
            if (step == 3) pending.remove(id);
            else pending.putInt(id, step + 1);
            if (pending.isEmpty()) data.remove(MORNING);
            StardewFarmPersistentData.write(player.server, key, PerfectionTracker.STATE, data);
            nextMessage.put(player, player.tickCount + (step == 1 ? 80 : step == 2 ? 160 : 1));
            return;
        }
        nextMessage.remove(player);
    }

    private PerfectionMorning() {}
}
