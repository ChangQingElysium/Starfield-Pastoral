package com.stardew.craft.forest;

import com.stardew.craft.port.PortEntities;
import com.stardew.craft.api.v1.farm.StardewFarmPersistentData;
import com.stardew.craft.communitycenter.state.CCStoryFlags;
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
    private record Offer(UUID id, UUID farm, BlockPos post) {}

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
        var owner = PlayerDataManager.get().getData(farm.getOwnerUUID());
        if (owner == null || !owner.hasMailFlag(CCStoryFlags.CC_PANTRY)
                || !treeFalls(server.overworld().getSeed(), day)) return false;
        tag.putInt("FallenDay", day);
        StardewFarmPersistentData.write(server, key, FAMILY, tag);
        for (var player : server.getPlayerList().getPlayers()) {
            if (key.equals(farms.getOwnerForPlayer(player.getUUID())))
                player.sendSystemMessage(Component.translatable("stardewcraft.raccoon.windstorm"));
        }
        return true;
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
        } else if (hardwood(player, 0) < 100) {
            player.displayClientMessage(Component.translatable("stardewcraft.raccoon.hint"), false);
            QuestManager.of(player).acceptQuest("134", player);
        } else {
            var offer = new Offer(UUID.randomUUID(), key, pos.immutable());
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
        if (!offer.farm().equals(farms.getOwnerForPlayer(player.getUUID()))) return;
        var tag = family(player.server, offer.farm());
        if (!tag.contains("FallenDay") || tag.contains("RepairDay")
                || hardwood(player, 0) < 100) return;
        hardwood(player, 100);
        player.getInventory().setChanged();
        tag.putInt("RepairDay", StardewTimeManager.get().getAbsoluteDay());
        StardewFarmPersistentData.write(player.server, offer.farm(), FAMILY, tag);
        player.displayClientMessage(Component.translatable("stardewcraft.raccoon.repaired"), false);
        clearQuest(player);
        for (var member : player.server.getPlayerList().getPlayers()) {
            if (member != player && offer.farm().equals(farms.getOwnerForPlayer(member.getUUID()))) clearQuest(member);
        }
    }

    private static int hardwood(ServerPlayer player, int take) {
        return player.getInventory().clearOrCountMatchingItems(stack -> stack.is(ModItems.WOOD_HARD),
                take, player.inventoryMenu.getCraftSlots());
    }

    private static void clearQuest(ServerPlayer player) {
        var quests = QuestManager.of(player);
        if (quests.hasQuest("134")) quests.removeQuest("134", player);
    }

    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var key = FarmInstanceRegistry.get(player.server).getOwnerForPlayer(player.getUUID());
        if (key != null && family(player.server, key).contains("RepairDay")) clearQuest(player);
    }
}
