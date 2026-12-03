package com.stardew.craft.specialorder;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;
import net.minecraft.world.level.saveddata.SavedData;

/** Farm order state and personal Qi Gems are saved together with the reward receipts. */
final class QiChallengeData extends SavedData {
    private final Map<UUID, SpecialOrderWorldData> boards = new LinkedHashMap<>();
    private final Map<UUID, Integer> gems = new LinkedHashMap<>();

    static QiChallengeData get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(
                com.stardew.craft.port.PortSavedData.loader(new com.stardew.craft.port.PortSavedData.Factory<>(QiChallengeData::new, QiChallengeData::load)), com.stardew.craft.port.PortSavedData.constructor(new com.stardew.craft.port.PortSavedData.Factory<>(QiChallengeData::new, QiChallengeData::load)), "stardew_qi_challenges");
    }

    SpecialOrderWorldData board(UUID farm) {
        return boards.computeIfAbsent(farm, ignored -> new SpecialOrderWorldData());
    }

    Map<UUID, SpecialOrderWorldData> boards() { return boards; }
    int balance(UUID player) { return gems.getOrDefault(player, 0); }

    void credit(ServerPlayer player, int reward) {
        if (reward <= 0) return;
        int current = balance(player.getUUID());
        recordBalance(player, current, (int) Math.min(Integer.MAX_VALUE, (long) current + reward));
    }

    boolean debit(ServerPlayer player, int amount) {
        int current = balance(player.getUUID());
        if (amount <= 0 || current < amount) return false;
        recordBalance(player, current, current - amount);
        return true;
    }

    private void recordBalance(ServerPlayer player, int before, int after) {
        if (before == after) return;
        gems.put(player.getUUID(), after);
        setDirty();
        PacketDistributor.sendToPlayer(player, new QiGemFeedback(before, after));
    }

    @Override
    public CompoundTag save(CompoundTag tag) { net.minecraft.core.HolderLookup.Provider registries = com.stardew.craft.port.PortRegistries.lookup();
        CompoundTag boardTag = new CompoundTag();
        boards.forEach((id, board) -> boardTag.put(id.toString(), board.save(new CompoundTag())));
        tag.put("Boards", boardTag);
        CompoundTag balanceTag = new CompoundTag();
        gems.forEach((id, amount) -> balanceTag.putInt(id.toString(), amount));
        tag.put("Gems", balanceTag);
        return tag;
    }

    private static QiChallengeData load(CompoundTag tag, HolderLookup.Provider registries) {
        var data = new QiChallengeData();
        CompoundTag boardTag = tag.getCompound("Boards");
        for (String id : boardTag.getAllKeys()) {
            try {
                data.boards.put(UUID.fromString(id), SpecialOrderWorldData.load(boardTag.getCompound(id), registries));
            } catch (IllegalArgumentException ignored) {}
        }
        CompoundTag balanceTag = tag.getCompound("Gems");
        for (String id : balanceTag.getAllKeys()) {
            try {
                data.gems.put(UUID.fromString(id), Math.max(0, balanceTag.getInt(id)));
            } catch (IllegalArgumentException ignored) {}
        }
        return data;
    }
}
