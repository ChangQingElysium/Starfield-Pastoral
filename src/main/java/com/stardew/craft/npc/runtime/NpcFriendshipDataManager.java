package com.stardew.craft.npc.runtime;

import com.stardew.craft.network.payload.RequestNpcFriendshipOverviewPayload;

import com.stardew.craft.farm.FarmInstance;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.farm.FarmhouseUpgrades;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.function.ToIntBiFunction;

/**
 * Per-player NPC friendship and gift state persistence.
 */
public final class NpcFriendshipDataManager extends SavedData {
    private static final String DATA_NAME = "stardew_npc_friendship";

    private final Map<UUID, Map<String, FriendshipState>> playerState = new HashMap<>();

    private final FarmerRelationships farmers = new FarmerRelationships(this::setDirty);

    private final Map<UUID, String> divorceRequests = new HashMap<>();

    String marriedPartnerKey(UUID farmer) {
        var pair = farmers.commitment(farmer);
        if (pair != null && pair.married()) return pair.other(farmer).toString();
        var npc = committedPartner(farmer);
        var state = get(farmer, npc);
        return state != null && state.isMarried() ? npc : null;
    }

    java.util.Set<UUID> publiclyMarriedFarmers() {
        var ids = farmers.marriedFarmers();
        for (var farmer : playerState.entrySet()) {
            if (farmer.getValue().values().stream().anyMatch(state -> state.isMarried() && !state.isRoommate())) {
                ids.add(farmer.getKey());
            }
        }
        return ids;
    }

    public SocialRelationship socialRelationship(UUID viewer, String npc, FriendshipState state) {
        if (state.isMarried()) return state.isRoommate() ? SocialRelationship.HOUSEMATE : SocialRelationship.MARRIED;
        if (state.weddingDay() > 0) return SocialRelationship.ENGAGED;
        if (isMarriedToOther(viewer, npc)) return SocialRelationship.MARRIED_TO_OTHER;
        if (state.isDating() && marriedPartnerKey(viewer) == null) return SocialRelationship.DATING;
        return state.isDivorced() ? SocialRelationship.DIVORCED : SocialRelationship.SINGLE;
    }

    boolean filedForDivorce(UUID farmer) { return divorceRequests.containsKey(farmer); }

    void fileDivorce(UUID farmer, String partner) {
        divorceRequests.put(farmer, partner);
        setDirty();
    }

    boolean cancelDivorce(UUID farmer) {
        if (divorceRequests.remove(farmer) == null) return false;
        setDirty();
        return true;
    }

    void moveInRoommates(ServerLevel level, int today) {
        for (var farmer : playerState.entrySet()) {
            var state = farmer.getValue().get("krobus");
            if (state == null || !state.roommate || state.married || state.weddingDay > today) continue;
            var online = level.getServer().getPlayerList().getPlayer(farmer.getKey());
            if (online == null || !NpcMarriage.allowsWedding(online, today)) continue;
            if (finishWedding(farmer.getKey(), today)) {
                NpcDialogueEventData.get(level.getServer()).activate(farmer.getKey(), "roommates_Krobus");
                var home = com.stardew.craft.farm.SpouseResidence.of(level, "krobus");
                if (home != null && level.hasChunkAt(home.position(9, 1, 8))) home.prepare(level);
                FamilyNight.checkFullHouse(online);
                RequestNpcFriendshipOverviewPayload.sendOverviewTo(online);
            }
        }
    }

