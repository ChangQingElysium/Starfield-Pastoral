package com.stardew.craft.communitycenter.state;

import com.stardew.craft.port.PortItemStacks;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.api.v1.internal.progress.StardewProgressRegistry;
import com.stardew.craft.api.v1.progress.StardewProgressCauses;
import com.stardew.craft.api.v1.progress.StardewProgressSnapshot;
import com.stardew.craft.communitycenter.data.BundleDefinition;
import com.stardew.craft.api.v1.internal.communitycenter.StardewCommunityCenterVariantRegistry;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.server.ServerLifecycleHooks;

import javax.annotation.Nonnull;
import java.util.*;

/**
 * 社区中心进度，按农场共享（{@link CommunityCenterOwnership}）。
 * <p>
 * 对应原版 {@code NetWorldState.Bundles}（包内各条目）、{@code BundleRewards}（单包未领奖励）
 * 与 {@code CommunityCenter.areasComplete}（区域修复）。三者分开保存，不合并为一个完成标记。
 * 对外接口仍以玩家 UUID 调用，内部换算为农场键。
 * 存储结构: 农场键 → { bundleSlots, bundleRewards, rewardRemainders, areasComplete }
 * <p>
 * v3 起按农场保存；读取 v1/v2 旧档后，第一次访问时把同农场各成员的旧进度合并到农场键下。
 */
public class CommunityCenterSavedData extends SavedData {

    private static final String DATA_NAME = "stardew_community_center";

    // NBT tag names
    private static final String TAG_PLAYERS = "Players";
    private static final String TAG_UUID = "UUID";
    private static final String TAG_BUNDLES = "Bundles";
    private static final String TAG_BUNDLE_ID = "Id";
    private static final String TAG_SLOTS = "Slots";
    private static final String TAG_REWARD_AVAILABLE = "RewardAvailable";
    private static final String TAG_AREAS_COMPLETE = "AreasComplete";
    private static final String TAG_VERSION = "Version";
    private static final String TAG_ADDON_DATA = "AddonData";

    // v2 used player UUIDs, v3 farm owners, v4 stable farm instance IDs.
    private static final int CURRENT_VERSION = 4;
    private int storedVersion = CURRENT_VERSION;
    private boolean cinemaMailImported;
    private boolean ruinsMailImported;
    private boolean townHistoryImported;
    private boolean tourImported;
    private boolean projectsImported;
    private static final String TAG_PENDING_AREAS = "PendingAreaCompletions";

    /** 单个玩家的 CC 进度数据 */
    private static class PlayerProgress {
        final Map<Integer, boolean[]> bundleSlots = new HashMap<>();
        final Map<Integer, Boolean> bundleRewards = new HashMap<>();
        final boolean[] areasComplete = new boolean[7];
        CompoundTag addonData = new CompoundTag();
        CompoundTag rewardRemainders = new CompoundTag();
        long rewardRevision; // In-memory change counter for currently open farm menus.
    }

    private final Map<UUID, PlayerProgress> playerData = new HashMap<>();
    /** 合并后包已集齐、但区域尚未走完成流程的 "农场键/区域"，在成员登录时补走。 */
    private final Set<String> pendingAreaCompletions = new LinkedHashSet<>();

    // ── Static accessor ──

    public static CommunityCenterSavedData get() {
        var server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) throw new IllegalStateException("No server available");

