package com.stardew.craft.festival.nightmarket;

import com.stardew.craft.port.PortEntities;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.utility.CushionBlock;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.cutscene.runtime.EventActorEntity;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.festival.FestivalInteractionBlocks;
import com.stardew.craft.festival.FestivalService;
import com.stardew.craft.gingerisland.ParcelOverflowMenu;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.network.ItemPickupHudPacket;
import com.stardew.craft.network.ObjectDialogueService;
import com.stardew.craft.network.payload.HoldUpItemPayload;
import com.stardew.craft.network.payload.NightMarketCoffeePourPayload;
import com.stardew.craft.network.payload.OpenDesertFestivalQuestionPayload;
import com.stardew.craft.player.PlayerDataEventHandler;
import com.stardew.craft.player.PlayerStardewData;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.sound.ModSounds;
import com.stardew.craft.time.StardewTimeManager;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.LevelTickEvent;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

@EventBusSubscriber(modid = "stardewcraft")
public final class NightMarketCoffeeService {
    public static final String TARGET_ID = "night_market_coffee";
    public static final String MARKER_TAG = "sdv_festival_marker:night_market_coffee";
    public static final String QUESTION_CONTEXT = "night_market_coffee";
    public static final BlockPos INTERACTION_BOTTOM_POS = new BlockPos(35, 60, 159);
    public static final BlockPos INTERACTION_TOP_POS = new BlockPos(35, 61, 159);

    static final String MODEL = "night_market_coffee_giver";
    static final UUID SELLER = UUID.nameUUIDFromBytes(MODEL.getBytes(StandardCharsets.UTF_8));
    private static final UUID BASIN = UUID.nameUUIDFromBytes((MODEL + "/basin").getBytes(StandardCharsets.UTF_8));
    private static final UUID RUG = UUID.nameUUIDFromBytes((MODEL + "/rug").getBytes(StandardCharsets.UTF_8));
    private static final BlockPos STAND = new BlockPos(37, 60, 159);
    private static final int GIVE_TICK = 58, FINISH_TICK = 75;
    private static final Map<ServerPlayer, String> offers = new WeakHashMap<>();
    private static final Map<ServerLevel, Service> services = new WeakHashMap<>();

    private static final class Service {
        final LinkedHashMap<ServerPlayer, String> queue = new LinkedHashMap<>();
        ServerPlayer customer;
        String night;
        long started;
        boolean sounded;
    }

    private NightMarketCoffeeService() {}

    public static void install(ServerLevel level) {
        if (!isStardewLevel(level) || !level.isPositionEntityTicking(STAND)) return;
        FestivalInteractionBlocks.remove(level, INTERACTION_BOTTOM_POS, TARGET_ID);
        FestivalInteractionBlocks.remove(level, INTERACTION_TOP_POS, TARGET_ID);
        if (level.getEntity(SELLER) == null) {
            EventActorEntity seller = ModEntities.EVENT_ACTOR.get().create(level);
            if (seller == null) return;
            seller.setUUID(SELLER);
            seller.setNpcId(MODEL);
            seller.moveTo(37.2, 60.047, 158.95, 180, 0);
            seller.setYHeadRot(180);
            seller.setYBodyRot(180);
            level.addFreshEntity(seller);
        }
        if (level.getEntity(RUG) == null) {
            // Replace just the original red wool and the four proxy cushions on a saved visit.
            for (BlockPos pos : BlockPos.betweenClosed(36, 60, 157, 39, 60, 160)) {
                var state = level.getBlockState(pos);
                boolean edge = pos.getX() == 36 || pos.getX() == 39 || pos.getZ() == 157 || pos.getZ() == 160;
                if (edge ? state.is(Blocks.RED_CARPET) : state.is(ModBlocks.CUSHION.get())
                        && state.getValue(CushionBlock.STYLE) == com.stardew.craft.block.utility.CushionStyle.PLAIN
                        && state.getValue(CushionBlock.COLOR) == 10) {
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
                }
            }
            Display.BlockDisplay rug = EntityType.BLOCK_DISPLAY.create(level);
            if (rug == null) return;
            var tag = rug.saveWithoutId(new CompoundTag());
            tag.put("block_state", NbtUtils.writeBlockState(ModBlocks.CARPET_18.get().defaultBlockState()));
            rug.load(tag);
            rug.setUUID(RUG);
            rug.setPos(37.2, 60.002, 158.02);
            level.addFreshEntity(rug);
        }
        if (level.getEntity(BASIN) == null) {
            var basin = EntityType.INTERACTION.create(level);
            if (basin == null) return;
            var tag = basin.saveWithoutId(new CompoundTag());
            tag.putFloat("width", .51F);
            tag.putFloat("height", 13F/16);
            tag.putBoolean("response", true);
            basin.load(tag);
            basin.setUUID(BASIN);
            basin.setPos(37.2 + 15.6/16, 60.047, 158.95 - 4.85/16);
            level.addFreshEntity(basin);
        }
    }

