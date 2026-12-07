package com.stardew.craft.gingerisland;

import com.stardew.craft.port.PortEntities;
import com.stardew.craft.network.payload.HudHintPayload;

import com.stardew.craft.api.v1.interaction.StardewInteractionHintType;
import com.stardew.craft.api.v1.interaction.StardewInteractionHint;
import com.stardew.craft.api.v1.farm.StardewFarmPersistentData;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.blockentity.PortalTriggerBlockEntity;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.network.ObjectDialogueService;
import com.stardew.craft.network.payload.DesertBusFadePayload;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.warp.ModTeleport;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.PlayerTickEvent;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

@EventBusSubscriber(modid = "stardewcraft")
public final class WillyDockService {
    public static final String TARGET = "willy_boat_hull";
    static final int PRICE = 1000;
    static final BlockPos HULL = new BlockPos(63, 28, 131);
    static final BlockPos MACHINE = new BlockPos(60, 28, 134);
    static final BlockPos ANCHOR = new BlockPos(66, 28, 132);
    private static final String PREFIX = "message.stardewcraft.willy_dock.";
    static final StardewFarmPersistentData.Key PROGRESS = StardewFarmPersistentData.register(
            new ResourceLocation("stardewcraft", "willy_boat"), 1);

    // An ordinary asynchronous chunk request expires before the twelve-tick fade finishes.
    private static final TicketType<UUID> BOARDING = TicketType.create("stardewcraft_boat_boarding", UUID::compareTo, 40);

    enum Part {
        HULL(1, ModItems.WOOD_HARD, 200, "hardwood"),
        MACHINE(2, ModItems.BATTERY_PACK, 5, "batteries"),
        ANCHOR(4, ModItems.IRIDIUM_BAR, 5, "iridium");

        final int bit;
        final Supplier<? extends Item> item;
        final int count;
        final String key;
        Part(int bit, Supplier<? extends Item> item, int count, String key) {
            this.bit = bit;
            this.item = item;
            this.count = count;
            this.key = key;
        }
    }

    private record Farm(UUID owner, UUID id, CompoundTag data) {
        int mask() { return data.getInt("Donated") & 7; }
        boolean fixed() {
            return data.getBoolean("Fixed");
        }
    }

    private record Offer(UUID nonce, UUID farm, ResourceKey<Level> level, BlockPos hit, Part part,
                         boolean ticket, long expires) {}
    private record Ride(Offer offer, GingerIslandArrivalService.Destination landing, long warpAt) {}
    private static final Map<UUID, Offer> offers = new HashMap<>();
    private static final Map<UUID, Ride> rides = new HashMap<>();
    private WillyDockService() {}

    private static Farm farm(ServerPlayer player) { return farm(player, true); }

    private static Farm farm(ServerPlayer player, boolean settleRepair) {
        var registry = FarmInstanceRegistry.get(player.server);
        var instance = registry.getFarmForPlayer(player.getUUID());
        if (instance == null || !instance.isFarmer(player.getUUID())) return null;
        UUID owner = registry.getRegistryKey(instance);
        if (owner == null) return null;
        var data = StardewFarmPersistentData.read(player.server, owner, PROGRESS)
                .map(StardewFarmPersistentData.Value::payload).orElseGet(CompoundTag::new);
        if (settleRepair && !data.getBoolean("Fixed") && data.getInt("Donated") == 7 && data.contains("RepairDay")
                && StardewTimeManager.get().getAbsoluteDay() >= data.getInt("RepairDay")) {
            data.putBoolean("Fixed", true);
            StardewFarmPersistentData.write(player.server, owner, PROGRESS, data);
        }
        return new Farm(owner, instance.getInstanceId(), data);
    }

    static boolean fixed(ServerPlayer player) {
        var state = farm(player);
        return state != null && state.fixed();
    }

