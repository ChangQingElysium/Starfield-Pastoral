package com.stardew.craft.forest;

import com.stardew.craft.port.PortEntities;
import com.stardew.craft.api.v1.farm.StardewFarmPersistentData;
import com.stardew.craft.communitycenter.state.FarmTownHistory;
import com.stardew.craft.building.runtime.BuildingPurchasePlan;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.quest.QuestManager;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.util.StardewDeterministicRandom;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.entity.player.PlayerEvent;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/** Forest's giant stump. The shared town build stays in place; each farm owns its repair and request history. */
@EventBusSubscriber(modid = "stardewcraft")
public final class RaccoonStump {
    public static final BlockPos WEST = new BlockPos(-127, 64, 12);
    public static final BlockPos EAST = WEST.east();
    static final StardewFarmPersistentData.Key FAMILY = StardewFarmPersistentData.register(
            new ResourceLocation("stardewcraft:raccoon_family"), 1);
    private static final Map<ServerPlayer, Offer> OFFERS = new WeakHashMap<>();
    private record Offer(UUID id, UUID instance, BlockPos post) {}

    private RaccoonStump() {}

    static CompoundTag family(MinecraftServer server, UUID farm) {
        return StardewFarmPersistentData.read(server, farm, FAMILY)
                .map(snapshot -> snapshot.payload().copy()).orElseGet(CompoundTag::new);
    }

    static boolean treeFalls(long seed, int day) {
        if (day <= 1 || day == 31) return false;
        var random = StardewDeterministicRandom.create(day, seed / 2, 0);
        for (int i = 0; i < 10; i++) random.nextDouble();
        return random.nextDouble() < 0.1;
    }

    public static void onNewDay(ServerLevel valley, int day) {
        for (var farm : FarmInstanceRegistry.get(valley.getServer()).getAllFarms())
            settleNight(valley, farm, day);
    }

    /** A previously fallen tree only occupies its original night, including on a retry. */
    public static boolean settleNight(ServerLevel valley, com.stardew.craft.farm.FarmInstance farm, int day) {
        var server = valley.getServer();
        var farms = FarmInstanceRegistry.get(server);
        var key = farms.getRegistryKey(farm);
        if (key == null) return false;
        var tag = family(server, key);
        if (tag.contains("FallenDay")) return tag.getInt("FallenDay") == day;
        if (!treeFalls(server.overworld().getSeed(), day) || !FarmTownHistory.pantryEffective(valley, farm, day)) return false;
        tag.putInt("FallenDay", day);
        StardewFarmPersistentData.write(server, key, FAMILY, tag);
        for (var player : server.getPlayerList().getPlayers()) {
            if (key.equals(farms.getOwnerForPlayer(player.getUUID()))) {
                RaccoonStumpView.refreshFarm(player);
            }
        }
        return true;
    }

    public static boolean fellOn(MinecraftServer server, UUID farm, int day) {
        var tag = family(server, farm);
        return tag.contains("FallenDay") && tag.getInt("FallenDay") == day;
    }

    private static List<BuildingPurchasePlan.Material> repairCost() {
        return List.of(new BuildingPurchasePlan.Material(ModItems.WOOD_HARD.get(), 100));
    }

    static boolean reachable(ServerPlayer player, BlockPos pos) {
        return player.level().dimension() == ModDimensions.STARDEW_VALLEY && (WEST.equals(pos) || EAST.equals(pos))
                && player.isAlive() && !player.isSpectator() && PortEntities.canInteractWithBlock(player, pos, 0)
                && player.level().getBlockState(pos).is(Blocks.SPRUCE_WOOD);
    }

    public static boolean interact(ServerPlayer player, BlockPos pos) {
        if (!reachable(player, pos)) return false;
        var key = FarmInstanceRegistry.get(player.server).getOwnerForPlayer(player.getUUID());
        if (key == null) return false;
        var tag = family(player.server, key);
        if (!tag.contains("FallenDay")) return false;
        if (tag.contains("RepairDay")) {
            if (StardewTimeManager.get().getAbsoluteDay() == tag.getInt("RepairDay"))
                player.displayClientMessage(Component.translatable("stardewcraft.raccoon.repaired"), false);
            else return false;
        } else if (!BuildingPurchasePlan.hasMaterials(player.getInventory(), repairCost())) {
            RaccoonMenu.say(player, "hint");
            var data = PlayerDataManager.getPlayerData(player);
            if (!data.hasMailFlag(CHECKED)) {
                QuestManager.of(player).acceptQuest("134", player);
                data.addMailFlag(CHECKED);
                com.stardew.craft.player.PlayerDataEventHandler.syncPlayerData(player, data);
            }
        } else {
            var offer = new Offer(UUID.randomUUID(), FarmInstanceRegistry.get(player.server).getFarm(key).getInstanceId(), pos.immutable());
            OFFERS.put(player, offer);
            PacketDistributor.sendToPlayer(player, new RaccoonStumpConfirmation.Open(offer.id()));
        }
        return true;
    }

