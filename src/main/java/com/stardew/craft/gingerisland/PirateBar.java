package com.stardew.craft.gingerisland;

import com.stardew.craft.port.PortEntities;
import com.stardew.craft.network.payload.HudHintPayload;

import com.stardew.craft.item.ModItems;
import com.stardew.craft.network.ObjectDialogueService;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.time.StardewTimeManager;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.network.chat.Component;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;
import com.stardew.craft.port.net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** The actor stands behind the bar at x=34; the original action is on its customer-facing tile (33,8). */
@EventBusSubscriber(modid = "stardewcraft")
public final class PirateBar {
    private record Order(UUID token, UUID bartender, UUID farm, int day, int menuId) {}
    private static final Map<ServerPlayer, Order> orders = new WeakHashMap<>();
    private PirateBar() {}

    @SubscribeEvent
    public static void useCounter(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isSpectator()
                || event.getHand() != InteractionHand.MAIN_HAND
                || !(player.level().dimension() == com.stardew.craft.core.ModDimensions.STARDEW_VALLEY
                        || player.level().dimension() == IslandInstanceSlots.DIMENSION)) return;
        var offset = IslandInstanceSlots.translation(player.level(), event.getPos());
        var local = event.getPos().subtract(offset);
        if (!(local.equals(PirateBartender.COUNTER) || local.equals(PirateBartender.COUNTER.above()))
                || !PortEntities.canInteractWithBlock(player, event.getPos(), 0)
                || !PirateBartender.isCounter(player.level().getBlockState(event.getPos()))) return;
        var host = PirateBartender.atCounter(player.serverLevel(), offset);
        if (host == null) return;
        serve(player, host);
        event.setCancellationResult(InteractionResult.CONSUME);
        event.setCanceled(true);
    }

    private static boolean dressed(ServerPlayer player) {
        var data = PlayerDataManager.getPlayerData(player);
        return switch (data.getEquippedHat()) {
            case "stardewcraft:pirate_hat", "stardewcraft:deluxe_pirate_hat", "stardewcraft:eye_patch" -> true;
            default -> data.getEquippedTrinket().is(ModItems.PARROT_EGG.get());
        };
    }

    private static ResourceLocation tab(UUID farm) {
        return new ResourceLocation("stardewcraft", "pirate_bar/" + farm);
    }

    private static boolean served(ServerPlayer player, UUID farm, int day) {
        var guests = player.server.getCommandStorage().get(tab(farm));
        return guests.contains(player.getStringUUID()) && guests.getInt(player.getStringUUID()) == day;
    }

    static void serve(ServerPlayer player, PirateBartender host) {
        var level = player.serverLevel();
        if (!PirateCoveParty.isPirateNight(level, host.blockPosition())) return;
        orders.remove(player);
        if (!dressed(player)) {
            ObjectDialogueService.show(player, "ginger.cove.pirates8");
            return;
        }
        var farm = PirateCoveParty.resortFarm(level, host.blockPosition()).orElseThrow().getInstanceId();
        int day = StardewTimeManager.get().getAbsoluteDay();
        if (served(player, farm, day)) {
            ObjectDialogueService.show(player, "ginger.cove.piratebartender_pirateclothes_nomore");
            return;
        }
        var order = new Order(UUID.randomUUID(), host.getUUID(), farm, day, -1);
        orders.put(player, order);
        PacketDistributor.sendToPlayer(player, new Offer(order.token));
    }

    private static void collect(ServerPlayer player, UUID token) {
        var order = orders.get(player);
        if (order == null || !order.token.equals(token) || order.menuId != -1) return;
        deliver(player, order);
    }

    @SubscribeEvent
    public static void inventoryClosed(net.minecraftforge.event.entity.player.PlayerContainerEvent.Close event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var order = orders.get(player);
        if (order != null && order.menuId >= 0 && order.menuId == event.getContainer().containerId
                && event.getContainer() instanceof com.stardew.craft.menu.StardewGameMenu) deliver(player, order);
    }

    private static void deliver(ServerPlayer player, Order order) {
        orders.remove(player);
        var level = player.serverLevel();
        if (!player.isAlive() || player.isSpectator()
                || !(level.getEntity(order.bartender) instanceof PirateBartender host)
                || !PirateCoveParty.isPirateNight(level, host.blockPosition())
                || !(PortEntities.canInteractWithEntity(player, host, 0) || PortEntities.canInteractWithBlock(player, PirateBartender.COUNTER
                        .offset(IslandInstanceSlots.translation(level, host.blockPosition())), 0))
                || !dressed(player) || StardewTimeManager.get().getAbsoluteDay() != order.day
                || PirateCoveParty.resortFarm(level, host.blockPosition()).filter(f -> f.getInstanceId().equals(order.farm)).isEmpty()
                || served(player, order.farm, order.day)) return;
        var inventory = player.getInventory();
        var mead = new ItemStack(ModItems.MEAD.get());
        // A full creative inventory can report a successful add while discarding the item.
        boolean hasRoom = inventory.getFreeSlot() >= 0 || inventory.getSlotWithRemainingSpace(mead) >= 0;
        if (!hasRoom || !inventory.add(mead)) {
            if (order.menuId == -1) {
                com.stardew.craft.network.payload.OpenStardewGameMenuPayload.open(player).ifPresent(id ->
                        orders.put(player, new Order(order.token, order.bartender, order.farm, order.day, id)));
            }
            HudHintPayload.send(player, "stardewcraft.animal.produce.inventory_full");
            return;
        }
        var storage = player.server.getCommandStorage();
        var key = tab(order.farm);
        var guests = storage.get(key).copy();
        guests.putInt(player.getStringUUID(), order.day);
        storage.set(key, guests);
    }

    private record Offer(UUID token) implements CustomPacketPayload {
        static final Type<Offer> TYPE = new Type<>(new ResourceLocation("stardewcraft", "pirate_bar_offer"));
        public Type<Offer> type() { return TYPE; }
    }

    private record Collect(UUID token) implements CustomPacketPayload {
        static final Type<Collect> TYPE = new Type<>(new ResourceLocation("stardewcraft", "pirate_bar_collect"));
        public Type<Collect> type() { return TYPE; }
    }

    static void register(PayloadRegistrar registrar) {
        registrar.playToClient(Offer.TYPE, StreamCodec.of((b,p) -> b.writeUUID(p.token), b -> new Offer(b.readUUID())),
                (p,c) -> c.enqueueWork(() -> open(p)));
        registrar.playToServer(Collect.TYPE, StreamCodec.of((b,p) -> b.writeUUID(p.token), b -> new Collect(b.readUUID())),
                (p,c) -> c.enqueueWork(() -> { if (c.player() instanceof ServerPlayer visitor) collect(visitor, p.token); }));
    }

    @OnlyIn(Dist.CLIENT)
    private static void open(Offer offer) {
        var screen = new com.stardew.craft.client.gui.common.StardewObjectDialogueScreen(
                java.util.List.of(Component.translatable("ginger.cove.piratebartender_pirateclothes")));
        screen.withAfterClose(() -> PacketDistributor.sendToServer(new Collect(offer.token)));
        net.minecraft.client.Minecraft.getInstance().setScreen(screen);
    }
}