    void settleDivorces(ServerLevel level) {
        for (var request : Map.copyOf(divorceRequests).entrySet()) {
            var farmer = request.getKey();
            var partner = request.getValue();
            cancelDivorce(farmer);
            if (!partner.equals(marriedPartnerKey(farmer))) continue;
            var topics = NpcDialogueEventData.get(level.getServer());
            var pair = farmers.commitment(farmer);
            if (pair != null) {
                farmers.divorce(farmer, pair.other(farmer));
            } else {
                var home = com.stardew.craft.farm.SpouseResidence.of(level, partner);
                get(farmer, partner).divorce();
                if (SpousePatioScenery.hasLayout(partner) && home != null && home.cabin() == null)
                    SpousePatioScenery.refresh(level, home.farm());
                topics.replaceCurrentDialogue(farmer, partner, null);
                String name = Character.toUpperCase(partner.charAt(0)) + partner.substring(1);
                topics.removeRelationshipTopic(farmer, "married_" + name);
                if (!partner.equals("krobus")) topics.activate(farmer, "divorced_" + name);
                var playerData = com.stardew.craft.player.PlayerDataManager.getPlayerData(farmer);
                playerData.removeSpecialItem("460");
                var quests = playerData.getQuestManager();
                if (quests.hasQuest("126")) quests.removeQuest("126", level, farmer);
                if (home != null && level.hasChunkAt(home.position(9, 1, 8))) home.prepare(level);
            }
            if (!topics.activate(farmer, "divorced_once")) topics.activate(farmer, "divorced_twice");
            var online = level.getServer().getPlayerList().getPlayer(farmer);
            if (online != null) RequestNpcFriendshipOverviewPayload.sendOverviewTo(online);
            if (pair != null) {
                var other = level.getServer().getPlayerList().getPlayer(pair.other(farmer));
                if (other != null) RequestNpcFriendshipOverviewPayload.sendOverviewTo(other);
                RequestNpcFriendshipOverviewPayload.refreshOpenMenus(level.getServer(), farmer, pair.other(farmer));
            } else {
                RequestNpcFriendshipOverviewPayload.refreshOpenMenus(level.getServer(), farmer);
            }
        }
    }

    public FarmerRelationships farmers() { return farmers; }

    public boolean hasCommitment(UUID player) {
        return committedPartner(player) != null || farmers.commitment(player) != null;
    }

    public static NpcFriendshipDataManager get(net.minecraft.server.level.ServerLevel level) {
        net.minecraft.server.level.ServerLevel persistentLevel = level.getServer().overworld();
        if (persistentLevel == null) {
            persistentLevel = level;
        }
        return persistentLevel.getDataStorage().computeIfAbsent(
            com.stardew.craft.port.PortSavedData.loader(new com.stardew.craft.port.PortSavedData.Factory<>(NpcFriendshipDataManager::new, NpcFriendshipDataManager::load)), com.stardew.craft.port.PortSavedData.constructor(new com.stardew.craft.port.PortSavedData.Factory<>(NpcFriendshipDataManager::new, NpcFriendshipDataManager::load)),
            DATA_NAME
        );
    }

    public FriendshipState getOrCreate(UUID playerId, String npcId) {
        return playerState
            .computeIfAbsent(playerId, k -> new HashMap<>())
            .computeIfAbsent(npcId, k -> new FriendshipState());
    }

    public FriendshipState get(UUID playerId, String npcId) {
        if (playerId == null || npcId == null || npcId.isBlank()) {
            return null;
        }
        Map<String, FriendshipState> npcMap = playerState.get(playerId);
        return npcMap == null ? null : npcMap.get(npcId);
    }

    public String committedPartner(UUID player) {
        return playerState.getOrDefault(player, Map.of()).entrySet().stream()
                .filter(entry -> entry.getValue().weddingDay > 0)
                .map(Map.Entry::getKey).findFirst().orElse(null);
    }

    boolean hasMarriedPartner(UUID player) {
        return playerState.getOrDefault(player, Map.of()).values().stream().anyMatch(FriendshipState::isMarried);
    }

    /** True when a farmer other than {@code player} has already married this NPC (an engagement does not count). */
    public boolean isMarriedToOther(UUID player, String npcId) {
        return playerState.entrySet().stream().filter(entry -> !entry.getKey().equals(player))
                .map(entry -> entry.getValue().get(npcId)).anyMatch(state -> state != null && state.married);
    }

    public UUID spouseOwner(String npcId) {
        for (var entry : playerState.entrySet()) {
            var state = entry.getValue().get(npcId);
            if (state != null && state.isMarried()) return entry.getKey();
        }
        return null;
    }

