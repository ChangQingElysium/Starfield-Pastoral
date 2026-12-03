package com.stardew.craft.building.runtime;

import com.stardew.craft.farm.CabinRoom;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.npc.runtime.NpcFriendshipDataManager;
import com.stardew.craft.shop.CarpenterBlueprint;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Robin quotes the present resident's house and revision along with each available finish. */
public record CabinAppearance(UUID house, long revision, ResourceLocation family) {
    public ResourceLocation id() {
        return family.withPath("restyle/"+house+"/"+revision+"/"+family.getPath());
    }

    public static List<CabinAppearance> choices(ServerPlayer player) {
        var farm = FarmInstanceRegistry.get(player.server).getFarmForPlayer(player.getUUID());
        if (farm == null) return List.of();
        var data = BuildingWorldData.get(player.server);
        var valley = player.server.getLevel(com.stardew.craft.core.ModDimensions.STARDEW_VALLEY);
        if (valley == null) return List.of();
        var marriage = NpcFriendshipDataManager.get(valley).farmers().commitment(player.getUUID());
        var result = new ArrayList<CabinAppearance>();
        for (var cabin : data.cabins(farm.getInstanceId())) {
            var resident = data.cabinResident(cabin.id());
            if (!player.getUUID().equals(resident) && !(marriage!=null && marriage.married()
                    && marriage.other(player.getUUID()).equals(resident))) continue;
            if (cabin.phase()!=BuildingRecord.Phase.READY || data.upgradingCabin(cabin.id())
                    || data.transfer(cabin.id())!=null || data.moveLift(cabin.id())!=null) continue;
            for (String style : UtilityBuildings.CABIN_STYLES) {
                var family = UtilityBuildings.CABIN.withPath("cabin_"+style);
                if (!family.equals(cabin.family()) && PrefabDefinitions.available(family))
                    result.add(new CabinAppearance(cabin.id(),cabin.revision(),family));
            }
        }
        return result;
    }

    private int exteriorTier(BuildingWorldData data) {
        var room = data.cabinRoom(house);
        return room==null ? 1 : Math.min(3,room.tier()+1);
    }

    public CarpenterBlueprint preview(ServerPlayer player) {
        var data = BuildingWorldData.get(player.server);
        var tag = new CompoundTag();
        tag.putString("AppearanceHouse",house.toString());
        tag.putString("Resident",com.stardew.craft.player.PlayerDisplayName.get(player.server,data.cabinResident(house)));
        tag.putString("ArtFamily",family.toString());
        tag.putInt("Tier",exteriorTier(data));
        return new CarpenterBlueprint(id().toString(),"stardewcraft.manager.building."+family.getPath(),
                "stardewcraft.robin.cabin.restyle",0,List.of(),family+"_blueprint",false,0,false,tag);
    }

    public boolean apply(ServerPlayer player) {
        if (!choices(player).contains(this)) return false;
        var data = BuildingWorldData.get(player.server);
        var before = data.find(house);
        var level = player.server.getLevel(com.stardew.craft.core.ModDimensions.STARDEW_VALLEY);
        var rotation = PrefabDefinitions.rotation(before.facing());
        var tier = PrefabDefinitions.get(family).tier(exteriorTier(data));
        // Match the horizontal door axis even for the smaller legacy prefab and rotated cell origins.
        var anchor = CabinRoom.outside(before).subtract(PrefabDefinitions.rotateCell(BlockPos.ZERO,rotation)).atY(before.anchor().getY());
        var claim = PrefabDefinitions.transform(PrefabDefinitions.get(family).reservation(),anchor,rotation);
        for (var chunk : net.minecraft.world.level.ChunkPos.rangeClosed(new net.minecraft.world.level.ChunkPos(claim.min()),
                new net.minecraft.world.level.ChunkPos(claim.maxInclusive())).toList()) level.getChunk(chunk.x,chunk.z);
        var probe = BuildingPlacementService.probe(level,player,anchor,before.facing(),false,family,before);
        if (!probe.valid()) {
            BuildingPlacementService.flashProblems(player,probe.problems());
            BuildingPlacementService.message(player,probe.issue());
            return false;
        }
        var target = new BuildingRecord(house,before.farmId(),before.farmSlot(),family,before.mode(),before.dimension(),
                anchor,PrefabDefinitions.world(tier.manager(),tier.anchor(),anchor,rotation),before.facing(),claim,
                BuildingRecord.Phase.READY,tier.level(),before.residence(),revision+1,before.displayName());
        try {
            var transfer = BuildingTransfer.replaceShell(level,before,target);
            if (data.beginTransfer(transfer)!=BuildingWorldData.Result.SUCCESS) return false;
            player.server.overworld().getDataStorage().save();
            BuildingLifecycleService.completeTransfer(level,transfer);
            return true;
        } catch (BuildingTransfer.Collision collision) {
            BuildingPlacementService.flashProblems(player,List.of(collision.pos));
            return false;
        }
    }
}