    /** Complete the normal farm-owned crossing without advancing the town story. */
    public static boolean unlockForCommand(ServerPlayer player) {
        var farm = farm(player, false);
        if (farm == null) return false;
        WillyInvitation.unlockForCommand(player);
        if (!farm.fixed()) {
            farm.data.putInt("Donated", 7);
            farm.data.putBoolean("Fixed", true);
            farm.data.remove("RepairDay");
            StardewFarmPersistentData.write(player.server, farm.owner, PROGRESS, farm.data);
        }
        int today = StardewTimeManager.get().getAbsoluteDay();
        for (var member : com.stardew.craft.communitycenter.state.CommunityCenterOwnership.onlineFarmers(player)) {
            if (member != player) WillyInvitation.deliverIfDue(member, today);
            if (WillyDockRooms.ownsRoom(member, farm.id)) WillyDockView.sync(member, true);
        }
        return true;
    }

    /** The play date is shared by the crew, including members sleeping away from the dock. */
    public static boolean isRepairMorning(ServerPlayer player, int day) {
        var state = farm(player, false);
        return state != null && state.mask() == 7 && state.data.contains("RepairDay") && state.data.getInt("RepairDay") == day;
    }

    static boolean isRepairMorning(net.minecraft.server.MinecraftServer server, UUID owner, int day) {
        return StardewFarmPersistentData.read(server, owner, PROGRESS).map(StardewFarmPersistentData.Value::payload)
                .filter(data -> data.getInt("Donated") == 7 && data.getInt("RepairDay") == day).isPresent();
    }

    public static void deliverHoursLetter(ServerPlayer player) {
        if (fixed(player) && !com.stardew.craft.mail.MailService.hasOrWillReceiveMail(player, "willyHours"))
            com.stardew.craft.mail.MailService.addMail(player, "willyHours");
    }

    static boolean bound(Level level, BlockPos hull) {
        return (level.dimension() == Level.OVERWORLD || level.dimension().equals(ModDimensions.STARDEW_VALLEY) || level.dimension().equals(WillyDockRooms.LEVEL))
                && level.hasChunkAt(hull) && level.getBlockEntity(hull) instanceof PortalTriggerBlockEntity trigger
                && TARGET.equals(trigger.getTargetId());
    }

