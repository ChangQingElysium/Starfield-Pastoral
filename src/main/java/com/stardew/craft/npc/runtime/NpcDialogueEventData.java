package com.stardew.craft.npc.runtime;

import com.stardew.craft.cutscene.data.EventRegistry;
import com.stardew.craft.npc.data.NpcDialoguePart;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Per-player equivalent of Stardew Valley's {@code activeDialogueEvents},
 * {@code previousActiveDialogueEvents}, and the NPC-specific mail keys used to
 * ensure each NPC reacts to an event only once.
 */
public final class NpcDialogueEventData extends SavedData {
    private static final String DATA_NAME = "stardew_npc_dialogue_events";
    private static final int DEFAULT_DURATION = 4;
    private static final String WEDDING_CONGRATULATIONS = "stardewcraft.marriage.lewis_congratulations";

    private final Map<UUID, PlayerState> players = new LinkedHashMap<>();

    public static NpcDialogueEventData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                com.stardew.craft.port.PortSavedData.loader(new com.stardew.craft.port.PortSavedData.Factory<>(NpcDialogueEventData::new, NpcDialogueEventData::load)), com.stardew.craft.port.PortSavedData.constructor(new com.stardew.craft.port.PortSavedData.Factory<>(NpcDialogueEventData::new, NpcDialogueEventData::load)),
                DATA_NAME
        );
    }

    /** Mirrors Farmer.autoGenerateActiveDialogueEvent. */
    public boolean activate(UUID playerId, String key) {
        return activate(playerId, key, DEFAULT_DURATION);
    }

    public boolean activate(UUID playerId, String key, int duration) {
        if (playerId == null || key == null || key.isBlank()) {
            return false;
        }
        boolean changed = players.computeIfAbsent(playerId, ignored -> new PlayerState())
                .activate(key, duration);
        if (changed) {
            setDirty();
        }
        return changed;
    }

    /** Adds both the semantic event ID and its original numeric/legacy ID. */
    public void activateEventSeen(UUID playerId, String eventId) {
        boolean changed = false;
        for (String equivalentId : EventRegistry.equivalentIds(eventId)) {
            changed |= players.computeIfAbsent(playerId, ignored -> new PlayerState())
                    .activate("eventSeen_" + equivalentId, DEFAULT_DURATION);
        }
        if (changed) {
            setDirty();
        }
    }

    public List<String> activeKeys(UUID playerId, String npcId) {
        PlayerState state = players.get(playerId);
        return state == null ? List.of() : state.activeKeys(npcId);
    }

    public void removeRelationshipTopic(UUID playerId, String topic) {
        PlayerState state = players.get(playerId);
        if (state == null) return;
        state.previous.remove(topic);
        state.active.keySet().removeIf(key -> key.equals(topic) || key.startsWith(topic + "_memory_"));
        // NPC.checkForNewCurrentDialogue keeps each villager's already-heard mail key.
        setDirty();
    }

    public boolean isActive(UUID playerId, String key) {
        PlayerState state = players.get(playerId);
        return state != null && state.active.containsKey(key);
    }

    /** Original events such as DesertMakeover can be started again after the next morning. */
    public boolean startForToday(UUID playerId, String key) {
        PlayerState state = players.computeIfAbsent(playerId, ignored -> new PlayerState());
        if (state.active.putIfAbsent(key, 0) != null) return false;
        setDirty();
        return true;
    }

    public void markConsumed(UUID playerId, String npcId, String key) {
        if (playerId == null || npcId == null || key == null || key.isBlank()) {
            return;
        }
        if (players.computeIfAbsent(playerId, ignored -> new PlayerState())
                .consumed.add(consumedKey(npcId, key))) {
            setDirty();
        }
    }

    public Set<String> answeredDialogueIds(UUID playerId) {
        PlayerState state = players.get(playerId);
        return state == null ? Set.of() : Set.copyOf(state.answeredDialogueIds);
    }

    /** Event.end dialogue replaces this NPC's next conversation for the current day. */
    public void queueDialogue(UUID playerId, String npcId, String text) {
        players.computeIfAbsent(playerId, ignored -> new PlayerState()).queuedDialogue.put(npcId, text);
        setDirty();
    }

    /** Event.end wedding pushes one congratulation onto this viewer's Lewis dialogue stack. */
    public void witnessedWedding(UUID viewer) {
        players.computeIfAbsent(viewer, ignored -> new PlayerState()).weddingsAttendedToday++;
        setDirty();
    }

    public String peekQueuedDialogue(UUID playerId, String npcId) {
        var state = players.get(playerId);
        if (state == null) return "";
        if ("lewis".equals(npcId) && state.weddingsAttendedToday > 0) return WEDDING_CONGRATULATIONS;
        return state.queuedDialogue.getOrDefault(npcId, "");
    }

    boolean hasQueuedDialogue(UUID playerId, String npcId) {
        return !peekQueuedDialogue(playerId, "gift:" + npcId).isBlank()
                || !peekQueuedDialogue(playerId, npcId).isBlank();
    }

    public void clearQueuedDialogue(UUID playerId, String npcId) {
        var state = players.get(playerId);
        if (state != null && state.queuedDialogue.remove(npcId) != null) setDirty();
    }

    /** A proposal or breakup replaces the entire current conversation, including an unfinished gift reply. */
    void replaceCurrentDialogue(UUID player, String npc, String first) {
        clearQueuedDialogue(player, "gift:" + npc);
        if (first == null) clearQueuedDialogue(player, npc);
        else queueDialogue(player, npc, first);
    }

    // NPC.CurrentDialogue pushes a gift reply above any unfinished everyday conversation.
    public void queueGiftDialogue(UUID playerId, String npcId, String text) {
        queueDialogue(playerId, "gift:" + npcId, text);
    }

    public String takeQueuedDialogue(UUID playerId, String npcId) {
        var state = players.get(playerId);
        if (state == null) return "";
        String giftKey = "gift:" + npcId;
        if ("lewis".equals(npcId) && state.weddingsAttendedToday > 0 && !state.queuedDialogue.containsKey(giftKey)) {
            state.weddingsAttendedToday--;
            setDirty();
            return WEDDING_CONGRATULATIONS;
        }
        String key = state.queuedDialogue.containsKey(giftKey) ? giftKey : npcId;
        String text = state.queuedDialogue.remove(key);
        if (text == null) return "";
        var current = NpcDialoguePart.parse(text);
        var next = current == null ? null : current.next();
        if (next != null) state.queuedDialogue.put(key, next.reference());
        setDirty();
        return text;
    }

    public void markDialogueAnswer(UUID playerId, String answerId) {
        if (playerId == null || answerId == null || answerId.isBlank()) {
            return;
        }
        if (players.computeIfAbsent(playerId, ignored -> new PlayerState())
                .answeredDialogueIds.add(answerId)) {
            setDirty();
        }
    }

    /** Mirrors the active/previous event section of Farmer.dayupdate. */
    public void onNewDay() {
        boolean changed = false;
        for (var player : players.entrySet()) {
            changed |= player.getValue().onNewDay(() -> PennyBedroom.hasSpouseBed(player.getKey()));
        }
        if (changed) {
            setDirty();
        }
    }

    static NpcDialogueEventData load(CompoundTag tag, HolderLookup.Provider provider) {
        NpcDialogueEventData data = new NpcDialogueEventData();
        ListTag playerList = tag.getList("Players", Tag.TAG_COMPOUND);
        for (int i = 0; i < playerList.size(); i++) {
            CompoundTag playerTag = playerList.getCompound(i);
            if (playerTag.hasUUID("UUID")) {
                data.players.put(playerTag.getUUID("UUID"), PlayerState.load(playerTag));
            }
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) { net.minecraft.core.HolderLookup.Provider provider = com.stardew.craft.port.PortRegistries.lookup();
        ListTag playerList = new ListTag();
        for (Map.Entry<UUID, PlayerState> entry : players.entrySet()) {
            CompoundTag playerTag = entry.getValue().save();
            playerTag.putUUID("UUID", entry.getKey());
            playerList.add(playerTag);
        }
        tag.put("Players", playerList);
        return tag;
    }

    private static String consumedKey(String npcId, String key) {
        return npcId.trim().toLowerCase(Locale.ROOT) + "\u0000" + key;
    }

    static final class PlayerState {
        private static final Map<Integer, String> MEMORY_SUFFIXES = Map.of(
                1, "_memory_oneday",
                7, "_memory_oneweek",
                14, "_memory_twoweeks",
                28, "_memory_fourweeks",
                56, "_memory_eightweeks",
                104, "_memory_oneyear"
        );

        final LinkedHashMap<String, Integer> active = new LinkedHashMap<>();
        final LinkedHashMap<String, Integer> previous = new LinkedHashMap<>();
        final Set<String> consumed = new LinkedHashSet<>();
        final Set<String> answeredDialogueIds = new LinkedHashSet<>();
        int weddingsAttendedToday;
        final Map<String, String> queuedDialogue = new LinkedHashMap<>();

        boolean activate(String key, int duration) {
            if (active.containsKey(key) || previous.containsKey(key)) {
                return false;
            }
            active.put(key, Math.max(0, duration));
            return true;
        }

        List<String> activeKeys(String npcId) {
            List<String> keys = new ArrayList<>();
            for (String key : active.keySet()) {
                if (!consumed.contains(consumedKey(npcId, key))) {
                    keys.add(key);
                }
            }
            return List.copyOf(keys);
        }

        boolean onNewDay(java.util.function.BooleanSupplier hasSpouseBed) {
            boolean cleared = weddingsAttendedToday > 0 || !queuedDialogue.isEmpty();
            weddingsAttendedToday = 0;
            queuedDialogue.clear();
            if (active.isEmpty() && previous.isEmpty()) {
                return cleared;
            }
            Iterator<Map.Entry<String, Integer>> activeIterator = active.entrySet().iterator();
            while (activeIterator.hasNext()) {
                Map.Entry<String, Integer> entry = activeIterator.next();
                if (!entry.getKey().contains("_memory_")) {
                    previous.putIfAbsent(entry.getKey(), 0);
                }
                int remaining = entry.getValue() - 1;
                if (remaining < 0 && PennyBedroom.TOPIC.equals(entry.getKey()) && !hasSpouseBed.getAsBoolean()) {
                    entry.setValue(0);
                } else if (remaining < 0) {
                    activeIterator.remove();
                } else {
                    entry.setValue(remaining);
                }
            }

            for (Map.Entry<String, Integer> entry : previous.entrySet()) {
                int elapsed = entry.getValue() + 1;
                entry.setValue(elapsed);
                String suffix = MEMORY_SUFFIXES.get(elapsed);
                if (suffix != null) {
                    active.put(entry.getKey() + suffix, DEFAULT_DURATION);
                }
            }
            return true;
        }

        CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            if (weddingsAttendedToday > 0) tag.putInt("WeddingsAttendedToday", weddingsAttendedToday);
            tag.put("Active", saveMap(active));
            tag.put("Previous", saveMap(previous));
            ListTag consumedList = new ListTag();
            for (String key : consumed) {
                CompoundTag entry = new CompoundTag();
                entry.putString("Key", key);
                consumedList.add(entry);
            }
            tag.put("Consumed", consumedList);
            ListTag answeredList = new ListTag();
            for (String answerId : answeredDialogueIds) {
                CompoundTag entry = new CompoundTag();
                entry.putString("Id", answerId);
                answeredList.add(entry);
            }
            tag.put("AnsweredDialogueIds", answeredList);
            CompoundTag queued = new CompoundTag();
            queuedDialogue.forEach(queued::putString);
            tag.put("QueuedDialogue", queued);
            return tag;
        }

        static PlayerState load(CompoundTag tag) {
            PlayerState state = new PlayerState();
            state.weddingsAttendedToday = Math.max(0, tag.getInt("WeddingsAttendedToday"));
            CompoundTag queued = tag.getCompound("QueuedDialogue");
            for (String npc : queued.getAllKeys()) {
                String text = queued.getString(npc);
                if (!npc.isBlank() && !text.isBlank()) state.queuedDialogue.put(npc, text);
            }
            loadMap(tag.getList("Active", Tag.TAG_COMPOUND), state.active);
            loadMap(tag.getList("Previous", Tag.TAG_COMPOUND), state.previous);
            ListTag consumedList = tag.getList("Consumed", Tag.TAG_COMPOUND);
            for (int i = 0; i < consumedList.size(); i++) {
                String key = consumedList.getCompound(i).getString("Key");
                if (!key.isBlank()) {
                    state.consumed.add(key);
                }
            }
            ListTag answeredList = tag.getList("AnsweredDialogueIds", Tag.TAG_COMPOUND);
            for (int i = 0; i < answeredList.size(); i++) {
                String answerId = answeredList.getCompound(i).getString("Id");
                if (!answerId.isBlank()) {
                    state.answeredDialogueIds.add(answerId);
                }
            }
            return state;
        }

        private static ListTag saveMap(LinkedHashMap<String, Integer> map) {
            ListTag list = new ListTag();
            for (Map.Entry<String, Integer> mapEntry : map.entrySet()) {
                CompoundTag entry = new CompoundTag();
                entry.putString("Key", mapEntry.getKey());
                entry.putInt("Days", mapEntry.getValue());
                list.add(entry);
            }
            return list;
        }

        private static void loadMap(ListTag list, LinkedHashMap<String, Integer> target) {
            for (int i = 0; i < list.size(); i++) {
                CompoundTag entry = list.getCompound(i);
                String key = entry.getString("Key");
                if (!key.isBlank()) {
                    target.put(key, entry.getInt("Days"));
                }
            }
        }
    }
}
