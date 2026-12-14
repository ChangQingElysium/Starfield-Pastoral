package com.stardew.craft.gingerisland;

import com.stardew.craft.port.PortEntities;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.item.artisan.FlavoredArtisanDrinkItem;
import com.stardew.craft.item.artisan.PreserveType;
import com.stardew.craft.npc.runtime.NpcSpawnManager;
import com.stardew.craft.shop.ShopRegistry;
import com.stardew.craft.network.payload.OpenShopScreenPayload;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.util.StardewDeterministicRandom;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;

@EventBusSubscriber(modid = "stardewcraft")
public final class ResortBar {
    public static final String SHOP = "ResortBar";
    private static final BlockPos COUNTER = new BlockPos(170, 60, 1892);
    private static final BlockPos BOTTLES = COUNTER.east().above();
    private static final Vec3 BARTENDER = Vec3.atBottomCenterOf(COUNTER.north());

    private ResortBar() {}

    public static boolean isShop(String shop) {
        return SHOP.equals(shop) || "stardewcraft:resort_bar".equals(shop);
    }

    private static boolean open(ServerPlayer player) {
        var shop = ShopRegistry.get(SHOP);
        if (shop == null) return false;
        var stock = ShopRegistry.getFilteredItemsForPlayer(SHOP, shop, player);
        String greeting = "stardewcraft.shop.resort.gus_" + (1 + player.getRandom().nextInt(4));
        if (greeting.endsWith("_2") && !stock.isEmpty()) {
            var random = StardewDeterministicRandom.create(StardewDeterministicRandom.hashString(SHOP),
                    player.serverLevel().getSeed(), StardewTimeManager.get().getAbsoluteDay());
            greeting += "|" + stock.get(random.nextInt(stock.size())).itemId();
        }
        PacketDistributor.sendToPlayer(player, new OpenShopScreenPayload(SHOP, PlayerStardewDataAPI.getMoney(player),
                stock, shop.ownerNpcId(), greeting, java.util.List.copyOf(shop.acceptedSellTypes())));
        return true;
    }

    public static boolean canTrade(ServerPlayer player) {
        var level = player.serverLevel();
        int time = StardewTimeManager.get().getCurrentTime();
        boolean instance = level.dimension() == IslandInstanceSlots.DIMENSION;
        // Each farm's island copy has its own bar; there Gus is that copy's stand-in.
        var shift = IslandInstanceSlots.translation(level, player.blockPosition());
        var counter = COUNTER.offset(shift);
        if (level.dimension() != ModDimensions.STARDEW_VALLEY && !instance || !player.isAlive() || player.isSpectator()
                || time < 720 || time >= 1080 || !PortEntities.canInteractWithBlock(player, counter, 1)
                || !level.getBlockState(counter).is(GingerIslandBlocks.get("ginger_resort_carved_bar_counter"))) return false;
        if (instance) {
            var host = IslandParrotWorks.RESORT.farmAt(level, counter);
            if (host.isEmpty() || !ResortVisitors.visitingToday(level, host.get(), "gus")) return false;
        } else if (!ResortVisitors.visitingToday(level, "gus")) return false;
        var gus = instance ? com.stardew.craft.npc.runtime.IslandStandIns.at(level, counter, "gus")
                : NpcSpawnManager.getTrackedNpc(level, "gus");
        return gus != null && gus.isAlive() && !gus.isInvisible()
                && gus.position().distanceToSqr(BARTENDER.add(Vec3.atLowerCornerOf(shift))) < 1.0;
    }

    @SubscribeEvent
    public static void use(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || !(event.getEntity() instanceof ServerPlayer player)) return;
        var pos = event.getPos().subtract(IslandInstanceSlots.translation(event.getLevel(), event.getPos()));
        if (!pos.equals(COUNTER) && !pos.equals(COUNTER.east()) && !pos.equals(BOTTLES)) return;
        if (!canTrade(player) || !open(player)) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
    }

    public static ItemStack stockStack(String shop, ItemStack stack) {
        if (!isShop(shop) || !stack.is(ModItems.WINE.get())) return stack;
        var mango = BuiltInRegistries.ITEM.get(new ResourceLocation("stardewcraft", "mango"));
        return FlavoredArtisanDrinkItem.createFlavored(PreserveType.WINE, new ItemStack(mango), stack);
    }
}