        return get(server.overworld());
    }

    public static CommunityCenterSavedData get(ServerLevel level) {
        CommunityCenterSavedData data = level.getServer().overworld().getDataStorage().computeIfAbsent(
                com.stardew.craft.port.PortSavedData.loader(new com.stardew.craft.port.PortSavedData.Factory<>(CommunityCenterSavedData::new, CommunityCenterSavedData::load)), com.stardew.craft.port.PortSavedData.constructor(new com.stardew.craft.port.PortSavedData.Factory<>(CommunityCenterSavedData::new, CommunityCenterSavedData::load)),
                DATA_NAME
        );
        if (data.storedVersion < CURRENT_VERSION) {
            data.migrateFarmKeys(com.stardew.craft.farm.FarmInstanceRegistry.get(level.getServer()));
        }
        if (!data.cinemaMailImported) {
            data.importCinemaMail();
        }
        if (!data.ruinsMailImported) data.importRuinsMail();
        if (!data.townHistoryImported) {
            FarmTownHistory.importLegacy(data,level);
            data.townHistoryImported=true;
            data.setDirty();
        }
        if (!data.projectsImported) {
            FarmTownHistory.importProjects(data);
            data.projectsImported = true;
            data.setDirty();
        }
        if (!data.tourImported) {
            FarmTownHistory.importTour(data, level);
            data.tourImported = true;
            data.setDirty();
        }
        return data;
    }

    // ── Internal helper ──

    private UUID progressKey(UUID player) {
        return storedVersion < CURRENT_VERSION ? CommunityCenterOwnership.key(player) : CommunityCenterOwnership.progressKey(player);
    }

    private PlayerProgress getProgress(UUID player) {
        return playerData.computeIfAbsent(progressKey(player), k -> new PlayerProgress());
    }

    private PlayerProgress findProgress(UUID player) {
        return playerData.get(progressKey(player));
    }

    // ── Load / Save ──

    public static CommunityCenterSavedData load(CompoundTag tag, HolderLookup.Provider provider) {
        CommunityCenterSavedData data = new CommunityCenterSavedData();

        int version = tag.getInt(TAG_VERSION);

        data.storedVersion = version;
        data.cinemaMailImported = tag.getBoolean("CinemaMailImported");
        data.ruinsMailImported = tag.getBoolean("RuinsMailImported");
        data.projectsImported = tag.getBoolean("ProjectsImported");
        data.tourImported = tag.getBoolean("TourImported");
        data.townHistoryImported = tag.getBoolean("TownHistoryImported");
        for (Tag pending : tag.getList(TAG_PENDING_AREAS, Tag.TAG_STRING)) {
            data.pendingAreaCompletions.add(pending.getAsString());
        }
        if (version >= 2) {
            // v2 按玩家、v3 按农场，条目格式相同
            ListTag playersList = tag.getList(TAG_PLAYERS, Tag.TAG_COMPOUND);
            for (int p = 0; p < playersList.size(); p++) {
                CompoundTag playerTag = playersList.getCompound(p);
                UUID uuid = playerTag.getUUID(TAG_UUID);
                PlayerProgress progress = data.playerData.computeIfAbsent(uuid, k -> new PlayerProgress()); // 存档键原样读入，合并另行处理
                loadProgressFromTag(playerTag, progress);
            }
        } else {
            // Legacy V1 (global) format: 迁移到一个特殊的 "legacy" UUID
            // 第一个进入 CC 的玩家会继承此进度
            UUID legacyUUID = new UUID(0L, 0L);
            PlayerProgress legacy = data.playerData.computeIfAbsent(legacyUUID, k -> new PlayerProgress());
            loadProgressFromTag(tag, legacy);
            StardewCraft.LOGGER.info("[COMMUNITY CENTER] Migrated legacy global data to per-player format (legacy UUID placeholder)");
        }

        int totalBundles = 0;
        for (PlayerProgress pp : data.playerData.values()) totalBundles += pp.bundleSlots.size();
        StardewCraft.LOGGER.info("[COMMUNITY CENTER] Loaded state: {} players, {} total bundle entries",
                data.playerData.size(), totalBundles);
        return data;
    }

    private static void loadProgressFromTag(CompoundTag tag, PlayerProgress progress) {
        progress.rewardRemainders = tag.getCompound("RewardRemainders").copy();
        ListTag bundlesList = tag.getList(TAG_BUNDLES, Tag.TAG_COMPOUND);
        for (int i = 0; i < bundlesList.size(); i++) {
            CompoundTag bundleTag = bundlesList.getCompound(i);
            int bundleId = bundleTag.getInt(TAG_BUNDLE_ID);
            byte[] slotBytes = bundleTag.getByteArray(TAG_SLOTS);
            boolean[] slots = new boolean[slotBytes.length];
            for (int j = 0; j < slotBytes.length; j++) {
                slots[j] = slotBytes[j] != 0;
            }
            progress.bundleSlots.put(bundleId, slots);
            progress.bundleRewards.put(bundleId, bundleTag.getBoolean(TAG_REWARD_AVAILABLE));
        }

        if (tag.contains(TAG_AREAS_COMPLETE)) {
            byte[] areaBytes = tag.getByteArray(TAG_AREAS_COMPLETE);
            for (int i = 0; i < Math.min(areaBytes.length, progress.areasComplete.length); i++) {
                progress.areasComplete[i] = areaBytes[i] != 0;
            }
        }
        if (tag.contains(TAG_ADDON_DATA, Tag.TAG_COMPOUND)) {
            progress.addonData = tag.getCompound(TAG_ADDON_DATA).copy();
        }
    }

    @Override
    public @Nonnull CompoundTag save(@Nonnull CompoundTag tag) { net.minecraft.core.HolderLookup.Provider provider = com.stardew.craft.port.PortRegistries.lookup();
        tag.putInt(TAG_VERSION, storedVersion);
        tag.putBoolean("CinemaMailImported", cinemaMailImported);
        tag.putBoolean("RuinsMailImported", ruinsMailImported);
        tag.putBoolean("ProjectsImported", projectsImported);
        tag.putBoolean("TourImported", tourImported);
        tag.putBoolean("TownHistoryImported", townHistoryImported);

        ListTag playersList = new ListTag();
        for (Map.Entry<UUID, PlayerProgress> entry : playerData.entrySet()) {
            CompoundTag playerTag = new CompoundTag();
            playerTag.putUUID(TAG_UUID, entry.getKey());
            saveProgressToTag(playerTag, entry.getValue());
            playersList.add(playerTag);
        }
        tag.put(TAG_PLAYERS, playersList);
        if (!pendingAreaCompletions.isEmpty()) {
            ListTag pending = new ListTag();
            for (String entry : pendingAreaCompletions) pending.add(net.minecraft.nbt.StringTag.valueOf(entry));
            tag.put(TAG_PENDING_AREAS, pending);
        }

        return tag;
    }

    private void saveProgressToTag(CompoundTag tag, PlayerProgress progress) {
        tag.put("RewardRemainders", progress.rewardRemainders.copy());
        ListTag bundlesList = new ListTag();
        for (Map.Entry<Integer, boolean[]> entry : progress.bundleSlots.entrySet()) {
            CompoundTag bundleTag = new CompoundTag();
            bundleTag.putInt(TAG_BUNDLE_ID, entry.getKey());

            boolean[] slots = entry.getValue();
            byte[] slotBytes = new byte[slots.length];
            for (int i = 0; i < slots.length; i++) {
                slotBytes[i] = (byte) (slots[i] ? 1 : 0);
            }
            bundleTag.putByteArray(TAG_SLOTS, slotBytes);
            bundleTag.putBoolean(TAG_REWARD_AVAILABLE,
                    progress.bundleRewards.getOrDefault(entry.getKey(), false));

            bundlesList.add(bundleTag);
        }
        tag.put(TAG_BUNDLES, bundlesList);

        byte[] areaBytes = new byte[progress.areasComplete.length];
        for (int i = 0; i < progress.areasComplete.length; i++) {
            areaBytes[i] = (byte) (progress.areasComplete[i] ? 1 : 0);
        }
        tag.putByteArray(TAG_AREAS_COMPLETE, areaBytes);
        if (!progress.addonData.isEmpty()) {
            tag.put(TAG_ADDON_DATA, progress.addonData.copy());
        }
    }

    // ── Bundle Slot Operations (all take UUID) ──

    /** Get or initialize the slot array for a bundle. */
    public boolean[] getSlots(UUID player, int bundleId) {
        return getProgress(player).bundleSlots.computeIfAbsent(bundleId, id -> {
            BundleDefinition def =
                    StardewCommunityCenterVariantRegistry.bundle(player, id);
            int size = (def != null) ? def.totalSlots() : 0;
            return new boolean[size];
        });
    }

    /** Mark a specific ingredient slot as completed. Returns true if state changed. */
    public boolean markSlotComplete(UUID player, int bundleId, int slotIndex) {
        boolean[] slots = getSlots(player, bundleId);
        if (slotIndex < 0 || slotIndex >= slots.length) return false;
        if (slots[slotIndex]) return false;

        var online = onlinePlayer(player);
        StardewProgressSnapshot before = online == null
                ? null : StardewProgressRegistry
                        .communityCenterBundleSnapshot(online, bundleId);
        slots[slotIndex] = true;
        setDirty();
        dispatchBundleChange(
                online, bundleId, before,
                StardewProgressCauses.BUNDLE_DEPOSIT);
        return true;
    }

    /** Check if a specific slot is complete. */
    public boolean isSlotComplete(UUID player, int bundleId, int slotIndex) {
        boolean[] slots = getProgress(player).bundleSlots.get(bundleId);
        if (slots == null || slotIndex < 0 || slotIndex >= slots.length) return false;
        return slots[slotIndex];
    }

    /** Count how many slots are filled for a bundle. */
    public int countFilledSlots(UUID player, int bundleId) {
        boolean[] slots = getProgress(player).bundleSlots.get(bundleId);
        if (slots == null) return 0;
        int count = 0;
        for (boolean s : slots) {
            if (s) count++;
        }
        return count;
    }

    /**
     * Check if a bundle is complete (filled slots >= requiredCount).
     */
    public boolean isBundleComplete(UUID player, int bundleId) {
        BundleDefinition def =
                StardewCommunityCenterVariantRegistry.bundle(player, bundleId);
        if (def == null) return false;
        return countFilledSlots(player, bundleId) >= def.requiredCount();
    }

    /** Mark all slots of a bundle as complete. */
    public void markBundleAllSlotsComplete(UUID player, int bundleId) {
        boolean[] slots = getSlots(player, bundleId);
        boolean changed = false;
        var online = onlinePlayer(player);
        StardewProgressSnapshot before = online == null
                ? null : StardewProgressRegistry
                        .communityCenterBundleSnapshot(online, bundleId);
        for (int i = 0; i < slots.length; i++) {
            if (!slots[i]) {
                slots[i] = true;
                changed = true;
            }
        }
        if (changed) {
            setDirty();
            dispatchBundleChange(
                    online, bundleId, before,
                    StardewProgressCauses.BUNDLE_DEPOSIT);
        }
    }

    // ── Bundle Reward Operations ──

    /** Snapshot the actual reward, including addon components, so partial claims survive closing/restart. */
    public net.minecraft.world.item.ItemStack remainingReward(UUID player, int bundleId, HolderLookup.Provider provider) {
        return PortItemStacks.parseOptional(provider,
                getProgress(player).rewardRemainders.getCompound(Integer.toString(bundleId)));
    }

    public long rewardRevision(UUID player) {
        PlayerProgress progress = findProgress(player);
        return progress == null ? 0 : progress.rewardRevision;
    }

    public boolean hasRewardSnapshot(UUID player, int bundleId) {
        return getProgress(player).rewardRemainders.contains(Integer.toString(bundleId), Tag.TAG_COMPOUND);
    }

    public void storeRewardRemainder(UUID player, int bundleId, net.minecraft.world.item.ItemStack stack, HolderLookup.Provider provider) {
        if (!isRewardAvailable(player, bundleId)) return;
        if (stack.isEmpty()) { setRewardAvailable(player, bundleId, false); return; }
        PlayerProgress progress = getProgress(player);
        progress.rewardRemainders.put(Integer.toString(bundleId), com.stardew.craft.port.PortItemStacks.save(stack, provider));
        progress.rewardRevision++;
        setDirty();
    }

    public boolean isRewardAvailable(UUID player, int bundleId) {
        return getProgress(player).bundleRewards.getOrDefault(bundleId, false);
    }

    public void setRewardAvailable(UUID player, int bundleId, boolean available) {
        boolean previous = getProgress(player).bundleRewards
                .getOrDefault(bundleId, false);
        if (previous == available) {
            return;
        }
        var online = onlinePlayer(player);
        StardewProgressSnapshot before = online == null
                ? null : StardewProgressRegistry
                        .communityCenterBundleSnapshot(online, bundleId);
        getProgress(player).rewardRevision++;
        getProgress(player).bundleRewards.put(bundleId, available);
        getProgress(player).rewardRemainders.remove(Integer.toString(bundleId));
        setDirty();
        dispatchBundleChange(
                online, bundleId, before,
                available
                        ? StardewProgressCauses.BUNDLE_DEPOSIT
                        : StardewProgressCauses.REWARD_CLAIM);
    }

    // ── Area Operations ──

    public boolean isAreaComplete(UUID player, int areaId) {
        PlayerProgress p = findProgress(player);
        if (p == null || areaId < 0 || areaId >= p.areasComplete.length) return false;
        return p.areasComplete[areaId];
    }

    /** Mark an area as complete. Returns true if state changed. */
    public boolean markAreaComplete(UUID player, int areaId) {
        PlayerProgress p = getProgress(player);
        if (areaId < 0 || areaId >= p.areasComplete.length) return false;
        if (p.areasComplete[areaId]) return false;
        var online = onlinePlayer(player);
        StardewProgressSnapshot before = online == null
                ? null : StardewProgressRegistry
                        .communityCenterAreaSnapshot(online, areaId);
        p.areasComplete[areaId] = true;
        p.rewardRevision++;
        setDirty();
        if (online != null && before != null) {
            StardewProgressSnapshot after = StardewProgressRegistry
                    .communityCenterAreaSnapshot(online, areaId);
            if (after != null) {
                StardewProgressRegistry.dispatchChanges(
                        online, before, after,
                        StardewProgressCauses.BUNDLE_DEPOSIT);
            }
        }
        return true;
    }

    /**
     * Check if all 6 main areas (0-5) are complete for a player.
     */
    public boolean areAllAreasComplete(UUID player) {
        PlayerProgress p = findProgress(player);
        if (p == null) return false;
        for (int i = 0; i <= 5; i++) {
            if (!p.areasComplete[i]) return false;
        }
        return true;
    }

    /** Count total completed bundles across all areas for a player. */
    public int numberOfCompleteBundles(UUID player) {
        PlayerProgress p = findProgress(player);
        if (p == null) return 0;
        int count = 0;
        for (int bundleId : p.bundleSlots.keySet()) {
            if (isBundleComplete(player, bundleId)) count++;
        }
        return count;
    }

    // ── Bulk Operations (for debug commands) ──

    /** Reset all progress for a player. */
    public void resetAll(UUID player) {
        PlayerProgress p = getProgress(player);
        p.rewardRevision++;
        p.bundleSlots.clear();
        p.bundleRewards.clear();
        p.rewardRemainders = new CompoundTag();
        p.addonData.remove(RoomRestoration.KEY);
        Arrays.fill(p.areasComplete, false);
        setDirty();
    }

    /** Complete everything for a player (debug). */
    public void completeAll(UUID player) {
        PlayerProgress p = getProgress(player);
        p.rewardRevision++;
        for (BundleDefinition def
                : StardewCommunityCenterVariantRegistry.all(player)) {
            boolean[] slots = getSlots(player, def.bundleId());
            Arrays.fill(slots, true);
            p.bundleRewards.put(def.bundleId(), false); // reward already claimed
            p.rewardRemainders.remove(Integer.toString(def.bundleId()));
        }
        for (int i = 0; i <= 5; i++) {
            p.areasComplete[i] = true;
        }
        setDirty();
    }

    /** Get an unmodifiable view of all bundle slot data for a player (for syncing). */
    public Map<Integer, boolean[]> getBundleSlotsView(UUID player) {
        PlayerProgress p = findProgress(player);
        if (p == null) return Collections.emptyMap();
        return Collections.unmodifiableMap(p.bundleSlots);
    }

    /** Farm owner and solo farmer keys for callers of the player-based API. */
    public Set<UUID> getAllPlayers() {
        var registry = com.stardew.craft.farm.FarmInstanceRegistry.get();
        Set<UUID> players = new HashSet<>(playerData.keySet());
        if (storedVersion >= CURRENT_VERSION) {
            for (var farm : registry.getAllFarms()) {
                if (players.remove(farm.getInstanceId())) players.add(farm.getOwnerUUID());
            }
        }
        return Collections.unmodifiableSet(players);
    }

    public CompoundTag getAddonData(UUID player) {
        PlayerProgress progress = findProgress(player);
        return progress == null
                ? new CompoundTag()
                : progress.addonData.copy();
    }

    public CompoundTag getAddonData(UUID player, String id) {
        return getFarmAddonData(progressKey(player), id);
    }

    CompoundTag getFarmAddonData(UUID progressKey, String id) {
        PlayerProgress progress = playerData.get(progressKey);
        if (progress == null || !progress.addonData.contains(id, Tag.TAG_COMPOUND)) {
            return null;
        }
        return progress.addonData.getCompound(id).copy();
    }

    public void putAddonData(UUID player, String id, CompoundTag value) {
        getProgress(player).addonData.put(id, value.copy());
        setDirty();
    }

    public boolean removeAddonData(UUID player, String id) {
        PlayerProgress progress = findProgress(player);
        if (progress == null || !progress.addonData.contains(id)) {
            return false;
        }
        progress.addonData.remove(id);
        setDirty();
        return true;
    }

    // ── 旧档迁移 ──

    private void importRuinsMail() {
        int today = com.stardew.craft.time.StardewTimeManager.get().getAbsoluteDay();
        for (var entry : com.stardew.craft.player.PlayerDataManager.get().getAllPlayerData().entrySet()) {
            var mail = entry.getValue();
            Integer queued = mail.queuedMailFlagDay(CCStoryFlags.ABANDONED_OPEN);
            if (mail.hasMailFlag(CCStoryFlags.ABANDONED_OPEN)) {
                CCStoryFlags.recordRuinsOpening(this, entry.getKey(), today);
            } else if (queued != null) {
                CCStoryFlags.recordRuinsOpening(this, entry.getKey(), queued + 1);
            }
        }
        ruinsMailImported = true;
        setDirty();
    }

    public void importCinemaMail() {
        if (cinemaMailImported) return;
        FarmCinema.importLegacy(this, playerData.keySet());
        cinemaMailImported = true;
        setDirty();
    }

    void importCinemaRecord(UUID storedKey, CompoundTag mail) {
        PlayerProgress progress = playerData.get(storedKey);
        CompoundTag record = progress == null ? new CompoundTag() : progress.addonData.getCompound(CCStoryFlags.CINEMA_RECORD);
        if (record.getInt("BuildDay") < 1) {
            if (!mail.contains("BuildDay")) return;
            record.putInt("BuildDay", mail.getInt("BuildDay"));
        }
        if (!record.contains("Joja")) {
            record.putBoolean("Joja", !record.hasUUID("Donor") && (!mail.contains("BuildDay") || mail.getBoolean("Joja")));
        }
        playerData.computeIfAbsent(storedKey, ignored -> new PlayerProgress()).addonData.put(CCStoryFlags.CINEMA_RECORD, record);
    }

    public void migrateFarmKeys(com.stardew.craft.farm.FarmInstanceRegistry registry) {
        if (storedVersion >= CURRENT_VERSION) return;
        boolean personalRecords = storedVersion < 3;
        if (personalRecords) mergeFarmMembers(registry);
        for (var farm : registry.getAllFarms()) {
            moveProgress(registry.getRegistryKey(farm), farm.getInstanceId());
        }
        storedVersion = CURRENT_VERSION;
        setDirty();
        if (personalRecords) CommunityCenterMigration.migrateRouteFlags(this);
    }

    /** A pre-farm donation must retain its original meaning when personal progress moves to a farm. */
    public boolean prepareNewFarmDraw(UUID player) {
        PlayerProgress previous = playerData.get(player);
        if (previous == null) return true;
        for (boolean complete : previous.areasComplete) if (complete) return false;
        if (previous.bundleRewards.containsValue(true) || !previous.rewardRemainders.isEmpty()) return false;
        for (boolean[] slots : previous.bundleSlots.values()) {
            for (boolean donated : slots) if (donated) return false;
        }
        // A previously opened, untouched note may have allocated arrays of the old lengths.
        previous.bundleSlots.clear();
        setDirty();
        return true;
    }

    /** Also used when a solo farmer creates their first farm. */
    public void moveProgress(UUID previous, UUID next) {
        if (previous == null || previous.equals(next)) return;
        PlayerProgress source = playerData.remove(previous);
        if (source != null) {
            PlayerProgress existing = playerData.putIfAbsent(next, source);
            if (existing != null) mergeInto(existing, source);
            setDirty();
        }
        for (int area = 0; area < 6; area++) {
            if (pendingAreaCompletions.remove(previous + "/" + area)) {
                pendingAreaCompletions.add(next + "/" + area);
                setDirty();
            }
        }
    }

    /**
     * 把同一农场各成员的旧个人进度并入农场键。条目取并集：任一成员捐过的条目算已捐，
     * 任一成员未领的奖励保留可领。成员原条目保留不删，供其日后离开农场时回退。
     */
    public void mergeFarmMembers(com.stardew.craft.farm.FarmInstanceRegistry registry) {
        int merged = 0;
        for (var farm : registry.getAllFarms()) {
            UUID key = registry.getRegistryKey(farm);
            if (key == null) continue;
            PlayerProgress target = null;
            for (UUID farmer : farm.getAllFarmers()) {
                if (farmer.equals(key)) continue;
                PlayerProgress source = playerData.get(farmer);
                if (source == null) continue;
                if (target == null) target = playerData.computeIfAbsent(key, k -> new PlayerProgress());
                mergeInto(target, source);
                merged++;
            }
            if (target == null) continue;
            for (int area = 0; area <= 5; area++) {
                if (!target.areasComplete[area] && allBundlesComplete(key, area)) {
                    pendingAreaCompletions.add(key + "/" + area);
                }
            }
        }
        setDirty();
        StardewCraft.LOGGER.info("[COMMUNITY CENTER] Merged {} member progress entries into farm-shared progress", merged);
    }

    private static void mergeInto(PlayerProgress target, PlayerProgress source) {
        source.bundleSlots.forEach((bundleId, slots) -> target.bundleSlots.merge(bundleId, slots.clone(), (a, b) -> {
            boolean[] out = Arrays.copyOf(a, Math.max(a.length, b.length));
            for (int i = 0; i < b.length; i++) out[i] |= b[i];
            return out;
        }));
        source.bundleRewards.forEach((bundleId, available) -> {
            if (!available) return;
            target.bundleRewards.put(bundleId, true);
            String id = Integer.toString(bundleId);
            if (!target.rewardRemainders.contains(id) && source.rewardRemainders.contains(id)) {
                target.rewardRemainders.put(id, source.rewardRemainders.getCompound(id).copy());
            }
        });
        for (int i = 0; i < target.areasComplete.length; i++) target.areasComplete[i] |= source.areasComplete[i];
        for (String id : source.addonData.getAllKeys()) {
            if (!target.addonData.contains(id)) target.addonData.put(id, source.addonData.get(id).copy());
        }
    }

    private boolean allBundlesComplete(UUID key, int area) {
        var bundles = StardewCommunityCenterVariantRegistry.area(key, area);
        if (bundles.isEmpty()) return false;
        for (BundleDefinition def : bundles) if (!isBundleComplete(key, def.bundleId())) return false;
        return true;
    }

    /** 取出并清除该农场待补走完成流程的区域。 */
    public List<Integer> takePendingAreaCompletions(UUID player) {
        String prefix = progressKey(player) + "/";
        List<Integer> areas = new ArrayList<>();
        for (var it = pendingAreaCompletions.iterator(); it.hasNext(); ) {
            String entry = it.next();
            if (entry.startsWith(prefix)) {
                areas.add(Integer.parseInt(entry.substring(prefix.length())));
                it.remove();
            }
        }
        if (!areas.isEmpty()) setDirty();
        return areas;
    }

    private static net.minecraft.server.level.ServerPlayer onlinePlayer(
            UUID playerId
    ) {
        var server = ServerLifecycleHooks.getCurrentServer();
        return server == null
                ? null : server.getPlayerList().getPlayer(playerId);
    }

    private static void dispatchBundleChange(
            net.minecraft.server.level.ServerPlayer player,
            int bundleId,
            StardewProgressSnapshot before,
            net.minecraft.resources.ResourceLocation cause
    ) {
        if (player == null || before == null) {
            return;
        }
        StardewProgressSnapshot after = StardewProgressRegistry
                .communityCenterBundleSnapshot(player, bundleId);
        if (after != null) {
            StardewProgressRegistry.dispatchChanges(
                    player, before, after, cause);
        }
    }
}
