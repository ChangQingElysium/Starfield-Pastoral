package com.stardew.craft.npc.runtime;

import com.stardew.craft.port.PortEntities;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.farm.CabinRoom;
import com.stardew.craft.building.runtime.BuildingWorldData;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.farm.FarmhouseInterior;
import com.stardew.craft.item.misc.StardropItem;
import com.stardew.craft.player.PlayerDataEventHandler;
import com.stardew.craft.player.PlayerDataManager;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** FarmHouse.resetLocalState places giftbox index 1 for its married farmer on entering their own home. */
@EventBusSubscriber(modid="stardewcraft")
public final class SpouseStardropParcel {
    static final String RECEIPT = "CF_Spouse";
    private static final Map<ServerPlayer, BlockPos> shown = new WeakHashMap<>();
    private SpouseStardropParcel() {}

    static boolean consume(ServerPlayer farmer) {
        var data = PlayerDataManager.getPlayerData(farmer);
        if (data.hasMailFlag(RECEIPT) || !StardropItem.consumeImmediately(farmer)) return false;
        data.addMailFlag(RECEIPT);
        PlayerDataEventHandler.syncPlayerData(farmer, data);
        return true;
    }

    static BlockPos site(ServerPlayer p) {
        if (p.level().dimension() != ModDimensions.STARDEW_VALLEY) return null;
        return siteInFarm(p,FarmhouseInterior.farmAt(p.serverLevel(),p.blockPosition()));
    }

    static BlockPos siteInFarm(ServerPlayer p, com.stardew.craft.farm.FarmInstance farm) {
        var level = p.serverLevel();
        if (!p.isAlive() || p.isSpectator() || PlayerDataManager.getPlayerData(p).hasMailFlag(RECEIPT)) return null;
        if (farm == null || !farm.isFarmer(p.getUUID())) return null;
        var pair = NpcFriendshipDataManager.get(level).farmers().commitment(p.getUUID());
        if (pair == null || !pair.married()) return null;
        BlockPos pos;
        if (farm.getOwnerUUID().equals(p.getUUID())) {
            if (farm.farmhouseFrontDoor() == null || !FarmhouseInterior.contains(farm,p.blockPosition())) return null;
            pos = FarmhouseInterior.position(farm,9,1,7);
        } else {
            var buildings = BuildingWorldData.get(p.server);
            var cabin = buildings.cabinFor(farm.getInstanceId(),p.getUUID());
            if (cabin == null || !CabinRoom.doorAvailable(buildings,cabin) || buildings.cabinUnfinished(cabin.id())) return null;
            var room = buildings.cabinRoom(cabin.id());
            if (room == null || !room.bounds().contains(p.blockPosition())) return null;
            pos = room.origin().offset(9,1,7);
        }
        // When a player has furnished the entrance, leave their furniture intact and use the nearest clear floor.
        for (var cell : BlockPos.withinManhattan(pos,2,0,2)) {
            if (level.hasChunkAt(cell) && level.isEmptyBlock(cell)
                    && !level.getBlockState(cell.below()).getCollisionShape(level,cell.below()).isEmpty())
                return cell.immutable();
        }
        return null;
    }

    @SubscribeEvent public static void update(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % 10 != 0) return;
        var previous = shown.get(p);
        if (p.level().dimension() != ModDimensions.STARDEW_VALLEY) { shown.remove(p); return; }
        var current = site(p);
        if (previous != null && !previous.equals(current)) {
            shown.remove(p);
            if (p.level().hasChunkAt(previous)) p.connection.send(new ClientboundBlockUpdatePacket(p.level(),previous));
        }
        if (current != null && (!current.equals(previous) || p.tickCount % 40 == 0)) {
            shown.put(p,current);
            p.connection.send(new ClientboundBlockUpdatePacket(current,ModBlocks.WINTER_STAR_PURPLE_GIFT_BOX.get().defaultBlockState()));
        }
    }

    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void open(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getHand() != InteractionHand.MAIN_HAND
                || !e.getPos().equals(shown.get(p)) || !e.getPos().equals(site(p))
                || !PortEntities.canInteractWithBlock(p, e.getPos(),0)) return;
        var target = Vec3.atCenterOf(e.getPos());
        if (p.level().clip(new ClipContext(p.getEyePosition(),target,ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE,p)).getType() != HitResult.Type.MISS) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        if (consume(p)) {
            shown.remove(p);
            p.connection.send(new ClientboundBlockUpdatePacket(p.level(), e.getPos()));
        }
    }
}