    public FarmInstance marriageFarm(ServerLevel level, UUID player, String npcId) {
        return marriageFarm(level, player, npcId, null);
    }

    public FarmInstance marriageFarm(ServerLevel level, UUID player, String npcId, boolean bindHome) {
        return marriageFarm(level, player, npcId, null, bindHome);
    }

    FarmInstance marriageFarm(ServerLevel level, UUID player, String npcId, UUID requestedHome) {
        return marriageFarm(level, player, npcId, requestedHome, true);
    }

    private FarmInstance marriageFarm(ServerLevel level, UUID player, String npcId, UUID requestedHome, boolean bindHome) {
        var farms = FarmInstanceRegistry.get(level.getServer());
        var houses = FarmhouseUpgrades.get(level.getServer());
        return resolveMarriageFarm(player, npcId, requestedHome, farms,
                id -> houses.residentTier(level.getServer(),player,farms.getFarmByInstanceId(id)) >= 1, bindHome);
    }

    static List<FarmInstance> eligibleHomes(UUID player, FarmInstanceRegistry farms, Predicate<UUID> upgraded) {
        var retiring = farms.getPendingDebugFarmDeletions();
        return farms.getFarmsForPlayer(player).stream()
                .filter(farm -> !retiring.contains(farm.getInstanceId()) && upgraded.test(farm.getInstanceId()))
                .toList();
    }

    FarmInstance resolveMarriageFarm(UUID player, String npcId, UUID requestedHome,
                                    FarmInstanceRegistry farms, Predicate<UUID> upgraded) {
        return resolveMarriageFarm(player, npcId, requestedHome, farms, upgraded, true);
    }

    private FarmInstance resolveMarriageFarm(UUID player, String npcId, UUID requestedHome,
                                             FarmInstanceRegistry farms, Predicate<UUID> upgraded, boolean bindHome) {
        var state = get(player, npcId);
        if (state == null || state.weddingDay <= 0) return null;
        var bound = farms.getFarmByInstanceId(state.homeFarmId);
        // The farm can outlive an assistant's house. A move preview retains the registered house and its tier.
        if (bound != null && bound.isFarmer(player) && upgraded.test(bound.getInstanceId())
                && !farms.getPendingDebugFarmDeletions().contains(bound.getInstanceId())) return bound;
        // A vanished home has a known identity. Let its resident decide before replacing it.
        if (state.homeFarmId != null && requestedHome == null) return null;
        var candidates = eligibleHomes(player, farms, upgraded);
        FarmInstance home;
        if (requestedHome == null) {
            if (candidates.size() != 1) return null;
            home = candidates.get(0);
        } else {
            home = candidates.stream().filter(farm -> requestedHome.equals(farm.getInstanceId())).findFirst().orElse(null);
            if (home == null) return null;
        }
        if (bindHome) {
            state.homeFarmId = home.getInstanceId();
            setDirty();
        }
        return home;
    }

    public boolean isClaimed(String npcId) {
        return playerState.values().stream().map(entries -> entries.get(npcId))
                .anyMatch(state -> state != null && state.weddingDay > 0);
    }

    // Called on the server thread. Reservation and the player's engagement share one saved record.
    boolean engage(UUID player, String npcId, int day) {
        return engage(player, npcId, day, null);
    }

    boolean engage(UUID player, String npcId, int day, UUID homeFarmId) {
        var state = get(player, npcId);
        if (day < 1 || state == null || state.isDivorced() || state.points() < 2500
                || hasCommitment(player) || isClaimed(npcId)) return false;
        if ("krobus".equals(npcId)) state.roommate = true;
        else state.beginDating();
        state.homeFarmId = homeFarmId;
        state.weddingDay = day;
        setDirty();
        return true;
    }

    public boolean finishWedding(UUID player, int today) {
        String partner = committedPartner(player);
        var state = get(player, partner);
        if (state == null || state.married || state.weddingDay > today) return false;
        state.weddingDay = today;
        state.married = true;
        setDirty();
        return true;
    }

