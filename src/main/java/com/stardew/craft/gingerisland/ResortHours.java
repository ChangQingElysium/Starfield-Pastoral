package com.stardew.craft.gingerisland;

import com.stardew.craft.port.PortEntities;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.farm.FarmInstance;
import com.stardew.craft.network.ObjectDialogueService;
import com.stardew.craft.time.StardewTimeManager;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.LevelTickEvent;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

/** IslandSouth's sign schedules a change for the next Stardew day. */
@EventBusSubscriber(modid = "stardewcraft")
public final class ResortHours {
    private ResortHours() {}

    record Schedule(boolean closed, int changeOnDay) {
        Schedule onDay(int day) {
            return changeOnDay > 0 && day >= changeOnDay ? new Schedule(!closed, 0) : this;
        }

        Schedule toggleTomorrow(int day) {
            return new Schedule(closed, changeOnDay == 0 ? day + 1 : 0);
        }

        String question() {
            if (closed) return changeOnDay == 0 ? "ginger.resort.closed" : "ginger.resort.will_open";
            return changeOnDay == 0 ? "ginger.resort.open" : "ginger.resort.will_close";
        }

        boolean closedTomorrow() { return closed != (changeOnDay > 0); }
    }

    private record Offer(UUID token, UUID farm, BlockPos sign, int day, Schedule shown, long expires) {}
    private static final Map<ServerPlayer, Offer> offers = new WeakHashMap<>();

    private static ResourceLocation key(UUID farm) {
        return new ResourceLocation("stardewcraft", "resort_hours/" + farm);
    }

    private static Schedule schedule(ServerLevel level, UUID farm, int day) {
        var tag = level.getServer().getCommandStorage().get(key(farm));
        var saved = new Schedule(tag.getBoolean("closed"), tag.getInt("changeOnDay"));
        var today = saved.onDay(day);
        if (!today.equals(saved)) write(level, farm, today);
        return today;
    }

    private static void write(ServerLevel level, UUID farm, Schedule schedule) {
        var tag = new CompoundTag();
        tag.putBoolean("closed", schedule.closed());
        tag.putInt("changeOnDay", schedule.changeOnDay());
        level.getServer().getCommandStorage().set(key(farm), tag);
    }

    static boolean openToday(ServerLevel level, FarmInstance farm, int day) {
        return IslandParrotWorks.RESORT.completed(farm) && !schedule(level, farm.getInstanceId(), day).closed();
    }

    private static final BlockPos NOTICE = new BlockPos(184, 60, 1893);
    private static final BlockPos WEST_DOOR = new BlockPos(182, 60, 1892);
    private static final BlockPos EAST_DOOR = new BlockPos(186, 60, 1892);

    /** Called after morning NPC schedules and the new day's weather are resolved. */
    public static void onNewDay(ServerLevel level) {
        if (level.dimension() != ModDimensions.STARDEW_VALLEY) return;
        IslandParrotWorks.RESORT.farm(level).filter(IslandParrotWorks.RESORT::completed).ifPresent(farm -> {
            int day = StardewTimeManager.get().getAbsoluteDay();
            var hours = schedule(level, farm.getInstanceId(), day);
            refreshFront(level, hours.closed());
            ResortVisitors.prepareToday(level);
        });
    }

