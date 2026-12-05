package com.stardew.craft.farm;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.blockentity.SlimeIncubatorBlockEntity;
import com.stardew.craft.blockentity.TimedProductionBlockEntity;
import com.stardew.craft.building.runtime.BuildingWorldData;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.entity.monster.GreenSlimeEntity;
import com.stardew.craft.entity.monster.SlimeVariant;
import com.stardew.craft.network.GlobalHudMessagePayload;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Only occupied machines are indexed. The block entity owns the egg and its unique hatch id. */
@EventBusSubscriber(modid = StardewCraft.MODID)
public final class SlimeIncubation extends SavedData {
    private static final int DAY = TimedProductionBlockEntity.EFFECTIVE_MINUTES_PER_DAY;
    private static final TicketType<ChunkPos> HATCH = TicketType.create("slime_hatch", Comparator.comparingLong(ChunkPos::toLong), 60);
    private final Map<BlockPos, Long> mornings = new LinkedHashMap<>();

    public record Egg(SlimeVariant variant, int floor) {}

    public static Egg egg(ItemStack stack) {
        if (stack.isEmpty()) return null;
        return switch (BuiltInRegistries.ITEM.getKey(stack.getItem()).toString()) {
            case "stardewcraft:green_slime_egg" -> new Egg(SlimeVariant.GREEN, 1);
            case "stardewcraft:blue_slime_egg" -> new Egg(SlimeVariant.FROST, 40);
            case "stardewcraft:red_slime_egg" -> new Egg(SlimeVariant.SLUDGE, 80);
            case "stardewcraft:purple_slime_egg" -> new Egg(SlimeVariant.SLUDGE, 121);
            case "stardewcraft:tiger_slime_egg" -> new Egg(SlimeVariant.TIGER, 121);
            default -> null;
        };
    }

