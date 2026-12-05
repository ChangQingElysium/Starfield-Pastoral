package com.stardew.craft.npc.runtime;

import com.stardew.craft.farm.FarmhouseExteriorGameTests;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.farm.FarmhouseRenovation;
import com.stardew.craft.festival.FestivalMapOverlayPhase;
import com.stardew.craft.festival.FestivalWorldData;
import com.stardew.craft.interior.door.TownDoorDefinitions;
import com.stardew.craft.interior.door.TownDoorNetwork;
import com.stardew.craft.interior.door.TownDoorRuntime;
import com.stardew.craft.network.payload.NpcSpeechBubblePayload;
import com.stardew.craft.shop.ShopHoursService;
import com.stardew.craft.time.StardewTimeManager;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.contents.TranslatableContents;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_farmhouse_exterior")
@PrefixGameTestTemplate(false)
public final class TownVisitGameTest {
    @GameTest(batch="maru_town_visit",templateNamespace="stardewcraft_farmhouse_exterior", template="empty", timeoutTicks=1200)
    public static void townVisitThroughPublicDoors(GameTestHelper h) {
        var level = h.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        var rooms = TownDoorDefinitions.ALL.stream().filter(d -> List.of("clinic", "leah_cottage", "elliott_cabin").contains(d.name())).toList();
        var chunks = new HashSet<ChunkPos>();
        for (var room : rooms) {
            for (var pos : List.of(com.stardew.craft.port.PortJava.getFirst(room.insideDoors()), com.stardew.craft.port.PortJava.getFirst(room.outsideDoors())))
                ChunkPos.rangeClosed(new ChunkPos(pos), 1).forEach(chunks::add);
        }
        h.startSequence().thenWaitUntil(() -> FarmhouseExteriorGameTests.awaitChunkWork(h, FarmhouseRenovation.prepareSite(level,chunks), "Load the town"))
                .thenExecute(() -> {
            var clock = StardewTimeManager.get();
            int day = clock.getCurrentDay(), time = clock.getCurrentTime(), season = clock.getCurrentSeason();
            var mail = new ArrayList<CustomPacketPayload>();
            var otherMail = new ArrayList<CustomPacketPayload>();
            var visitor = MarriageHouseholdGameTests.recordingPlayer(level, UUID.randomUUID(), "Farmer", mail::add);
            var neighbor = MarriageHouseholdGameTests.recordingPlayer(level, UUID.randomUUID(), "Neighbor", otherMail::add);
            var relationships = NpcFriendshipDataManager.get(level);
            visitor.setPos(13.5,65,-8);
            neighbor.setPos(16.5,65,-8);
            com.stardew.craft.player.PlayerDataManager.getPlayerData(visitor).setProfile("Rowan","Rain",0);
            level.addNewPlayer(visitor);
            level.addNewPlayer(neighbor);
            try {
                clock.setCurrentDay(2);
                clock.setCurrentSeason(0);
                clock.setCurrentTime(720);
                int sequence = 0;
                for (var door : rooms) {
                    String resident = switch (door.name()) { case "clinic" -> "maru"; case "leah_cottage" -> "leah"; default -> "elliott"; };
                    var npc = NpcSpawnManager.getTrackedNpc(level, resident);
                    boolean added = npc == null;
                    if (added) {
                        npc = ModEntities.STARDEW_NPC.get().create(level);
                        npc.setNpcId(resident);
                        npc.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(com.stardew.craft.port.PortJava.getFirst(door.insideDoors())).add(0,0,-3));
                        h.assertTrue(level.addFreshEntity(npc), "Place resident " + resident);
                    }
                    var original = npc.position();
                    var location = switch (resident) {
                        case "maru" -> new BlockPos(10,43,-16);
                        case "leah" -> new BlockPos(-82,38,49);
                        default -> new BlockPos(78,45,99);
                    };
                    try {
                        npc.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(location));
                        var state = relationships.getOrCreate(visitor.getUUID(), resident);
                        if (!resident.equals("maru")) {
                            state.addPoints(499, 3500);
                            h.assertTrue(ShopHoursService.closedPortalReason(visitor,door.enterTarget()) != null, "499 points");
                            state.addPoints(1, 3500);
                            h.assertTrue(ShopHoursService.closedPortalReason(visitor,door.enterTarget()) == null, "Two hearts");
                            clock.setCurrentTime(1080);
                            h.assertTrue(ShopHoursService.closedPortalReason(visitor,door.enterTarget()) != null, "18:00 closed");
                            clock.setCurrentTime(720);
                        }
                        visitor.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(com.stardew.craft.port.PortJava.getFirst(door.outsideDoors())));
                        neighbor.setPos(visitor.position().add(1,0,0));
                        TownDoorRuntime.handleLegacyInteraction(visitor, door.enterTarget());
                        var doorway = mail.stream().filter(TownDoorNetwork.State.class::isInstance)
                                .map(TownDoorNetwork.State.class::cast).flatMap(p -> p.doors().stream())
                                .filter(d -> d.id() == door.id() && d.open() && d.enter()).reduce((a,b) -> b).orElseThrow();
                        if (!resident.equals("maru")) {
                            var link = doorway.connection();
                            var center = link.origin(true).add(0,-link.halfHeight(),0);
                            var delta = link.direction(true).scale(.32);
                            var before = center.subtract(delta);
                            neighbor.setPos(before);
                            otherMail.clear();
                            TownDoorRuntime.cross(neighbor, new TownDoorNetwork.Cross(++sequence,door.id(),doorway.revision(),true,before,center.add(delta)));
                            h.assertTrue(otherMail.stream().anyMatch(p -> p instanceof TownDoorNetwork.Ack ack && !ack.accepted()),
                                    "The open door still checks the neighbor's friendship");
                            var neighborData = com.stardew.craft.player.PlayerDataManager.getPlayerData(neighbor);
                            neighborData.addMailFlag("HasTownKey");
                            clock.setCurrentTime(540);
                            h.assertTrue(ShopHoursService.closedPortalReason(neighbor,door.enterTarget()) != null, "Key alone cannot replace friendship");
                            clock.setCurrentSeason(3);
                            h.assertTrue(ShopHoursService.closedPortalReason(neighbor,door.enterTarget()) == null, "Winter and key allow early entry");
                            neighborData.removeMailFlag("HasTownKey");
                            clock.setCurrentTime(600);
                            h.assertTrue(ShopHoursService.closedPortalReason(neighbor,door.enterTarget()) == null, "Winter opens at 10:00 below two hearts");
                            clock.setCurrentSeason(0);
                            clock.setCurrentTime(720);
                        }
                        var seen = new HashSet<String>();
                        boolean quiet = false;
                        for (int i=0; i<150; i++) {
                            var greeting = cross(h,visitor,mail,doorway,++sequence,true);
                            if (greeting == null) {
                                h.assertTrue(resident.equals("maru"), "Cottage always greets");
                                quiet = true;
                            } else {
                                h.assertTrue(greeting.entityId() == npc.getId() && greeting.duration() == 60
                                        && greeting.text().getStyle().getColor() == null, "Ordinary visitor speech");
                                var line = (TranslatableContents)greeting.text().getContents();
                                seen.add(line.getKey());
                                if (!resident.equals("maru") && line.getKey().endsWith(".3"))
                                    h.assertTrue(line.getArgs()[0].equals("Rowan"), "Use the visitor name");
                            }
                            h.assertTrue(cross(h,visitor,mail,doorway,++sequence,false)==null,"Exit is silent");
                            if (seen.size() == (resident.equals("maru") ? 5 : 3) && (!resident.equals("maru") || quiet)) break;
                        }
                        h.assertTrue(seen.size() == (resident.equals("maru") ? 5 : 3), "Every greeting");
                        if (resident.equals("maru")) {
                            h.assertTrue(quiet, "A clinic visit can be silent");
                            state.addPoints(3500,3500);
                            h.assertTrue(relationships.engage(visitor.getUUID(),"maru",2,UUID.randomUUID()), "Engaged to Maru");
                            for (boolean married : List.of(false,true)) {
                                if (married) h.assertTrue(relationships.finishWedding(visitor.getUUID(),2), "Married to Maru");
                                NpcSpeechBubblePayload spouse = null;
                                for (int i=0; i<64 && spouse==null; i++) spouse = cross(h,visitor,mail,doorway,++sequence,true);
                                h.assertTrue(spouse != null && ((TranslatableContents)spouse.text().getContents()).getKey().endsWith(".spouse")
                                        && spouse.text().getStyle().getColor().getValue()==0xFF0000, "Red greeting from engagement onwards");
                            }
                        }
                        state.divorce();
                        clock.setCurrentSeason(3);
                        for (int i=0; i<12; i++)
                            h.assertTrue(cross(h,visitor,mail,doorway,++sequence,true)==null,"Divorced visitor");
                        relationships.clearPlayer(visitor.getUUID());
                        npc.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(com.stardew.craft.port.PortJava.getFirst(door.outsideDoors())).add(4,0,0));
                        for (int i=0; i<12; i++)
                            h.assertTrue(cross(h,visitor,mail,doorway,++sequence,true)==null,"Absent resident");
                        h.assertFalse(otherMail.stream().anyMatch(NpcSpeechBubblePayload.class::isInstance),"No bystander bubble");
                        StardewCraft.LOGGER.info("[TOWN-VISIT] {}: {} ordinary lines, absent, divorced, exit and bystander checked", resident, seen.size());
                        clock.setCurrentSeason(0);
                    } finally {
                        if (added) npc.discard(); else npc.setPos(original);
                    }
                }
                clock.setCurrentSeason(3);
                clock.setCurrentDay(15);
                clock.setCurrentTime(1140);
                var nightMarket = com.stardew.craft.festival.FestivalService.getPassiveFestivalToday("NightMarket").orElseThrow();
                var storage = level.getServer().overworld().getDataStorage();
                var previous = FestivalWorldData.get(level);
                var marketVisit = new FestivalWorldData();
                storage.set("stardew_festival_world", marketVisit);
                try {
                    com.stardew.craft.player.PlayerDataManager.getPlayerData(visitor).addMailFlag("HasTownKey");
                    h.assertTrue(ShopHoursService.closedPortalReason(visitor,"elliott_cabin_enter") == null,
                            "The town key opens the beach cabin before the night market");
                    marketVisit.getOrCreateOverlayState(nightMarket.mapOverlayId()).begin(
                            nightMarket.id(),clock.getCurrentYear(),3,15,FestivalMapOverlayPhase.APPLIED);
                    h.assertTrue(ShopHoursService.closedPortalReason(visitor,"elliott_cabin_enter") != null
                            && ShopHoursService.closedPortalReason(visitor,"leah_cottage_enter") == null,
                            "Night market disables the town key on the beach only");
                } finally {
                    storage.set("stardew_festival_world", previous);
                }
                StardewCraft.LOGGER.info("[TOWN-VISIT] All three doorways, red engagement and marriage text, winter and night market key passed");
            } finally {
                visitor.discard();
                neighbor.discard();
                relationships.clearPlayer(visitor.getUUID());
                clock.setCurrentDay(day); clock.setCurrentTime(time); clock.setCurrentSeason(season);
            }
        }).thenSucceed();
    }

    private static NpcSpeechBubblePayload cross(GameTestHelper h, ServerPlayer player, List<CustomPacketPayload> packets,
                                                TownDoorNetwork.DoorState door, int sequence, boolean entering) {
        var link = door.connection();
        var center = link.origin(entering).add(0,-link.halfHeight(),0);
        var step = link.direction(entering).scale(.32);
        var before = center.subtract(step);
        player.setPos(before);
        packets.clear();
        TownDoorRuntime.cross(player, new TownDoorNetwork.Cross(sequence,door.id(),door.revision(),entering,before,center.add(step)));
        h.assertTrue(packets.stream().anyMatch(p -> p instanceof TownDoorNetwork.Ack a && a.accepted()),
                "Cross physical door " + door.id() + ", entering " + entering);
        return packets.stream().filter(NpcSpeechBubblePayload.class::isInstance).map(NpcSpeechBubblePayload.class::cast)
                .reduce((a,b) -> { throw new AssertionError("Duplicate greeting"); }).orElse(null);
    }
}