    static void answer(ServerPlayer player, UUID id, boolean accept) {
        var offer = OFFERS.get(player);
        if (offer == null || !offer.id().equals(id)) return;
        OFFERS.remove(player);
        if (!accept || !reachable(player, offer.post())) return;
        var farms = FarmInstanceRegistry.get(player.server);
        var farm = farms.getFarmForPlayer(player.getUUID());
        if (farm == null || !offer.instance().equals(farm.getInstanceId())) return;
        var key = farms.getRegistryKey(farm);
        var tag = family(player.server, key);
        if (!tag.contains("FallenDay") || tag.contains("RepairDay")) return;
        var payment = BuildingPurchasePlan.prepare(player.getInventory(), net.minecraft.world.item.ItemStack.EMPTY, repairCost());
        if (payment == null) return;
        payment.apply(player.getInventory());
        tag.putInt("RepairDay", StardewTimeManager.get().getAbsoluteDay());
        StardewFarmPersistentData.write(player.server, key, FAMILY, tag);
        if (!com.stardew.craft.cutscene.server.ServerCutsceneTracker.startEvent(player, "raccoon_stump_repair"))
            player.displayClientMessage(Component.translatable("stardewcraft.raccoon.repaired"), false);
        clearQuest(player);
        for (var member : player.server.getPlayerList().getPlayers()) {
            if (key.equals(farms.getOwnerForPlayer(member.getUUID()))) {
                RaccoonStumpView.refreshFarm(member);
                if (member != player) clearQuest(member);
            }
        }
    }

    private static final String CHECKED = "checkedRaccoonStump";
    private static final String RESTORE_JOURNAL = "RaccoonJournalOnLogin";

    /** Mirror the personal journal for the selected town, like the CC ceremony history.
     * 1 means examined, 2 means the player kept quest 134 in the journal. */
    public static void changedFarm(MinecraftServer server, UUID farmer, UUID previousInstance) {
        var data = PlayerDataManager.get().getData(farmer);
        if (data == null) return;
        var journal = data.getQuestManager();
        boolean restore = data.getStat(RESTORE_JOURNAL) != 0;
        int old = journal.hasQuest("134") || restore ? 2 : data.hasMailFlag(CHECKED) ? 1 : 0;
        String previousKey = "RaccoonJournal/" + previousInstance;
        if (old != data.getStat(previousKey)) data.setStat(previousKey, old);

        var registry = FarmInstanceRegistry.get(server);
        var farm = registry.getFarmForPlayer(farmer);
        int next = farm == null ? 0 : data.getStat("RaccoonJournal/" + farm.getInstanceId());
        var tag = farm == null ? new CompoundTag() : family(server, registry.getRegistryKey(farm));
        if (!tag.contains("FallenDay")) next = 0;
        if (next > 0) data.addMailFlag(CHECKED);
        else data.removeMailFlag(CHECKED);
        boolean needsQuest = next == 2 && !tag.contains("RepairDay");
        var player = server.getPlayerList().getPlayer(farmer);
        if (needsQuest && player != null) journal.acceptQuest("134", player);
        if (!needsQuest && journal.hasQuest("134")) journal.removeQuest("134", server.overworld(), farmer);
        int deferred = needsQuest && player == null && !journal.hasQuest("134") ? 1 : 0;
        if (data.getStat(RESTORE_JOURNAL) != deferred) data.setStat(RESTORE_JOURNAL, deferred);
        if (player != null) {
            RaccoonStumpView.refreshFarm(player);
            com.stardew.craft.player.PlayerDataEventHandler.syncPlayerData(player, data);
        }
    }

    private static void clearQuest(ServerPlayer player) {
        var quests = QuestManager.of(player);
        if (quests.hasQuest("134")) quests.removeQuest("134", player);
    }

    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var key = FarmInstanceRegistry.get(player.server).getOwnerForPlayer(player.getUUID());
        var data = PlayerDataManager.getPlayerData(player);
        var tag = key == null ? new CompoundTag() : family(player.server, key);
        if (!tag.contains("FallenDay") || tag.contains("RepairDay")) clearQuest(player);
        else if (data.getStat(RESTORE_JOURNAL) != 0) QuestManager.of(player).acceptQuest("134", player);
        if (data.getStat(RESTORE_JOURNAL) != 0) data.setStat(RESTORE_JOURNAL, 0);
    }
}