    static Part partAt(Level level, BlockPos pos) {
        BlockPos hull = HULL;
        BlockPos machine = MACHINE;
        BlockPos anchor = ANCHOR;
        if (pos.equals(hull)) return bound(level, hull) ? Part.HULL : null;
        if (pos.equals(machine) || pos.equals(machine.above())) {
            var state = level.getBlockState(pos);
            if (state.is(ModBlocks.TICKET_MACHINE.get()) && machine.equals(ModBlocks.TICKET_MACHINE.get().findMainPos(level, pos, state))
                    && bound(level, hull)) return Part.MACHINE;
        } else if (pos.equals(anchor) || pos.equals(anchor.below())) {
            var state = level.getBlockState(pos);
            if (state.is(ModBlocks.IRIDIUM_WALL_ANCHOR.get()) && state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF)
                    == (pos.equals(anchor) ? DoubleBlockHalf.UPPER : DoubleBlockHalf.LOWER) && bound(level, hull)) return Part.ANCHOR;
        }
        return null;
    }

    public static StardewInteractionHint interactionHint(ServerPlayer player, BlockPos pos) {
        var level = player.serverLevel();
        boolean door = WillyDockRooms.door(level, pos);
        Part part = door ? null : partAt(level, pos);
        if (!door && part == null) return null;
        var type = StardewInteractionHintType.GRAB;
        if (part != null) {
            var farm = farm(player, false);
            if (farm == null || !WillyDockRooms.ownsRoom(player, farm.id)) return null;
            if ((farm.mask() & part.bit) != 0 && !(farm.fixed() && part == Part.MACHINE)) return null;
        } else if (!WillyInvitation.canEnter(player)) {
            type = StardewInteractionHintType.LOOK;
        }
        return new StardewInteractionHint(type, false,
                new ResourceLocation("stardewcraft", door ? "willy_back_door" : "willy_dock_" + part.key));
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void interact(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || event.getEntity().isSpectator()) return;
        var level = event.getLevel();
        if (WillyDockRooms.door(level, event.getPos())) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
            if (event.getEntity() instanceof ServerPlayer player && PortEntities.canInteractWithBlock(player, event.getPos(), 1)) {
                if (WillyDockRooms.visiting(player) && player.getZ() < WillyDockRooms.DOOR.getZ() + .5) WillyDockRooms.leave(player);
                else if (WillyDockRooms.memberFarm(player) == null) ObjectDialogueService.show(player, "message.stardewcraft.totem_no_farm");
                else if (!WillyInvitation.canEnter(player)) ObjectDialogueService.show(player, PREFIX + "locked");
                else if (!WillyDockRooms.enter(player, WillyDockRooms.INSIDE, WillyDockRooms.OUTSIDE)) GingerIslandArrivalService.unavailable(player);
            }
            return;
        }
        var part = partAt(event.getLevel(), event.getPos());
        if (part == null) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
        if (!(event.getEntity() instanceof ServerPlayer player) || !PortEntities.canInteractWithBlock(player, event.getPos(), 1)) return;
        if (rides.containsKey(player.getUUID())) return;
        var farm = farm(player);
        if (farm == null || !WillyDockRooms.ownsRoom(player, farm.id)) {
            ObjectDialogueService.show(player, "message.stardewcraft.totem_no_farm");
            return;
        }
        boolean ticket = part == Part.MACHINE && farm.fixed();
        if (!ticket && (farm.mask() & part.bit) != 0) {
            ObjectDialogueService.show(player, farm.mask() == 7 && !farm.fixed() ? PREFIX + "overnight" : "gui.done");
            return;
        }
        if (!ticket && available(player, part) < part.count) {
            ObjectDialogueService.show(player, PREFIX + part.key + "_hint");
            return;
        }
        if (ticket && PlayerStardewDataAPI.getMoney(player) < PRICE) {
            ObjectDialogueService.show(player, "stardewcraft.uncertainty_statue.not_enough_money");
            return;
        }
        var offer = new Offer(UUID.randomUUID(), farm.id, player.level().dimension(), event.getPos().immutable(), part,
                ticket, player.serverLevel().getGameTime() + 600);
        offers.put(player.getUUID(), offer);
        PacketDistributor.sendToPlayer(player, new WillyDockNetwork.Offer(offer.nonce, PREFIX + (ticket ? "ticket" : part.key)));
    }

    private static int available(ServerPlayer player, Part part) {
        return player.getInventory().clearOrCountMatchingItems(stack -> stack.is(part.item.get()), 0, player.inventoryMenu.getCraftSlots());
    }

    private static boolean valid(ServerPlayer player, Offer offer, Farm farm) {
        return farm != null && farm.id.equals(offer.farm) && WillyDockRooms.ownsRoom(player, farm.id) && player.isAlive() && !player.isSpectator()
                && player.level().dimension().equals(offer.level) && PortEntities.canInteractWithBlock(player, offer.hit, 1)
                && player.serverLevel().getGameTime() <= offer.expires && partAt(player.level(), offer.hit) == offer.part;
    }

    static void confirm(ServerPlayer player, UUID nonce) {
        UUID id = player.getUUID();
        var offer = offers.get(id);
        if (offer == null || !offer.nonce.equals(nonce)) return;
        offers.remove(id);
        var farm = farm(player);
        if (!valid(player, offer, farm) || rides.containsKey(id)) return;
        if (offer.ticket) {
            if (!farm.fixed()) return;
            GingerIslandArrivalService.prepare(player, GingerIslandArrivalService.ArrivalKind.BOAT, destination -> {
                if (!valid(player, offer, farm(player)) || rides.containsKey(id)) return;
                destination.level(player.server).getChunkSource().addRegionTicket(
                        BOARDING, new ChunkPos(destination.feet()), 0, id);
                rides.put(id, new Ride(offer, destination, player.serverLevel().getGameTime() + 12));
                PacketDistributor.sendToPlayer(player, new DesertBusFadePayload((byte) 0, 10));
            });
            return;
        }
        int mask = donate(player, farm.id, offer.part);
        if (mask < 0) return;
        PacketDistributor.sendToPlayer(player, new WillyDockNetwork.Indicators(7 ^ mask));
        ObjectDialogueService.show(player, mask == 7 ? PREFIX + "overnight" : "gui.done");
    }

    /** Called on the server thread. Teammates can confirm in either order without a second withdrawal. */
    static int donate(ServerPlayer player, UUID expectedFarm, Part part) {
        var farm = farm(player);
        if (farm == null || !farm.id.equals(expectedFarm) || !WillyDockRooms.ownsRoom(player, expectedFarm)
                || (farm.mask() & part.bit) != 0 || available(player, part) < part.count) return -1;
        var inventory = player.getInventory();
        inventory.clearOrCountMatchingItems(stack -> stack.is(part.item.get()), part.count, player.inventoryMenu.getCraftSlots());
        int mask = farm.mask() | part.bit;
        farm.data.putInt("Donated", mask);
        if (mask == 7) farm.data.putInt("RepairDay", StardewTimeManager.get().getAbsoluteDay() + 1);
        StardewFarmPersistentData.write(player.server, farm.owner, PROGRESS, farm.data);
        inventory.setChanged();
        player.containerMenu.broadcastChanges();
        return mask;
    }

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        UUID id = player.getUUID();
        var ride = rides.get(id);
        if (ride != null && player.serverLevel().getGameTime() >= ride.warpAt) {
            rides.remove(id);
            boolean arrived = false;
            try {
                var farm = farm(player);
                if (!valid(player, ride.offer, farm) || !farm.fixed()) return;
                if (!GingerIslandArrivalService.isUsable(player, ride.landing)) {
                    GingerIslandArrivalService.unavailable(player);
                    return;
                }
                if (!PlayerStardewDataAPI.removeMoney(player, PRICE)) {
                    HudHintPayload.send(player, "stardewcraft.uncertainty_statue.not_enough_money");
                    return;
                }
                try {
                    var target = ride.landing.level(player.server);
                    var mainland=player.serverLevel().dimension().location();
                    ModTeleport.to(player, target, ride.landing.feet(), 180F, 0);
                    arrived = player.level() == target && player.blockPosition().equals(ride.landing.feet());
                    if (arrived) {
                        if (target.dimension()==IslandInstanceSlots.DIMENSION)
                            player.getPersistentData().putString("IslandBoatMainland",mainland.toString());
                        WillyDockLanding.recordArrival(player, ride.landing);
                    }
                } finally {
                    if (!arrived) PlayerStardewDataAPI.addMoney(player, PRICE);
                }
            } finally {
                WillyDockNetwork.finishBoatFade(player,arrived);
            }
        }
        if (player.tickCount % 20 != 0 || !WillyDockRooms.visiting(player)) return;
        if (player.level().dimension().equals(WillyDockRooms.LEVEL)) {
            WillyDockRooms.leave(player);
            return;
        }
        var farm = farm(player);
        if (farm == null || !WillyDockRooms.ownsRoom(player, farm.id)) {
            WillyDockRooms.forgetVisit(player);
            return;
        }
        WillyDockView.sync(player, farm.fixed());
        PacketDistributor.sendToPlayer(player, new WillyDockNetwork.Indicators(farm.fixed() ? 8 : 7 ^ farm.mask()));
    }

    @SubscribeEvent public static void restoreJourney(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && player.getPersistentData().contains("IslandBoatMainland")
                && !com.stardew.craft.mail.MailService.hasOrWillReceiveMail(player, WillyDockLanding.JOURNEY_FLAG)) {
            com.stardew.craft.mail.MailService.addMailFlagForTomorrow(player, WillyDockLanding.JOURNEY_FLAG);
        }
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        offers.remove(event.getEntity().getUUID());
        rides.remove(event.getEntity().getUUID());
    }
    @SubscribeEvent public static void stop(ServerStoppedEvent event) { offers.clear(); rides.clear(); WillyDockView.stop(); }
}
