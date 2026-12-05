package com.stardew.craft.gingerisland;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.blockentity.PortalTriggerBlockEntity;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.cutscene.network.CutsceneAnchorPayload;
import com.stardew.craft.cutscene.server.EventSeenData;
import com.stardew.craft.cutscene.server.ServerCutsceneTracker;
import com.stardew.craft.farm.FarmInstance;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.warp.ModTeleport;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.UUID;

public final class WillyDockRooms {
    // Kept as a return path for players saved in the old isolated interior.
    static final ResourceKey<Level> LEVEL = ResourceKey.create(Registries.DIMENSION,
            new ResourceLocation("stardewcraft", "willy_docks"));
    public static final String FIRST_VISIT = "willy_first_boat";
    static final BlockPos DOOR = new BlockPos(63, 31, 141);
    static final BlockPos INSIDE = new BlockPos(63, 31, 140);
    public static final BlockPos OUTSIDE = new BlockPos(63, 31, 142);
    static final BlockPos MIN = new BlockPos(51, 24, 121);
    private static final String VISIT = "stardewcraft_willy_dock_visit";
    private WillyDockRooms() {}

    static boolean site(Level level) {
        return (level.dimension() == Level.OVERWORLD || level.dimension().equals(ModDimensions.STARDEW_VALLEY))
                && level.hasChunkAt(WillyDockService.MACHINE) && level.hasChunkAt(WillyDockService.ANCHOR)
                && level.getBlockState(WillyDockService.MACHINE).is(ModBlocks.TICKET_MACHINE.get())
                && level.getBlockState(WillyDockService.ANCHOR).is(ModBlocks.IRIDIUM_WALL_ANCHOR.get());
    }

    /** Install the _1 dock over the bundled legacy layout, preserving edits and both authored variants. */
    public static void installInitialDock(ServerLevel level) {
        if (!level.getBlockState(DOOR).is(Blocks.IRON_DOOR)) return;
        level.getChunkAt(WillyDockService.ANCHOR);
        if (site(level)) return;
        var previous = WillyDockView.read(level, "pregen_before");
        var damaged = WillyDockView.read(level, "damaged");
        // Read the whole change set before placing either half of a multi-block decoration.
        var changes = new LinkedHashMap<BlockPos, BlockState>();
        previous.forEach((pos, state) -> {
            if (level.getBlockState(pos) == state && level.getBlockEntity(pos) == null)
                changes.put(pos, damaged.get(pos));
        });
        for (var pair : List.of(List.of(WillyDockService.MACHINE, WillyDockService.MACHINE.above()),
                List.of(WillyDockService.ANCHOR, WillyDockService.ANCHOR.below()))) {
            if (pair.stream().anyMatch(pos -> !changes.containsKey(pos) && level.getBlockState(pos) != damaged.get(pos)))
                pair.forEach(changes::remove);
        }
        changes.forEach((pos, state) -> level.setBlock(pos, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE));
        if (changes.containsKey(WillyDockService.HULL)
                && level.getBlockEntity(WillyDockService.HULL) instanceof PortalTriggerBlockEntity trigger)
            trigger.configure(WillyDockService.TARGET, "");
    }

    static boolean door(Level level, BlockPos pos) {
        return (pos.equals(DOOR) || pos.equals(DOOR.above())) && level.getBlockState(pos).is(Blocks.IRON_DOOR) && site(level);
    }

    static boolean inBounds(BlockPos pos, BlockPos min) {
        BlockPos p = pos.subtract(min);
        boolean stairs = p.getX() >= 10 && p.getX() < 15 && p.getZ() >= 17 && p.getZ() <= 20
                && p.getY() >= 3 && p.getY() < 12;
        return stairs || p.getX() >= 0 && p.getX() < 24 && p.getY() >= 0 && p.getY() < 11 && p.getZ() >= 0 && p.getZ() < 17;
    }

    public static boolean fishingWater(ServerLevel level, BlockPos bobber) {
        return bobber != null && inBounds(bobber, MIN) && site(level)
                && level.getFluidState(bobber).is(net.minecraft.tags.FluidTags.WATER);
    }