    public int getMaxPointsForNpc(String npcId) {
        if (npcId == null || npcId.isBlank()) {
            return 0;
        }

        int max = 0;
        for (Map<String, FriendshipState> npcMap : playerState.values()) {
            FriendshipState state = npcMap.get(npcId);
            if (state != null && state.points() > max) {
                max = state.points();
            }
        }
        return max;
    }

    public void clearPlayer(UUID playerId) {
        playerState.remove(playerId);
        setDirty();
    }

    int forgetFormerSpouses(UUID farmer) {
        int forgotten = 0;
        for (var entry : playerState.getOrDefault(farmer, Map.of()).entrySet()) {
            if (!entry.getValue().isDivorced()) continue;
            var fresh = new FriendshipState();
            fresh.firstMetDayKey = entry.getValue().firstMetDayKey;
            fresh.wipedGreeting = true;
            entry.setValue(fresh);
            forgotten++;
        }
        if (forgotten > 0) setDirty();
        return forgotten;
    }

    public boolean hasDivorced(UUID farmer) {
        Map<String, FriendshipState> friendships = playerState.get(farmer);
        return friendships != null && friendships.values().stream().anyMatch(FriendshipState::isDivorced);
    }

    public int getPointsForNpc(UUID playerId, String npcId) {
        if (playerId == null || npcId == null || npcId.isBlank()) {
            return 0;
        }
        Map<String, FriendshipState> npcMap = playerState.get(playerId);
        if (npcMap == null) {
            return 0;
        }
        FriendshipState state = npcMap.get(npcId);
        return state == null ? 0 : Math.max(0, state.points());
    }

    /** Includes existing zero-point relationships, which participate in the daily letter draw. */
    List<String> friendshipIds(UUID playerId) {
        Map<String, FriendshipState> entries = playerState.get(playerId);
        return entries == null ? List.of() : List.copyOf(entries.keySet());
    }

    public Map<String, Integer> getPointsForPlayer(UUID playerId) {
        if (playerId == null) {
            return Map.of();
        }
        Map<String, FriendshipState> npcMap = playerState.get(playerId);
        if (npcMap == null || npcMap.isEmpty()) {
            return Map.of();
        }
        Map<String, Integer> result = new HashMap<>();
        for (Map.Entry<String, FriendshipState> entry : npcMap.entrySet()) {
            FriendshipState state = entry.getValue();
            if (state != null && state.points() > 0) {
                result.put(entry.getKey(), Math.max(0, state.points()));
            }
        }
        return Map.copyOf(result);
    }

    boolean settleNewDay(
            int previousDayKey,
            int newWeekKey,
            Predicate<String> knownNpc,
            Predicate<String> datableNpc,
            ToIntBiFunction<String, FriendshipState> maxPoints
    ) {
        boolean changed = false;
        for (Map<String, FriendshipState> npcMap : playerState.values()) {
            for (Map.Entry<String, FriendshipState> entry : npcMap.entrySet()) {
                String npcId = entry.getKey();
                FriendshipState state = entry.getValue();
                boolean known = knownNpc.test(npcId);

                if (state.weddingStarted && state.weddingDay <= previousDayKey) {
                    state.weddingStarted = false;
                    changed = true;
                }
                int beforePoints = state.points();
                if (known) {
                    int delta = NpcFriendshipDailyService.calculateDailyFriendshipDelta(
                            beforePoints,
                            state.lastTalkDayKey() == previousDayKey,
                            datableNpc.test(npcId), state.isDating()
                    );
                    if (state.weddingDay > 0 && state.lastTalkDayKey() != previousDayKey) {
                        delta = beforePoints - 20 < 2500 ? -22 : -20;
                    }
                    if (delta != 0) {
                        state.addPoints(delta, maxPoints.applyAsInt(npcId, state));
                    }
                }

                if (state.lastGiftWeekKey() != newWeekKey) {
                    // Farmer.updateFriendshipGifts: giving both weekly gifts grants
                    // +10 friendship when the next Sunday begins.
                    if (known && state.giftsThisWeek() >= 2) {
                        state.addPoints(10, maxPoints.applyAsInt(npcId, state));
                    }
                    state.normalizeGiftWeek(newWeekKey);
                    changed = true;
                }
                changed |= state.points() != beforePoints;
            }
        }
        if (changed) {
            setDirty();
        }
        return changed;
    }

