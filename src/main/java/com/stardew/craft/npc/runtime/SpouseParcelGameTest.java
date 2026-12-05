package com.stardew.craft.npc.runtime;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.building.runtime.MainFarmhouse;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.farm.FarmhouseExteriorGameTests;
import com.stardew.craft.farm.FarmhouseInterior;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.farm.FarmType;
import com.stardew.craft.farm.SpouseResidence;
import com.stardew.craft.player.PlayerDataManager;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_farmhouse_exterior")
@PrefixGameTestTemplate(false)
public final class SpouseParcelGameTest {
    @GameTest(batch = "marriage_parcels_follow_each_resident", templateNamespace="stardewcraft_farmhouse_exterior",template="empty",timeoutTicks=2000)
    public static void marriageParcelsFollowEachResident(GameTestHelper h) {
        var level = h.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        var farms = FarmInstanceRegistry.get(level.getServer());
        var mainPackets = new ArrayList<ClientboundBlockUpdatePacket>();
        var cabinPackets = new ArrayList<ClientboundBlockUpdatePacket>();
        var owner = MarriageHouseholdGameTests.packetPlayer(level,UUID.randomUUID(),"MainResident", p -> {
            if (p instanceof ClientboundBlockUpdatePacket block) mainPackets.add(block);
        });
        var resident = MarriageHouseholdGameTests.packetPlayer(level,UUID.randomUUID(),"CabinResident", p -> {
            if (p instanceof ClientboundBlockUpdatePacket block) cabinPackets.add(block);
        });
        var farm = farms.createFarm(owner.getUUID(),"Market","Market",FarmType.STANDARD);
        var pairs = NpcFriendshipDataManager.get(level).farmers();
        try {
            var origin = FarmhouseInterior.origin(farm);
            farm.bindMainHouse(new MainFarmhouse(farm.getInstanceId(),origin.offset(9,40,9),origin,false));
            FarmhouseExteriorGameTests.furnishedLegacyCabin(h,level,farm,resident.getUUID());
            var main = FarmhouseInterior.position(farm,9,1,7);
            var cabin = SpouseResidence.ofResident(level,farm,resident.getUUID()).position(9,1,7);
            level.setBlockAndUpdate(main.below(),Blocks.OAK_PLANKS.defaultBlockState());
            level.setBlockAndUpdate(main,Blocks.AIR.defaultBlockState());
            h.assertTrue(pairs.engage(owner.getUUID(),resident.getUUID(),2) && pairs.finish(owner.getUUID(),2),"Marry farm residents");
            for (var place : List.of(main,cabin)) {
                boolean atMain = place.equals(main);
                var recipient = atMain ? owner : resident;
                var guest = atMain ? resident : owner;
                var entry = place;
                var visible = atMain ? mainPackets : cabinPackets;
                var hidden = atMain ? cabinPackets : mainPackets;
                visible.clear();
                hidden.clear();
                for (var player : List.of(guest,recipient)) {
                    player.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(place.south()));
                    SpouseStardropParcel.update(new PlayerTickEvent.Post(player));
                }
                h.assertTrue(visible.stream().anyMatch(p -> p.getPos().equals(entry) && p.getBlockState().is(ModBlocks.WINTER_STAR_PURPLE_GIFT_BOX.get()))
                        && hidden.stream().noneMatch(p -> p.getBlockState().is(ModBlocks.WINTER_STAR_PURPLE_GIFT_BOX.get())) && level.isEmptyBlock(place),
                        "Only the resident connection gets the gift in the "+(atMain ? "main farmhouse" : "cabin"));
                if (atMain) {
                    // Furnish the occupied projection between the packet and the click.
                    var adjacent = place.east();
                    level.setBlockAndUpdate(adjacent.below(),Blocks.OAK_PLANKS.defaultBlockState());
                    level.setBlockAndUpdate(adjacent,Blocks.AIR.defaultBlockState());
                    level.setBlockAndUpdate(place,Blocks.BARREL.defaultBlockState());
                    h.assertTrue(!click(recipient,place),"Stale gift projection cannot claim through new furniture");
                    visible.clear();
                    SpouseStardropParcel.update(new PlayerTickEvent.Post(recipient));
                    h.assertTrue(visible.size()==2 && com.stardew.craft.port.PortJava.getFirst(visible).getPos().equals(place)
                            && com.stardew.craft.port.PortJava.getFirst(visible).getBlockState().is(Blocks.BARREL) && com.stardew.craft.port.PortJava.getLast(visible).getBlockState().is(ModBlocks.WINTER_STAR_PURPLE_GIFT_BOX.get()),
                            "Client receives the real furniture followed by the relocated gift");
                    place = com.stardew.craft.port.PortJava.getLast(visible).getPos();
                    recipient.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(place.south()));
                }
                var data = PlayerDataManager.getPlayerData(recipient);
                int before = data.getMaxEnergy();
                h.assertTrue(!click(guest,place) && data.getMaxEnergy()==before,"Visitor cannot open another household's parcel");
                h.assertTrue(click(recipient,place) && data.getMaxEnergy()==before+34 && data.hasMailFlag(SpouseStardropParcel.RECEIPT),
                        "Real right-click event consumes exactly one stardrop");
                h.assertTrue(com.stardew.craft.port.PortJava.getLast(visible).getPos().equals(place) && com.stardew.craft.port.PortJava.getLast(visible).getBlockState().isAir()
                        && !click(recipient,place) && data.getMaxEnergy()==before+34,"Clear private projection and reject duplicate clicks");
            }
            var returning = MarriageHouseholdGameTests.recordingPlayer(level,resident.getUUID(),"ReturningResident",p -> {});
            returning.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(cabin.south()));
            h.assertTrue(SpouseStardropParcel.site(returning)==null && !click(returning,cabin),"Reconnected claimant cannot claim again");
            h.assertTrue(level.getBlockState(main).is(Blocks.BARREL),"Resident keeps the furniture placed on the first gift spot");
            StardewCraft.LOGGER.info("[SPOUSE-PARCEL] Both residents received private block updates at their own doors; visitors denied, stale click rejected, barrel restored and gift relocated, 34 energy each, repeats and reconnect denied");
            h.succeed();
        } finally {
            pairs.divorce(owner.getUUID(),resident.getUUID());
            farms.deleteFarm(owner.getUUID());
        }
    }

    private static boolean click(ServerPlayer player, BlockPos pos) {
        var event = new PlayerInteractEvent.RightClickBlock(player,InteractionHand.MAIN_HAND,pos,
                new BlockHitResult(pos.getCenter(),Direction.SOUTH,pos,false));
        SpouseStardropParcel.open(event);
        return event.isCanceled();
    }
}