    @SubscribeEvent
    public static void tickFront(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.getGameTime() % 20 != 0) return;
        if (level.dimension() == ModDimensions.STARDEW_VALLEY) {
            if (level.isPositionEntityTicking(NOTICE)) tickFront(level, BlockPos.ZERO);
        } else if (level.dimension() == IslandInstanceSlots.DIMENSION) {
            for (var offset : sites(level))
                if (level.hasChunkAt(NOTICE.offset(offset)) && level.isPositionEntityTicking(NOTICE.offset(offset)))
                    tickFront(level, offset);
        }
    }

    private static void tickFront(ServerLevel level, BlockPos offset) {
        host(level, offset).filter(IslandParrotWorks.RESORT::completed).ifPresent(farm -> refreshFront(level, offset,
                schedule(level, farm.getInstanceId(), StardewTimeManager.get().getAbsoluteDay()).closed()));
    }

    /** Distinct reserved island instance sites with a player on them. */
    private static java.util.Set<BlockPos> sites(ServerLevel level) {
        var sites = new java.util.LinkedHashSet<BlockPos>();
        for (var player : level.players()) {
            var offset = IslandInstanceSlots.translation(level, player.blockPosition());
            if (IslandInstanceSlots.get(level.getServer()).owner(player.blockPosition()).isPresent()) sites.add(offset);
        }
        return sites;
    }

    private static boolean island(ServerLevel level) {
        return level.dimension() == ModDimensions.STARDEW_VALLEY || level.dimension() == IslandInstanceSlots.DIMENSION;
    }

    /** The farm owning the resort of the island copy at this offset. */
    private static java.util.Optional<FarmInstance> host(ServerLevel level, BlockPos offset) {
        return level.dimension() == IslandInstanceSlots.DIMENSION
                ? IslandContext.farm(level, IslandParrotWorks.RESORT.perch.offset(offset))
                : IslandParrotWorks.RESORT.farm(level);
    }

    private static void refreshFront(ServerLevel level, boolean closed) {
        refreshFront(level, BlockPos.ZERO, closed);
    }

    private static void refreshFront(ServerLevel level, BlockPos offset, boolean closed) {
        var noticePos = NOTICE.offset(offset);
        if (!level.hasChunkAt(noticePos)) return;
        if (level.isEmptyBlock(noticePos) && level.getBlockState(noticePos.north()).is(Blocks.STRIPPED_SPRUCE_WOOD)) {
            var notice = GingerIslandBlocks.get("ginger_resort_opening_notice").defaultBlockState()
                    .setValue(MapDecorStaticBlock.FACING, Direction.SOUTH);
            level.setBlockAndUpdate(noticePos, notice);
        }
        refreshDoor(level, WEST_DOOR.offset(offset), closed);
        refreshDoor(level, EAST_DOOR.offset(offset), closed);
    }

    private static void refreshDoor(ServerLevel level, BlockPos foot, boolean closed) {
        if (!level.hasChunkAt(foot)) return;
        var door = ModBlocks.RESORT_DOOR.get();
        var head = foot.above();
        if (!closed) {
            if (level.getBlockState(foot).is(door)) level.removeBlock(foot, false);
            if (level.getBlockState(head).is(door)) level.removeBlock(head, false);
            return;
        }
        if (!level.getBlockState(head.above()).is(Blocks.LIME_TERRACOTTA)) return;
        var lower = door.defaultBlockState();
        var upper = lower.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER);
        var bottom = level.getBlockState(foot);
        var top = level.getBlockState(head);
        if (bottom == lower && top == upper) return;
        if ((!bottom.isAir() && !bottom.is(door)) || (!top.isAir() && !top.is(door))) return;
        // Let anyone inside the stall leave before putting a solid panel across its only exit.
        var doorway = new AABB(foot).expandTowards(0, 1, 0);
        var changingRoom = new AABB(foot).inflate(2, 0, 0).expandTowards(0, 2, -4);
        if (!level.getEntities((Entity) null, doorway, e -> !e.isSpectator()).isEmpty()
                || !level.getEntitiesOfClass(LivingEntity.class, changingRoom,
                        entity -> entity.isAlive() && !entity.isSpectator()).isEmpty()) return;
        if (bottom != lower) level.setBlockAndUpdate(foot, lower);
        if (top != upper) level.setBlockAndUpdate(head, upper);
    }

    private static boolean atNotice(ServerPlayer player, BlockPos pos) {
        var level = player.serverLevel();
        var offset = IslandInstanceSlots.translation(level, pos);
        return island(level) && player.isAlive() && !player.isSpectator()
                && pos.subtract(offset).equals(NOTICE)
                && PortEntities.canInteractWithBlock(player, pos, 0)
                && level.getBlockState(pos).is(GingerIslandBlocks.get("ginger_resort_opening_notice"))
                && host(level, offset).map(IslandParrotWorks.RESORT::completed).orElse(false);
    }

    @SubscribeEvent
    public static void use(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || !(event.getEntity() instanceof ServerPlayer player)
                || !event.getLevel().getBlockState(event.getPos()).is(GingerIslandBlocks.get("ginger_resort_opening_notice"))
                || !atNotice(player, event.getPos())) return;
        var level = player.serverLevel();
        var farm = host(level, IslandInstanceSlots.translation(level, event.getPos()))
                .map(FarmInstance::getInstanceId).orElse(null);
        if (farm == null || !IslandContext.canModify(player, farm)) return;
        int day = StardewTimeManager.get().getAbsoluteDay();
        var schedule = schedule(level, farm, day);
        var offer = new Offer(UUID.randomUUID(), farm, event.getPos().immutable(), day, schedule, level.getGameTime()+200);
        offers.put(player, offer);
        PacketDistributor.sendToPlayer(player, new WillyDockNetwork.Offer(offer.token(), schedule.question()));
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
    }

    static boolean confirm(ServerPlayer player, UUID token) {
        var offer = offers.get(player);
        if (offer == null || !offer.token().equals(token)) return false;
        offers.remove(player);
        var level = player.serverLevel();
        int day = StardewTimeManager.get().getAbsoluteDay();
        if (day != offer.day() || level.getGameTime() > offer.expires() || !atNotice(player, offer.sign())
                || !IslandContext.canModify(player, offer.farm())
                || host(level, IslandInstanceSlots.translation(level, offer.sign()))
                        .filter(f -> f.getInstanceId().equals(offer.farm())).isEmpty()
                || !schedule(level, offer.farm(), day).equals(offer.shown())) return true;
        var next = offer.shown().toggleTomorrow(day);
        write(level, offer.farm(), next);
        ObjectDialogueService.show(player, next.closedTomorrow() ? "ginger.resort.tomorrow_closed" : "ginger.resort.tomorrow_open");
        return true;
    }
}