    static FarmInstance memberFarm(ServerPlayer player) {
        var farm = FarmInstanceRegistry.get(player.server).getFarmForPlayer(player.getUUID());
        return farm != null && farm.isFarmer(player.getUUID()) ? farm : null;
    }

    static boolean ownsRoom(ServerPlayer player, UUID id) {
        var visit = player.getPersistentData().getCompound(VISIT);
        return visit.hasUUID("Farm") && visit.getUUID("Farm").equals(id)
                && player.level().dimension().location().toString().equals(visit.getString("Source"))
                && inBounds(player.blockPosition(), MIN);
    }

    static boolean enter(ServerPlayer player, BlockPos feet, BlockPos outside) {
        return enter(player, player.serverLevel(), feet, outside);
    }
    static boolean enter(ServerPlayer player, ServerLevel level, BlockPos feet, BlockPos outside) {
        var farm = memberFarm(player);
        if (farm == null || !site(level) || !level.noCollision(player, player.getBoundingBox().move(
                feet.getX()+.5-player.getX(), feet.getY()-player.getY(), feet.getZ()+.5-player.getZ()))) return false;
        // The builder intentionally left the hull interaction cell empty.
        if (level.isEmptyBlock(WillyDockService.HULL)) {
            level.setBlockAndUpdate(WillyDockService.HULL, ModBlocks.PORTAL_TRIGGER.get().defaultBlockState());
            if (level.getBlockEntity(WillyDockService.HULL) instanceof PortalTriggerBlockEntity trigger)
                trigger.configure(WillyDockService.TARGET, "");
        }
        var visit = new CompoundTag();
        visit.putUUID("Farm", farm.getInstanceId());
        visit.putString("Source", level.dimension().location().toString());
        visit.putLong("Return", outside.asLong());
        player.getPersistentData().put(VISIT, visit);
        ModTeleport.to(player, level, feet, 180F, 0);
        WillyDockView.sync(player, WillyDockService.fixed(player));
        if (!WillyDockService.fixed(player) && !EventSeenData.get(level).hasSeen(player.getUUID(), FIRST_VISIT)
                && ServerCutsceneTracker.canStartEvent(player, FIRST_VISIT)) {
            PacketDistributor.sendToPlayer(player, new CutsceneAnchorPayload("willy_dock", MIN.getX(), MIN.getY(), MIN.getZ()));
            ServerCutsceneTracker.startEvent(player, FIRST_VISIT);
        }
        return true;
    }

    public static void finishFirstVisit(ServerPlayer player, String eventId) {
        var farm = memberFarm(player);
        if (!FIRST_VISIT.equals(eventId) || farm == null || !ownsRoom(player, farm.getInstanceId())) return;
        BlockPos feet = new BlockPos(64, 28, 134);
        var level = player.serverLevel();
        if (level.getBlockState(feet.below()).isFaceSturdy(level, feet.below(), net.minecraft.core.Direction.UP)
                && level.noCollision(player, player.getBoundingBox().move(feet.getX()+.5-player.getX(),
                        feet.getY()-player.getY(),feet.getZ()+.5-player.getZ())))
            ModTeleport.to(player, level, feet, 90F, 0F);
    }

    static ServerLevel mainland(ServerPlayer player) {
        if (!player.level().dimension().equals(LEVEL)) return player.serverLevel();
        var id = ResourceLocation.tryParse(player.getPersistentData().getCompound(VISIT).getString("Source"));
        return id == null ? null : player.server.getLevel(ResourceKey.create(Registries.DIMENSION, id));
    }

    static void leave(ServerPlayer player) {
        var visit = player.getPersistentData().getCompound(VISIT);
        var target = mainland(player);
        if (target == null || !visit.contains("Return")) return;
        ModTeleport.to(player, target, BlockPos.of(visit.getLong("Return")), 0F, 0);
        forgetVisit(player);
    }

    static boolean visiting(ServerPlayer player) { return player.getPersistentData().contains(VISIT); }
    static void forgetVisit(ServerPlayer player) {
        player.getPersistentData().remove(VISIT);
        WillyDockView.clear(player);
    }
}