    public static NpcFriendshipDataManager load(CompoundTag tag, HolderLookup.Provider provider) {
        NpcFriendshipDataManager manager = new NpcFriendshipDataManager();
        int playerCount = tag.getInt("PlayerCount");
        for (int i = 0; i < playerCount; i++) {
            CompoundTag p = tag.getCompound("Player_" + i);
            UUID playerId = p.getUUID("UUID");
            int npcCount = p.getInt("NpcCount");
            Map<String, FriendshipState> npcMap = new HashMap<>();
            for (int n = 0; n < npcCount; n++) {
                CompoundTag nt = p.getCompound("Npc_" + n);
                String npcId = nt.getString("NpcId");
                if (npcId == null || npcId.isBlank()) {
                    continue;
                }
                npcMap.put(npcId, FriendshipState.fromNbt(nt));
            }
            manager.playerState.put(playerId, npcMap);
        }
        var filings = tag.getList("DivorceRequests", net.minecraft.nbt.Tag.TAG_COMPOUND);
        for (var item : filings) {
            var request = (CompoundTag) item;
            if (request.hasUUID("Farmer")) manager.divorceRequests.put(request.getUUID("Farmer"), request.getString("Partner"));
        }
        manager.farmers.load(tag);
        return manager;
    }

    @Override
    @SuppressWarnings("null")
    public @NotNull CompoundTag save(@NotNull CompoundTag tag) { net.minecraft.core.HolderLookup.Provider provider = com.stardew.craft.port.PortRegistries.lookup();
        var filings = new net.minecraft.nbt.ListTag();
        divorceRequests.forEach((farmer, partner) -> {
            var request = new CompoundTag();
            request.putUUID("Farmer", farmer);
            request.putString("Partner", partner);
            filings.add(request);
        });
        tag.put("DivorceRequests", filings);
        farmers.save(tag);
        tag.putInt("PlayerCount", playerState.size());
        int i = 0;
        for (Map.Entry<UUID, Map<String, FriendshipState>> pEntry : playerState.entrySet()) {
            CompoundTag p = new CompoundTag();
            p.putUUID("UUID", pEntry.getKey());
            p.putInt("NpcCount", pEntry.getValue().size());

            int n = 0;
            for (Map.Entry<String, FriendshipState> nEntry : pEntry.getValue().entrySet()) {
                CompoundTag nt = nEntry.getValue().toNbt();
                nt.putString("NpcId", nEntry.getKey());
                p.put("Npc_" + n, nt);
                n++;
            }

            tag.put("Player_" + i, p);
            i++;
        }
        return tag;
    }

    public static final class FriendshipState {
        private int points;
        private boolean dating;
        private int weddingDay;
        private UUID homeFarmId;
        private boolean married;
        private boolean weddingStarted;

        boolean celebratingOn(int day) { return married && weddingStarted && weddingDay == day; }
        void beginCeremony() {
            weddingStarted = true;
            readHomePart(-1, "", 0);
        }
        private boolean roommate;
        private boolean divorced;
        private boolean proposalRejected;
        private boolean wipedGreeting;

        boolean takeWipedGreeting() {
            if (!wipedGreeting) return false;
            wipedGreeting = false;
            return true;
        }

        /** Scheduled while engaged, actual ceremony day once married, zero otherwise. */
        public int weddingDay() { return weddingDay; }
        public boolean isMarried() { return married; }
        public boolean isRoommate() { return roommate; }
        /** Farmer.divorceTonight: the ex-spouse ignores this farmer at festivals (Event.cs "divorced"). */
        public boolean isDivorced() { return divorced; }

