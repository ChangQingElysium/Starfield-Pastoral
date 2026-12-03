package com.stardew.craft.npc.runtime;

import com.stardew.craft.port.PortEntities;
import com.stardew.craft.api.v1.world.StardewLocations;
import com.stardew.craft.gingerisland.ParcelOverflowMenu;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.items.ItemHandlerHelper;
import net.minecraftforge.items.wrapper.PlayerMainInvWrapper;
import net.minecraftforge.event.entity.player.PlayerEvent;
import java.util.UUID;
import java.util.Map;
import java.util.HashMap;
import java.util.HashSet;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.cutscene.runtime.EventActorEntity;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.item.MermaidsPendantItem;
import com.stardew.craft.farm.WorldRewardSearch;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.network.payload.HoldUpItemPayload;
import com.stardew.craft.network.payload.OpenObjectDialoguePayload;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.weather.WeatherManager;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.LevelTickEvent;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = "stardewcraft")
public final class OldMariner extends EventActorEntity {
    static final BlockPos STAND = new BlockPos(126, 63, 85);
    private static final AABB SITE = new AABB(STAND).inflate(2);
    private static final int PRICE = 5000;
    private static final ResourceLocation BEACH = new ResourceLocation("stardewcraft:beach");
    private static final Map<UUID, Integer> visits = new HashMap<>();
    private UUID eveningVisitor;
    private final java.util.Set<UUID> checkingInventory = new HashSet<>();

    public OldMariner(EntityType<? extends Mob> type, Level level) {
        super(type, level);
        setNpcId("old_mariner");
    }

    static boolean present(ServerLevel level) {
        return level.dimension() == ModDimensions.STARDEW_VALLEY
                && WeatherManager.isRaining(level, STAND)
                && StardewTimeManager.get().getCurrentTime() < 19 * 60;
    }

