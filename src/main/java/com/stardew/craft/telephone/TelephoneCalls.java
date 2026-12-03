package com.stardew.craft.telephone;

import com.stardew.craft.cutscene.server.EventSeenData;
import com.stardew.craft.cutscene.server.ServerCutsceneTracker;
import com.stardew.craft.farm.FarmInstance;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.network.ObjectDialogueService;
import com.stardew.craft.network.payload.OpenNpcDialogueScreenPayload;
import com.stardew.craft.npc.runtime.NpcFriendshipDataManager;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.secretnote.SecretNoteStoryFlags;
import com.stardew.craft.sound.ModSounds;
import com.stardew.craft.time.StardewSimulationTaskScheduler;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.weather.WeatherManager;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.saveddata.SavedData;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** One incoming line per farm. Each farmer answers and exhausts each original call independently. */
public final class TelephoneCalls extends SavedData {
    private enum Caller {
        VINCENT("vincent", 0), LEWIS("lewis", 0), PIERRE("pierre", 0), FOREIGN("foreign", 1),
        BEAR("bear", 0), HAT_MOUSE("hatmouse", 2), CURSED("cursed", 3), ROBOCALLER("robocaller", 2);

        final String id;
        final int pages;
        Caller(String id, int pages) { this.id = id; this.pages = pages; }
        String received() { return "stardewcraft.phone.received." + id; }

        boolean qualifies(ServerLevel level, UUID who) {
            return switch (this) {
                case BEAR -> EventSeenData.get(level).hasSeen(who, SecretNoteStoryFlags.BEAR_KNOWLEDGE_EVENT);
                case CURSED -> {
                    var data = PlayerDataManager.get().getData(who);
                    yield data != null && data.hasMailFlag("cursed_doll");
                }
                default -> true;
            };
        }

        void speak(ServerPlayer player) {
            String key = "stardewcraft.telephone.incoming." + id;
            if (pages == 0) {
                int points = NpcFriendshipDataManager.get(player.serverLevel()).getPointsForNpc(player.getUUID(), id);
                PacketDistributor.sendToPlayer(player, new OpenNpcDialogueScreenPayload(id, key, points));
            } else {
                List<Component> messages = new ArrayList<>(pages);
                for (int i = 0; i < pages; i++) messages.add(Component.translatable(key + "." + i));
                ObjectDialogueService.show(player, messages);
            }
        }
    }

    private record Line(long checked, long started, Caller call) {}
    private final Map<UUID, Line> lines = new HashMap<>();
    private final Map<UUID, Long> lastRing = new HashMap<>();

    public static TelephoneCalls get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(
                com.stardew.craft.port.PortSavedData.loader(new com.stardew.craft.port.PortSavedData.Factory<>(TelephoneCalls::new, TelephoneCalls::load)), com.stardew.craft.port.PortSavedData.constructor(new com.stardew.craft.port.PortSavedData.Factory<>(TelephoneCalls::new, TelephoneCalls::load)), "stardew_telephone_calls");
    }

    static TelephoneCalls load(CompoundTag tag, HolderLookup.Provider registries) {
        var state = new TelephoneCalls();
        for (var key : tag.getAllKeys()) {
            var entry = tag.getCompound(key);
            int id = entry.getInt("Call");
            Caller call = id >= 0 && id < Caller.values().length ? Caller.values()[id] : null;
            state.lines.put(UUID.fromString(key), new Line(entry.getLong("Checked"), entry.getLong("Started"), call));
        }
        return state;
    }

    @Override public CompoundTag save(CompoundTag tag) { net.minecraft.core.HolderLookup.Provider registries = com.stardew.craft.port.PortRegistries.lookup();
        lines.forEach((farm, line) -> {
            var entry = new CompoundTag();
            entry.putLong("Checked", line.checked);
            entry.putLong("Started", line.started);
            entry.putInt("Call", line.call == null ? -1 : line.call.ordinal());
            tag.put(farm.toString(), entry);
        });
        return tag;
    }

    private Caller current(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        FarmInstance farm = FarmInstanceRegistry.get(player.server).getFarmForPlayer(player.getUUID());
        UUID owner = farm == null ? player.getUUID() : farm.getOwnerUUID();
        UUID group = farm == null ? owner : farm.getInstanceId();
        var clock = StardewTimeManager.get();
        long slot = clock.getAbsoluteDay() * 256L + clock.getCurrentTime() / 10;
        Line line = lines.get(group);
        if (line == null || line.checked != slot) {
            if (line != null && line.call != null && slot > line.started && slot <= line.started + 3) {
                // The third following clock change stops this call without starting another.
                line = new Line(slot, line.started, slot == line.started + 3 ? null : line.call);
            } else {
                Caller call = null;
                var random = RandomSource.create(level.getSeed() ^ group.getMostSignificantBits()
                        ^ group.getLeastSignificantBits() ^ net.minecraft.util.Mth.getSeed((int) slot, 17, 29));
                if (random.nextDouble() < .01) {
                    List<Caller> eligible = new ArrayList<>();
                    for (Caller candidate : Caller.values()) {
                        if (candidate.qualifies(level, owner) || (farm != null && farm.getMembers().stream()
                                .anyMatch(id -> candidate.qualifies(level, id)))) eligible.add(candidate);
                    }
                    call = eligible.get(random.nextInt(eligible.size()));
                }
                line = new Line(slot, slot, call);
            }
            lines.put(group, line);
            setDirty();
        }
        Caller call = line.call;
        if (call == null || !call.qualifies(level, player.getUUID())
                || PlayerDataManager.getPlayerData(player).hasMailFlag(call.received())
                || WeatherManager.isGreenRainAt(level, player.blockPosition())
                || ServerCutsceneTracker.isActive(player.getUUID())) return null;
        return call;
    }

    public boolean ring(ServerPlayer player, long tick) {
        if (current(player) == null) return false;
        Long last = lastRing.get(player.getUUID());
        boolean newPulse = last == null || tick < last || tick - last >= 36;
        if (newPulse) {
            player.playNotifySound(ModSounds.TELEPHONE_RING.get(), SoundSource.BLOCKS, .8F, 1);
            lastRing.put(player.getUUID(), tick);
        }
        long phase = newPulse ? 0 : tick - last;
        return phase < 4 || phase >= 8 && phase < 12;
    }

    public boolean answer(ServerPlayer player) {
        Caller call = current(player);
        if (call == null) return false;
        var data = PlayerDataManager.getPlayerData(player);
        data.addMailFlag(call.received());
        PlayerDataManager.get().savePlayerData(player.getUUID(), data);
        player.playNotifySound(ModSounds.OPENBOX.get(), SoundSource.BLOCKS, 1, 1);
        StardewSimulationTaskScheduler.schedule(player.serverLevel(), 10, () -> {
            if (!player.isRemoved()) call.speak(player);
        });
        return true;
    }
}