    public static void cleanup(ServerLevel level) {
        if (!isStardewLevel(level)) return;
        for (UUID id : List.of(SELLER, RUG, BASIN)) {
            var entity = level.getEntity(id);
            if (entity != null) entity.discard();
        }
        services.remove(level);
        offers.keySet().removeIf(p -> p.serverLevel() == level);
    }

    @SubscribeEvent
    public static void maintainStall(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !isStardewLevel(level)
                || level.getGameTime() % 20 != 0 || !level.isPositionEntityTicking(STAND)) return;
        if (FestivalService.isPassiveVenuePresent(level, NightMarketPainterService.FESTIVAL_ID)) {
            install(level);
        } else if (level.getEntity(SELLER) != null || level.getEntity(RUG) != null || level.getEntity(BASIN) != null) {
            cleanup(level);
        }
    }

    @SubscribeEvent
    public static void useBasin(PlayerInteractEvent.EntityInteract event) {
        if (!BASIN.equals(event.getTarget().getUUID()) || event.getHand() != InteractionHand.MAIN_HAND) return;
        if (event.getEntity() instanceof ServerPlayer player) open(player);
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void stop(ServerStoppedEvent event) {
        services.clear();
        offers.clear();
    }

    private static boolean inReach(ServerPlayer player) {
        if (player.isRemoved() || !isStardewLevel(player.serverLevel())) return false;
        var level = player.serverLevel();
        var npc = level.getEntity(SELLER);
        var vessel = level.getEntity(BASIN);
        return npc != null && (PortEntities.canInteractWithEntity(player, npc, 0) || vessel != null && PortEntities.canInteractWithEntity(player, vessel, 0));
    }

    public static boolean interact(ServerPlayer player, EventActorEntity actor) {
        if (!actor.getUUID().equals(SELLER) || !actor.getNpcId().equals(MODEL)) return false;
        open(player);
        return true;
    }

    public static void open(ServerPlayer player) {
        if (player == null || !inReach(player)) return;
        if (!FestivalService.isPassiveFestivalOpen(NightMarketPainterService.FESTIVAL_ID)) {
            ObjectDialogueService.show(player, "stardewcraft.night_market.coffee.closed");
            return;
        }
        if (hasReceivedCoffee(player)) {
            ObjectDialogueService.show(player, "stardewcraft.night_market.coffee.enjoy");
            return;
        }
        var service = services.get(player.serverLevel());
        if (service != null && (player == service.customer || service.queue.containsKey(player))) return;
        offers.put(player, coffeeFlag());
        Component question = Component.translatable("stardewcraft.night_market.coffee.question");
        PacketDistributor.sendToPlayer(player, new OpenDesertFestivalQuestionPayload(
            QUESTION_CONTEXT,
            0,
            "",
            Component.Serializer.toJson(question),
            List.of(
                response("yes", Component.translatable("stardewcraft.dialog.yes"), player),
                response("no", Component.translatable("stardewcraft.dialog.no"), player)
            )
        ));
    }

    public static void handleQuestionResponse(ServerPlayer player, String choiceId) {
        String offered = offers.remove(player);
        if (player == null || !"yes".equals(choiceId) || !inReach(player) || !coffeeFlag().equals(offered)
                || !FestivalService.isPassiveFestivalOpen(NightMarketPainterService.FESTIVAL_ID) || hasReceivedCoffee(player)) return;
        var service = services.computeIfAbsent(player.serverLevel(), key -> new Service());
        if (player != service.customer) service.queue.putIfAbsent(player, offered);
    }

    public static void tick(ServerLevel level) {
        if (!level.isPositionEntityTicking(STAND)) return;
        if (!(level.getEntity(SELLER) instanceof EventActorEntity seller)) return;
        advance(level, seller, level.getGameTime());
    }

    static void advance(ServerLevel level, EventActorEntity seller, long now) {
        Service service = services.get(level);
        if (service == null) {
            if (seller.hasCustomAnimation()) seller.clearCustomAnimation();
            return;
        }
        if (service.customer == null) {
            while (!service.queue.isEmpty()) {
                var next = com.stardew.craft.port.PortJava.pollFirstEntry(service.queue);
                var player = next.getKey();
                if (!inReach(player) || !next.getValue().equals(coffeeFlag()) || hasReceivedCoffee(player)) continue;
                service.customer = player;
                service.night = next.getValue();
                service.started = now;
                service.sounded = false;
                seller.setCustomAnimation("pour", false);
                PacketDistributor.sendToPlayer(player, new NightMarketCoffeePourPayload(now + 100));
                break;
            }
            return;
        }
        long elapsed = now - service.started;
        if (!service.sounded && elapsed >= 15 && elapsed < GIVE_TICK) {
            level.playSound(null, seller.blockPosition(), ModSounds.MILKING.get(), SoundSource.NEUTRAL, .8F, 1F);
            service.sounded = true;
        }
        if (elapsed >= GIVE_TICK) {
            var recipient = service.customer;
            if (inReach(recipient) && service.night.equals(coffeeFlag()) && !hasReceivedCoffee(recipient)
                    && FestivalService.isPassiveFestivalOpen(NightMarketPainterService.FESTIVAL_ID)) give(recipient);
        }
        if (elapsed >= FINISH_TICK) {
            seller.clearCustomAnimation();
            service.customer = null;
        }
    }

    private static void give(ServerPlayer player) {
        PlayerStardewData data = PlayerStardewDataAPI.getData(player);
        data.addMailFlag(coffeeFlag());
        PlayerDataEventHandler.syncPlayerData(player, data);

        ItemStack coffee = new ItemStack(ModItems.COFFEE.get());
        ItemStack remainder = coffee.copy();
        player.getInventory().add(remainder);
        if (remainder.isEmpty()) {
            HoldUpItemPayload.sendTo(player, coffee);
            ItemPickupHudPacket.sendTo(player, coffee, 1, false);
        } else {
            var menu = new SimpleMenuProvider((id, inventory, viewer) ->
                    new ParcelOverflowMenu(id, inventory, remainder), coffee.getHoverName());
            if (player.openMenu(menu).isEmpty()) {
                var dropped = player.drop(remainder, false);
                if (dropped != null) dropped.setTarget(player.getUUID());
            }
        }
    }

    private static boolean hasReceivedCoffee(ServerPlayer player) {
        return PlayerStardewDataAPI.getData(player).hasMailFlag(coffeeFlag());
    }

    private static String coffeeFlag() {
        StardewTimeManager time = StardewTimeManager.get();
        int festivalDay = Math.max(1, Math.min(3,
            FestivalService.getDayOfPassiveFestival(NightMarketPainterService.FESTIVAL_ID)));
        return "NightMarketYear" + time.getCurrentYear() + "Day" + festivalDay + "_freeCoffee";
    }

    private static OpenDesertFestivalQuestionPayload.ResponseOption response(
        String id,
        Component label,
        ServerPlayer player
    ) {
        return new OpenDesertFestivalQuestionPayload.ResponseOption(
            id,
            Component.Serializer.toJson(label)
        );
    }

    private static boolean isStardewLevel(ServerLevel level) {
        return level != null && ModDimensions.STARDEW_VALLEY.equals(level.dimension());
    }
}