    public static SlimeIncubation get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(com.stardew.craft.port.PortSavedData.loader(new com.stardew.craft.port.PortSavedData.Factory<>(SlimeIncubation::new, SlimeIncubation::load)), com.stardew.craft.port.PortSavedData.constructor(new com.stardew.craft.port.PortSavedData.Factory<>(SlimeIncubation::new, SlimeIncubation::load)), "stardew_slime_incubation");
    }

    public void schedule(BlockPos pos, long morning) {
        if (!Long.valueOf(morning).equals(mornings.put(pos.immutable(), morning))) setDirty();
    }

    public void remove(BlockPos pos) {
        if (mornings.remove(pos) != null) setDirty();
    }

    @Override public CompoundTag save(CompoundTag tag) { net.minecraft.core.HolderLookup.Provider registries = com.stardew.craft.port.PortRegistries.lookup();
        var rows = new ListTag();
        mornings.forEach((pos, morning) -> {
            var row = new CompoundTag();
            row.putLong("Pos", pos.asLong());
            row.putLong("Morning", morning);
            rows.add(row);
        });
        tag.put("Machines", rows);
        return tag;
    }

    private static SlimeIncubation load(CompoundTag tag, HolderLookup.Provider registries) {
        var data = new SlimeIncubation();
        for (var entry : tag.getList("Machines", Tag.TAG_COMPOUND)) {
            var row = (CompoundTag) entry;
            data.mornings.put(BlockPos.of(row.getLong("Pos")), row.getLong("Morning"));
        }
        return data;
    }

    @SubscribeEvent public static void tick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % 20 != 0) return;
        long now = TimedProductionBlockEntity.getCurrentAbsMinute();
        for (var level : event.getServer().getAllLevels()) {
            var machines = get(level);
            if (level.dimension() == ModDimensions.STARDEW_VALLEY) machines.settleRooms(level, StardewTimeManager.get().getAbsoluteDay());
            machines.process(level, now);
            if (level.dimension() == ModDimensions.STARDEW_VALLEY) {
                var pending = new HashSet<java.util.UUID>();
                machines.mornings.forEach((pos, due) -> {
                    if (due > now || SlimeHutchRoom.at(level, pos) != null) return;
                    var farm = FarmhouseInterior.farmAt(level, pos);
                    if (farm != null && farm.contains(pos)) pending.add(farm.getInstanceId());
                });
                FarmSlimeRange.tick(level, StardewTimeManager.get().getAbsoluteDay(), pending);
                WitchNight.get(level).settle(level);
            }
        }
    }

    private void settleRooms(ServerLevel level, int today) {
        var data = BuildingWorldData.get(level.getServer());
        for (var room : data.hutches()) {
            if (!room.ready() || room.lastDay() >= today) continue;
            if (room.lastDay() == 0) {
                // Upgrading a furnished room must not replay its entire farm history.
                data.updateHutchDay(room.id(), today, 0);
                continue;
            }
            if (!loaded(level, room.bounds().min(), room.bounds().maxInclusive())) continue;
            int day = room.lastDay() + 1;
            long morning = (long) (day - 1) * DAY;
            room.produce(level);
            com.stardew.craft.entity.monster.SlimeBreeding.night(level, room, day);
            int quota = room.residents(level).size() / 5 + 1;
            for (var pos : List.copyOf(mornings.keySet())) {
                if (room.bounds().contains(pos)) processMachine(level, pos, room, morning);
            }
            for (var slime : room.residents(level)) slime.advanceSlimeDay(day);
            data.updateHutchDay(room.id(), day, quota);
        }
    }

    private void process(ServerLevel level, long now) {
        if (mornings.isEmpty()) return;
        for (var pos : List.copyOf(mornings.keySet())) {
            if (mornings.getOrDefault(pos, Long.MAX_VALUE) > now) continue;
            var room = SlimeHutchRoom.at(level, pos);
            if (room != null && (!room.ready() || room.lastDay() <= now / DAY)) continue;
            var min = room == null ? pos.offset(-4,0,-4) : room.bounds().min();
            var max = room == null ? pos.offset(4,0,4) : room.bounds().maxInclusive();
            if (loaded(level, min, max)) processMachine(level, pos, room, now);
        }
    }

    private void processMachine(ServerLevel level, BlockPos pos, SlimeHutchRoom room, long now) {
        if (mornings.getOrDefault(pos, Long.MAX_VALUE) > now) return;
        if (!(level.getBlockEntity(pos) instanceof SlimeIncubatorBlockEntity machine) || machine.hatchId() == null) {
            remove(pos);
        } else if (machine.morning() > now) {
            schedule(pos, machine.morning());
        } else if (!hatch(level, room, machine)) {
            machine.retry(level, (now / DAY + 1) * DAY);
        }
    }

    /** Shared locations have no host. Farm rooms retain ownership when a visitor operates a machine. */
    public static FarmInstance hostFarm(ServerLevel level, BlockPos pos) {
        if (level.dimension() != ModDimensions.STARDEW_VALLEY)
            return com.stardew.craft.gingerisland.IslandContext.farm(level, pos).orElse(null);
        var room = SlimeHutchRoom.at(level, pos);
        if (room == null) return FarmhouseInterior.farmAt(level, pos);
        var building = BuildingWorldData.get(level.getServer()).find(room.id());
        return building == null ? null : FarmInstanceRegistry.get(level.getServer()).getFarmByInstanceId(building.farmId());
    }

    public static boolean readyForCourtship(ServerLevel level, SlimeHutchRoom room) {
        return room.lastDay() == StardewTimeManager.get().getAbsoluteDay() && loaded(level, room.bounds().min(), room.bounds().maxInclusive());
    }

    static boolean loaded(ServerLevel level, BlockPos min, BlockPos max) {
        boolean ready = true;
        for (int x = min.getX() >> 4; x <= max.getX() >> 4; x++)
            for (int z = min.getZ() >> 4; z <= max.getZ() >> 4; z++) {
                var chunk = new ChunkPos(x,z);
                if (level.areEntitiesLoaded(chunk.toLong()) && level.isPositionEntityTicking(chunk.getMiddleBlockPosition(min.getY()))) continue;
                level.getChunkSource().addRegionTicket(HATCH, chunk, 2, chunk);
                ready = false;
            }
        return ready;
    }

    private static boolean hatch(ServerLevel level, SlimeHutchRoom room, SlimeIncubatorBlockEntity machine) {
        if (level.getEntity(machine.hatchId()) instanceof GreenSlimeEntity) {
            machine.hatched(level);
            return true;
        }
        var egg = egg(machine.getAutomationInput());
        if (egg == null) return false;
        if (room != null && room.residents(level).size() >= SlimeHutchRoom.CAPACITY) return false;
        var slime = egg.variant().type().create(level);
        if (slime == null) return false;
        slime.setUUID(machine.hatchId());
        slime.initialize(egg.floor());
        slime.setPersistenceRequired();
        if (!findSpace(level, room, slime, machine.getBlockPos(), 10, true) || !level.addFreshEntity(slime)) return false;
        machine.hatched(level);
        var farm = hostFarm(level, machine.getBlockPos());
        var message = Component.translatable(slime.male() ? "stardewcraft.slime.hatch.male" : "stardewcraft.slime.hatch.female");
        for (var player : level.getServer().getPlayerList().getPlayers()) {
            if (farm != null ? farm.isFarmer(player.getUUID()) : player.level() == level && player.distanceToSqr(slime) < 4096)
                GlobalHudMessagePayload.sendTo(player, message);
        }
        return true;
    }

    public static boolean findSpace(ServerLevel level, SlimeHutchRoom room, GreenSlimeEntity slime, BlockPos start, int attempts) {
        return findSpace(level, room, slime, start, attempts, false);
    }

    private static boolean findSpace(ServerLevel level, SlimeHutchRoom room, GreenSlimeEntity slime,
                                     BlockPos start, int attempts, boolean hatching) {
        // Start on the machine, even when its preferred south exit is a solid wall.
        // Otherwise the first expansion can cross that wall into a sealed building shell.
        var queue = new ArrayDeque<BlockPos>();
        var seen = new HashSet<BlockPos>();
        queue.add(start);
        seen.add(start);
        int tested = 0;
        while (tested < attempts && !queue.isEmpty()) {
            var pos = queue.remove();
            if (!level.getWorldBorder().isWithinBounds(pos) || room != null && room.fixed(pos)) continue;
            if (!pos.equals(start) || !hatching) {
                slime.moveTo(pos.getX() + .5, pos.getY(), pos.getZ() + .5, 0, 0);
                var box = slime.getBoundingBox();
                if (level.getBlockCollisions(slime, box).iterator().hasNext() || !level.getFluidState(pos).isEmpty()) continue;
                tested++;
                if (level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)
                        && level.noCollision(slime, box)
                        && level.getEntitiesOfClass(LivingEntity.class, box).isEmpty()) return true;
            }
            for (var direction : List.of(Direction.SOUTH, Direction.NORTH, Direction.EAST, Direction.WEST)) {
                var next = pos.relative(direction);
                if (seen.add(next)) queue.add(next);
            }
        }
        return false;
    }
}
