package com.stardew.craft.gingerisland;

import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.mining.GoldenWalnutData;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.BlockPos;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.PlayerTickEvent;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

/** Only a bound, visited island supplies its personal music context to the client. */
@EventBusSubscriber(modid = "stardewcraft")
public enum IslandMusicScene {
    NONE, OUTDOORS, ENTRANCE, FIRST_FLOOR, ORDINARY_FLOOR, SUPPLY_FLOOR, CALDERA, FARMHOUSE, COVE, PIRATE_PARTY, PIRATE_SHORE, CAPTAIN_ROOM, CRYSTAL_CAVE, FIELD_OFFICE, EMPTY_OFFICE, EAST_JUNGLE, FROG_CAVE, WALNUT_ROOM, NORTH_CAVE;

    private static final Map<ServerPlayer,WillyDockNetwork.IslandMusic> sent = new WeakHashMap<>();

    @SubscribeEvent public static void update(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 5 != 0) return;
        var level = player.serverLevel();
        var pos = player.blockPosition();
        var local = pos.subtract(IslandInstanceSlots.translation(level, pos));
        boolean instance = level.dimension() == IslandInstanceSlots.DIMENSION;
        int floor = ModDimensions.isCaldera(level.dimension()) || instance && IslandInstanceSlots.summitTerrain(pos)
                ? 10 : VolcanoPassages.floorAt(level, pos);
        boolean island = floor >= 0 || instance || level.dimension() == ModDimensions.STARDEW_VALLEY && inIslandWaters(local);
        var host = island ? IslandWeather.host(level, pos) : java.util.Optional.<java.util.UUID>empty();
        if (island && host.isEmpty() && level.dimension() == ModDimensions.STARDEW_VALLEY)
            host = WillyDockLanding.recordedOwner(level);
        boolean fed = host.isPresent() && GoldenWalnutData.get(player.server, host.get()).firstParrotFed();
        boolean rain = host.isPresent() && IslandWeather.forecast(level, host.get()).rain();
        var scene = NONE;
        if (island) {
            var farm = host.map(id -> com.stardew.craft.farm.FarmInstanceRegistry.get(player.server).getFarmByInstanceId(id));
            var clock = com.stardew.craft.time.StardewTimeManager.get();
            boolean party = clock.getCurrentDay() % 2 == 0 && clock.getCurrentTime() >= 20 * 60 && !rain
                    && farm.filter(IslandParrotWorks.RESORT::completed).isPresent();
            scene = at(local, floor, party, farm.filter(ProfessorCave::open).isPresent());
        }
        var next = new WillyDockNetwork.IslandMusic(scene,fed,floor,rain);
        if (!next.equals(sent.put(player,next))) PacketDistributor.sendToPlayer(player,next);
    }

    // Three edges are the actual sea walls. Open water to the north is shared with the mainland:
    // split it halfway between the mainland beach (z=186) and the first island shore (z=1769).
    public static boolean inIslandWaters(BlockPos pos) {
        return pos.getX() >= -512 && pos.getX() <= 719 && pos.getZ() >= 978 && pos.getZ() <= 2047;
    }

    static IslandMusicScene at(BlockPos local, int floor, boolean party, boolean professorRescued) {
        if (floor >= 0) return switch (floor) {
            case 0 -> ENTRANCE; case 1 -> FIRST_FLOOR; case 5 -> SUPPLY_FLOOR; case 10 -> CALDERA;
            default -> ORDINARY_FLOOR;
        };
        if (IslandFarmhouse.roomBounds(local)) return FARMHOUSE;
        if (GourmandIslandRoom.indoors(local)) return FROG_CAVE;
        if (FieldOffice.indoors(local)) return professorRescued ? FIELD_OFFICE : EMPTY_OFFICE;
        if (ProfessorCave.indoors(local)) return NORTH_CAVE;
        if (CaptainRoom.indoors(local)) return CAPTAIN_ROOM;
        if (WestCrystalCave.inChamber(local)) return CRYSTAL_CAVE;
        if (SoutheastBeachPassage.insideCove(local)) return party ? PIRATE_PARTY : COVE;
        if (party && SoutheastBeachPassage.onSoutheastShore(local.atY(60))) return PIRATE_SHORE;
        if (com.stardew.craft.api.v1.world.StardewLocations.find(ModDimensions.STARDEW_VALLEY.location(), local)
                .filter(where -> "QiNutRoom".equals(where.ledgerId())).isPresent()) return WALNUT_ROOM;
        if (inEastJungle(local)) return EAST_JUNGLE;
        return OUTDOORS;
    }

    /** South approach turns north around the cliff. The enclosed hut lies below the exterior. */
    static boolean inEastJungle(BlockPos pos) {
        if (HutFirstParrot.ROOM.contains(pos.getCenter())) return true;
        int x=pos.getX(), z=pos.getZ();
        return x>=206 && x<258 && z>=1818 && z<1880;
    }
}