        /** Ends the marriage as Stardew's divorce does: points to zero, no longer dating or married. */
        void divorce() {
            divorced = true;
            roommate = false;
            married = false;
            weddingStarted = false;
            dating = false;
            weddingDay = 0;
            homeFarmId = null;
            points = 0;
        }

        /** The Dark Shrine of Memory erases the divorce. */
        void forgetDivorce() {
            divorced = false;
        }

        void rejectProposal(int maxPoints) {
            addPoints(proposalRejected ? -50 : -20, maxPoints);
            proposalRejected = true;
        }

        boolean wasProposalRejected() { return proposalRejected; }

        public boolean isDating() {
            return dating;
        }

        void beginDating() {
            dating = true;
        }

        void endDating() {
            dating = false;
            weddingDay = 0;
            homeFarmId = null;
            points = Math.min(points, 1250);
        }

        private int giftsThisWeek;
        private int lastGiftDayKey = Integer.MIN_VALUE;
        private int lastGiftWeekKey = Integer.MIN_VALUE;
        private int lastTalkDayKey = Integer.MIN_VALUE;
        private int firstMetDayKey = Integer.MAX_VALUE;
        private int dialogueDayKey = Integer.MIN_VALUE;
        private int dialogueInteractionsToday;
        private int sleptOnDay = -1;
        private boolean hadSpouseBed = true;
        private int lastKiss = -1;
        boolean kissed(int day) { return lastKiss == day; }
        void recordKiss(int day) { lastKiss = day; }
        void recordBed(int day, boolean present) { sleptOnDay = day; hadSpouseBed = present; }
        boolean hasBedRecord(int day) { return sleptOnDay == day; }
        boolean sleptInBed() { return hadSpouseBed; }

        int patioDay = -1;
        boolean atPatio;
        boolean patioKitchen;
        int porchDecisionDay = -1;
        int porchLine = -1;
        int alternatePorchLine = -1;
        boolean alternateFeed;
        SpouseChores.Result chore = SpouseChores.Result.NONE;
        boolean filledPetBowls;
        FamilyMorning familyMorning;
        int decorationDay = -1;
        UUID greetedChild;
        boolean hasGreetedChild(UUID child,int day) {
            return child.equals(greetedChild) || homePeriod == day*4 && homePart > 0 && homeGreeting.startsWith("NewChild_");
        }
        private int homePeriod = -1;
        private int homePart;
        private String homeGreeting = "";

        int nextHomePart(int period, String greeting) {
            if (period > homePeriod) return 0;
            return period == homePeriod && homeGreeting.equals(greeting) ? homePart : -1;
        }
        void readHomePart(int period, String greeting, int index) {
            homePeriod = period;
            homeGreeting = greeting;
            homePart = index;
        }

        private int deferredDailyDialogueDay = Integer.MIN_VALUE;

        boolean hasDeferredDailyDialogue(int day) { return deferredDailyDialogueDay == day; }
        void deferDailyDialogue(int day) { deferredDailyDialogueDay = day; }
        void clearDeferredDailyDialogue() { deferredDailyDialogueDay = Integer.MIN_VALUE; }

        public int points() {
            return points;
        }

        public int giftsThisWeek() {
            return giftsThisWeek;
        }

        public int lastGiftDayKey() {
            return lastGiftDayKey;
        }

        public int lastTalkDayKey() {
            return lastTalkDayKey;
        }

        public int firstMetDayKey() {
            return firstMetDayKey;
        }

        public int lastGiftWeekKey() {
            return lastGiftWeekKey;
        }

        public int dialogueDayKey() {
            return dialogueDayKey;
        }

        public int dialogueInteractionsToday() {
            return dialogueInteractionsToday;
        }

        public void setLastTalkDayKey(int key) {
            this.lastTalkDayKey = key;
            if (key >= 0 && this.firstMetDayKey == Integer.MAX_VALUE) {
                this.firstMetDayKey = key;
            }
        }

        public void addPoints(int delta, int maxPoints) {
            this.points = Math.max(0, Math.min(this.points + delta, maxPoints));
        }

