package com.stardew.craft.gingerisland;

import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.mail.MailService;
import com.stardew.craft.player.PlayerDataManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import java.util.Optional;
import java.util.UUID;

/** Binding for the one builder-authored island at these exact coordinates in the source dimension.
 * Other farm islands use their translated location metadata, never this farm's quay. */
public final class WillyDockLanding extends SavedData {
    public static final String JOURNEY_FLAG = "seenBoatJourney";
    public static final BlockPos FEET = new BlockPos(175, 60, 1922);
    static final ResourceLocation ID = new ResourceLocation("stardewcraft", "willy_authored_quay");
    private static final ResourceLocation INSTANCE_QUAY = new ResourceLocation("stardewcraft", "willy_instance_quay");
    private UUID farm;

    private WillyDockLanding() {}
    private WillyDockLanding(CompoundTag tag, HolderLookup.Provider lookup) {
        if (tag.hasUUID("Farm")) farm = tag.getUUID("Farm");
    }
    @Override public CompoundTag save(CompoundTag tag) { net.minecraft.core.HolderLookup.Provider lookup = com.stardew.craft.port.PortRegistries.lookup();
        if (farm != null) tag.putUUID("Farm", farm);
        return tag;
    }
    private static WillyDockLanding get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(com.stardew.craft.port.PortSavedData.loader(new com.stardew.craft.port.PortSavedData.Factory<>(WillyDockLanding::new, WillyDockLanding::new)), com.stardew.craft.port.PortSavedData.constructor(new com.stardew.craft.port.PortSavedData.Factory<>(WillyDockLanding::new, WillyDockLanding::new)), "willy_authored_quay");
    }

    static void recordArrival(ServerPlayer player, GingerIslandArrivalService.Destination destination) {
        GingerIslandArrivalService.recordVisit(player, destination);
        MailService.addMailFlagForTomorrow(player, JOURNEY_FLAG);
        IslandWeather.arrived(destination.level(player.server), destination.farmId());
        if (!ID.equals(destination.locationId())) return;
        SouthShoreLeo.arrive(player);
        var data = get(destination.level(player.server));
        if (data.farm == null) { data.farm = destination.farmId(); data.setDirty(); }
    }

    public static boolean anyFarmerTookBoat(MinecraftServer server) {
        if (PlayerDataManager.get().getAllPlayerData().values().stream()
                .anyMatch(data -> MailService.hasOrWillReceiveMail(data, JOURNEY_FLAG))) return true;
        // Older saves recorded the first successful landing at the original quay.
        ServerLevel valley = server.getLevel(ModDimensions.STARDEW_VALLEY);
        return valley != null && recordedOwner(valley).isPresent();
    }

    static Optional<UUID> recordedOwner(ServerLevel level) {
        return Optional.ofNullable(get(level).farm);
    }

    static Optional<GingerIslandArrivalService.Destination> destination(ServerPlayer player, UUID farm) {
        var level = WillyDockRooms.mainland(player);
        if (level == null || !WillyDockRooms.ownsRoom(player, farm)) return Optional.empty();
        var owner = get(level).farm;
        var instance = WillyDockRooms.memberFarm(player);
        if (instance == null || !instance.getInstanceId().equals(farm)) return Optional.empty();
        var sites = IslandInstanceSlots.get(player.server);
        boolean authored = owner == null ? instance.getSlotIndex() == 0 : owner.equals(farm);
        if (authored && sites.origin(farm).isEmpty()) {
            return Optional.of(new GingerIslandArrivalService.Destination(level.dimension().location(), FEET, farm, ID,
                    GingerIslandArrivalService.ArrivalKind.BOAT));
        }
        // Only prepare() claims this address, synchronously, before any asynchronous chunk load or fare.
        if (player.server.getLevel(IslandInstanceSlots.DIMENSION) == null) return Optional.empty();
        return sites.proposedOrigin(farm).map(origin -> new GingerIslandArrivalService.Destination(
                IslandInstanceSlots.DIMENSION.location(), origin.offset(FEET), farm, INSTANCE_QUAY,
                GingerIslandArrivalService.ArrivalKind.BOAT));
    }
}