    @SubscribeEvent
    public static void visit(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != ModDimensions.STARDEW_VALLEY
                || level.getGameTime() % 10 != 0) return;
        boolean raining = WeatherManager.isRaining(level, STAND);
        boolean arrivals = raining && StardewTimeManager.get().getCurrentTime() < 19 * 60;
        int today = StardewTimeManager.get().getAbsoluteDay();
        // Beach.resetLocalState tests the time on entry. Staying at the shore past 19:00
        // keeps the mariner for that visitor. Leaving and coming back starts a new visit.
        for (var player : level.players()) {
            boolean beach = StardewLocations.find(level, player.blockPosition())
                    .map(location -> StardewLocations.isWithin(location.id(), BEACH)).orElse(false);
            if (!beach || !raining) visits.remove(player.getUUID());
            else if (arrivals) visits.put(player.getUUID(), today);
        }
        if (!level.isPositionEntityTicking(STAND)) return;
        var residents = level.getEntitiesOfClass(OldMariner.class, SITE);
        var needed = new HashSet<UUID>();
        if (arrivals) {
            needed.add(null); // One shared actor for all daytime arrivals.
        } else {
            for (var player : level.players()) {
                if (visits.getOrDefault(player.getUUID(), -1) == today && STAND.closerToCenterThan(player.position(), 80)) {
                    needed.add(player.getUUID());
                }
            }
        }
        for (var resident : residents) if (!needed.remove(resident.eveningVisitor)) resident.discard();
        for (var visitor : needed) {
            var mariner = ModEntities.OLD_MARINER.get().create(level);
            if (mariner == null) continue;
            mariner.eveningVisitor = visitor;
            mariner.moveTo(STAND.getX() + .5, STAND.getY(), STAND.getZ() + .5, 0, 0);
            mariner.setYBodyRot(0);
            mariner.setYHeadRot(0);
            if (level.getBlockCollisions(mariner, mariner.getBoundingBox()).iterator().hasNext()) continue;
            level.addFreshEntity(mariner);
        }
    }

    @Override public boolean shouldBeSaved() { return false; }

    @Override public boolean broadcastToPlayer(ServerPlayer player) {
        return (eveningVisitor == null || eveningVisitor.equals(player.getUUID())) && super.broadcastToPlayer(player);
    }

    private boolean mayServe(ServerPlayer player) {
        return eveningVisitor == null ? present(player.serverLevel()) : eveningVisitor.equals(player.getUUID())
                && visits.getOrDefault(player.getUUID(), -1) == StardewTimeManager.get().getAbsoluteDay();
    }

    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        visits.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent public static void changedLevel(PlayerEvent.PlayerChangedDimensionEvent event) {
        visits.remove(event.getEntity().getUUID());
    }

    static Component line(String key, boolean male) {
        return Component.translatable("beach.mariner." + key + (male ? ".male" : ".female"));
    }

    static String reply(ServerPlayer player) {
        var friends = NpcFriendshipDataManager.get(player.serverLevel());
        if (friends.marriedPartnerKey(player.getUUID()) != null) return "PlayerMarried";
        var data = PlayerDataManager.getPlayerData(player);
        // A trade confirmation can arrive before the transferred item's first inventory tick.
        if (!data.hasSpecialItem("460") && java.util.stream.IntStream.range(0,player.getInventory().getContainerSize()).mapToObj(player.getInventory()::getItem).anyMatch(MermaidsPendantItem::isPurchased))
            data.addSpecialItem("460");
        if (data.hasSpecialItem("460")) return "PlayerHasItem";
        boolean tenHearts = friends.getPointsForPlayer(player.getUUID()).entrySet().stream()
                .anyMatch(entry -> entry.getValue() >= 2500 && NpcInteractionService.isDatableNpc(entry.getKey()));
        if (!tenHearts) return "PlayerNoRelationship";
        return NpcMarriage.hasUpgradedHome(player) ? "" : "PlayerNotUpgradedHouse";
    }

    private static void say(ServerPlayer player, Component text) {
        PacketDistributor.sendToPlayer(player, new OpenObjectDialoguePayload(text));
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (player instanceof ServerPlayer visitor && canTrade(visitor)) {
            if (reply(visitor).equals("PlayerHasItem") && visitor.getInventory().countItem(ModItems.MERMAIDS_PENDANT.get()) == 0) {
                // Read unopened regions and offline inventories once; keep both the quote and payment on the server thread.
                if (checkingInventory.add(visitor.getUUID())) {
                    WorldRewardSearch.prepare(visitor.server).whenCompleteAsync((ignored, failure) -> {
                        checkingInventory.remove(visitor.getUUID());
                        if (visitor.hasDisconnected() || !canTrade(visitor)) return;
                        if (failure == null && reply(visitor).equals("PlayerHasItem") && !WorldRewardSearch.pendantExists(visitor))
                            PlayerDataManager.getPlayerData(visitor).removeSpecialItem("460");
                        offerOrReply(visitor);
                    }, visitor.server);
                }
            } else offerOrReply(visitor);
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    private boolean canTrade(ServerPlayer player) {
        return isAlive() && player.isAlive() && !player.isSpectator() && player.level() == level()
                && mayServe(player) && EastBeachBridge.repaired(player) && PortEntities.canInteractWithEntity(player, this, 0);
    }

    private static void offerOrReply(ServerPlayer player) {
        String response = reply(player);
        if (response.isEmpty()) BeachOffer.ask(player, true);
        else say(player, line(response, PlayerDataManager.getPlayerData(player).isMale()));
    }

    static void purchase(ServerPlayer player) {
        var level = player.serverLevel();
        if (!EastBeachBridge.repaired(player) || !STAND.closerToCenterThan(player.position(), 6)
                || level.getEntitiesOfClass(OldMariner.class, SITE).stream().noneMatch(m -> m.mayServe(player) && PortEntities.canInteractWithEntity(player, m, 0))) return;
        String response = reply(player);
        if (!response.isEmpty()) {
            say(player, line(response, PlayerDataManager.getPlayerData(player).isMale()));
            return;
        }
        if (!PlayerStardewDataAPI.removeMoney(player, PRICE)) {
            say(player, Component.translatable("stardewcraft.uncertainty_statue.not_enough_money"));
            return;
        }
        var pendant = new ItemStack(ModItems.MERMAIDS_PENDANT.get());
        MermaidsPendantItem.markPurchase(pendant, player.getUUID());
        var backpack = new PlayerMainInvWrapper(player.getInventory());
        var remainder = ItemHandlerHelper.insertItemStacked(backpack, pendant.copy(), false);
        PlayerDataManager.getPlayerData(player).addSpecialItem("460");
        player.inventoryMenu.broadcastChanges();
        if (remainder.isEmpty()) {
            HoldUpItemPayload.sendTo(player, pendant);
        } else {
            var menu = new SimpleMenuProvider(
                    (id, inv, viewer) -> new ParcelOverflowMenu(id, inv, remainder), pendant.getHoverName());
            if (player.openMenu(menu).isEmpty()) player.drop(remainder, false);
        }
    }
}