        public void normalizeGiftWeek(int weekKey) {
            if (this.lastGiftWeekKey != weekKey) {
                this.giftsThisWeek = 0;
                this.lastGiftWeekKey = weekKey;
            }
        }

        public void applyGiftCounters(int dayKey, int weekKey) {
            normalizeGiftWeek(weekKey);
            this.lastGiftDayKey = dayKey;
            this.giftsThisWeek++;
            if (dayKey >= 0 && this.firstMetDayKey == Integer.MAX_VALUE) {
                this.firstMetDayKey = dayKey;
            }
        }

        public int nextDialogueIndexForDay(int dayKey) {
            if (this.dialogueDayKey != dayKey) {
                this.dialogueDayKey = dayKey;
                this.dialogueInteractionsToday = 0;
            }
            int index = this.dialogueInteractionsToday;
            this.dialogueInteractionsToday++;
            return index;
        }

        public CompoundTag toNbt() {
            CompoundTag tag = new CompoundTag();
            tag.putInt("Points", points);
            tag.putBoolean("Dating", dating);
            if (weddingDay > 0) tag.putInt("WeddingDay", weddingDay);
            if (homeFarmId != null) tag.putUUID("HomeFarm", homeFarmId);
            if (married) tag.putBoolean("Married", true);
            if (married && !roommate) tag.putBoolean("WeddingStarted", weddingStarted);
            if (roommate) tag.putBoolean("Roommate", true);
            if (divorced) tag.putBoolean("Divorced", true);
            if (wipedGreeting) tag.putBoolean("WipedGreeting", true);
            if (proposalRejected) tag.putBoolean("ProposalRejected", true);
            tag.putInt("GiftsThisWeek", giftsThisWeek);
            tag.putInt("LastGiftDayKey", lastGiftDayKey);
            tag.putInt("LastGiftWeekKey", lastGiftWeekKey);
            tag.putInt("LastTalkDayKey", lastTalkDayKey);
            tag.putInt("FirstMetDayKey", firstMetDayKey);
            tag.putInt("DialogueDayKey", dialogueDayKey);
            tag.putInt("DialogueInteractionsToday", dialogueInteractionsToday);
            if (sleptOnDay >= 0) { tag.putInt("SpouseBedDay",sleptOnDay); tag.putBoolean("HadSpouseBed",hadSpouseBed); }
            if (lastKiss >= 0) tag.putInt("SpouseKissDay",lastKiss);
            if (greetedChild != null) tag.putUUID("GreetedChild",greetedChild);
            if (patioDay >= 0) {
                tag.putInt("PatioDay", patioDay);
                tag.putBoolean("AtPatio", atPatio);
                tag.putBoolean("PatioKitchen", patioKitchen);
            }
            if (porchDecisionDay >= 0) {
                tag.putInt("PorchDay",porchDecisionDay);
                tag.putInt("PorchLine",porchLine);
                if (chore != SpouseChores.Result.NONE) tag.putString("PorchChore", chore.name());
                if (chore == SpouseChores.Result.PENDING && alternatePorchLine >= 0) {
                    tag.putInt("AlternatePorchLine", alternatePorchLine);
                    tag.putBoolean("AlternateFeed", alternateFeed);
                }
                if (filledPetBowls) tag.putBoolean("PorchFilledBowls", true);
            }
            if (decorationDay >= 0) tag.putInt("SpouseDecorationDay",decorationDay);
            if (familyMorning != null) tag.put("ExpectingMorning",familyMorning.save());
            if (homePeriod >= 0) {
                tag.putInt("MarriageConversationPeriod",homePeriod);
                tag.putString("MarriageConversation",homeGreeting);
                tag.putInt("MarriageConversationPage",homePart);
            }
            if (deferredDailyDialogueDay != Integer.MIN_VALUE) tag.putInt("DeferredDailyDialogueDay", deferredDailyDialogueDay);
            return tag;
        }

        public static FriendshipState fromNbt(CompoundTag tag) {
            FriendshipState state = new FriendshipState();
            state.points = tag.getInt("Points");
            state.weddingDay = Math.max(0, tag.getInt("WeddingDay"));
            if (tag.hasUUID("HomeFarm")) state.homeFarmId = tag.getUUID("HomeFarm");
            state.married = state.weddingDay > 0 && tag.getBoolean("Married");
            state.roommate = state.weddingDay > 0 && (tag.getBoolean("Roommate") || "krobus".equals(tag.getString("NpcId")));
            // Older versions registered married NPCs at the end of their ceremony.
            state.weddingStarted = state.married && !state.roommate
                    && (!tag.contains("WeddingStarted") || tag.getBoolean("WeddingStarted"));
            state.dating = !state.roommate && (state.weddingDay > 0 || tag.getBoolean("Dating"));
            state.divorced = tag.getBoolean("Divorced");
            state.wipedGreeting = tag.getBoolean("WipedGreeting");
            state.proposalRejected = tag.getBoolean("ProposalRejected");
            state.giftsThisWeek = tag.getInt("GiftsThisWeek");
            state.lastGiftDayKey = tag.contains("LastGiftDayKey") ? tag.getInt("LastGiftDayKey") : Integer.MIN_VALUE;
            state.lastGiftWeekKey = tag.contains("LastGiftWeekKey") ? tag.getInt("LastGiftWeekKey") : Integer.MIN_VALUE;
            state.lastTalkDayKey = tag.contains("LastTalkDayKey") ? tag.getInt("LastTalkDayKey") : Integer.MIN_VALUE;
            if (tag.contains("DeferredDailyDialogueDay")) state.deferredDailyDialogueDay = tag.getInt("DeferredDailyDialogueDay");
            if (tag.contains("SpouseBedDay")) state.recordBed(tag.getInt("SpouseBedDay"),tag.getBoolean("HadSpouseBed"));
            if (tag.contains("SpouseKissDay")) state.recordKiss(tag.getInt("SpouseKissDay"));
            if (tag.hasUUID("GreetedChild")) state.greetedChild = tag.getUUID("GreetedChild");
            if (tag.contains("PatioDay")) {
                state.patioDay = tag.getInt("PatioDay");
                state.atPatio = tag.getBoolean("AtPatio");
                state.patioKitchen = tag.getBoolean("PatioKitchen");
            }
            if (tag.contains("PorchDay") && tag.contains("PorchLine")) {
                state.porchDecisionDay = tag.getInt("PorchDay");
                state.porchLine = tag.getInt("PorchLine");
                state.chore = SpouseChores.Result.read(tag.getString(tag.contains("PorchChore") ? "PorchChore" : "PorchWatering"));
                if (tag.contains("AlternatePorchLine")) state.alternatePorchLine = tag.getInt("AlternatePorchLine");
                state.alternateFeed = tag.getBoolean("AlternateFeed");
                state.filledPetBowls = tag.getBoolean("PorchFilledBowls");
            }
            state.decorationDay = tag.contains("SpouseDecorationDay") ? tag.getInt("SpouseDecorationDay") : -1;
            if (tag.contains("ExpectingMorning")) state.familyMorning = FamilyMorning.load(tag.getCompound("ExpectingMorning"));
            if (tag.contains("MarriageConversationPeriod"))
                state.readHomePart(tag.getInt("MarriageConversationPeriod"), tag.getString("MarriageConversation"),
                        Math.max(0, tag.getInt("MarriageConversationPage")));
            state.firstMetDayKey = tag.contains("FirstMetDayKey") ? tag.getInt("FirstMetDayKey") : Integer.MAX_VALUE;
            state.dialogueDayKey = tag.contains("DialogueDayKey") ? tag.getInt("DialogueDayKey") : Integer.MIN_VALUE;
            state.dialogueInteractionsToday = tag.contains("DialogueInteractionsToday") ? Math.max(0, tag.getInt("DialogueInteractionsToday")) : 0;
            return state;
        }
    }
}
