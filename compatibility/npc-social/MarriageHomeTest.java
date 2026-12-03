package com.stardew.craft.npc.runtime;

import com.stardew.craft.farm.FarmInstance;
import com.stardew.craft.farm.FarmInstanceRegistry;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class MarriageHomeTest {
    private final UUID player = UUID.randomUUID();
    private final UUID west = UUID.randomUUID();
    private final UUID east = UUID.randomUUID();
    private final UUID visitorFarm = UUID.randomUUID();
    private final FarmInstanceRegistry farms = farms();
    private final Set<UUID> upgraded = new HashSet<>(Set.of(west, east, visitorFarm));
    private NpcFriendshipDataManager friends = new NpcFriendshipDataManager();

    private FarmInstanceRegistry farms() {
        var entries = new ListTag();
        entries.add(farm(west, player, 0, false));
        entries.add(farm(east, UUID.randomUUID(), 1, true));
        entries.add(farm(visitorFarm, UUID.randomUUID(), 2, false));
        var tag = new CompoundTag();
        tag.put("Instances", entries);
        return FarmInstanceRegistry.factory().deserializer().apply(tag, null);
    }

    private CompoundTag farm(UUID instanceId, UUID owner, int slot, boolean member) {
        var tag = new CompoundTag();
        tag.putUUID("OwnerUUID", owner);
        tag.putUUID("InstanceId", instanceId);
        tag.putInt("SlotIndex", slot);
        tag.putString("FarmType", "standard");
        if (member) {
            var members = new ListTag();
            var memberTag = new CompoundTag();
            memberTag.putUUID("UUID", player);
            members.add(memberTag);
            tag.put("Members", members);
        }
        return tag;
    }

    @Test
    void proposalReplacesOldGiftAndPreservesPersonalFollowUpsAcrossReload() throws Exception {
        var other = UUID.randomUUID();
        var topics = new NpcDialogueEventData();
        for (var npc : java.util.List.of("abigail","alex","elliott","emily","haley","harvey","leah","maru","penny","sam","sebastian","shane")) {
            var resource = "/data/stardewcraft/npc/dialogue/" + npc + ".json";
            com.google.gson.JsonObject sheet;
            try (var input = getClass().getResourceAsStream(resource)) {
                assertNotNull(input, resource);
                sheet = com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(input,
                        java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
            }
            for (int variant = 0; variant < 2; variant++) {
                topics.queueGiftDialogue(player,npc,"unfinished-gift");
                topics.queueDialogue(other,npc,"other-player");
                String line = NpcInteractionService.engagementDialogue(sheet,variant);
                topics.replaceCurrentDialogue(player,npc,line);
                assertEquals(line,topics.takeQueuedDialogue(player,npc));
                var part = com.stardew.craft.npc.data.NpcDialoguePart.parse(line);
                boolean single = npc.equals("maru") || variant == 1 && (npc.equals("alex") || npc.equals("shane"));
                String key = "stardewcraft.marriage." + npc + variant;
                assertEquals(key,single ? line : part.translationKey());
                topics = NpcDialogueEventData.load(topics.save(new CompoundTag(),null),null);
                if (!single) assertEquals(part.next().reference(),topics.takeQueuedDialogue(player,npc));
                assertTrue(topics.takeQueuedDialogue(player,npc).isEmpty());
                assertEquals("other-player",topics.takeQueuedDialogue(other,npc));
            }
        }
    }

    @Test
    void arrivalSelectsTheSpeakingParentsVariantBeforeInsertingTheBabyName() {
        String text = "父の台詞 {kid1}$h/母の台詞 {kid1}$s";
        for (boolean male : new boolean[]{true,false}) {
            var arrival = new com.stardew.craft.npc.data.HouseholdDialogueLine(
                    "stardewcraft.married.children.common.newchild_adoption.0",java.util.List.of("Jun/雪"),male);
            var received = com.stardew.craft.npc.data.HouseholdDialogueLine.parse(arrival.reference());
            assertEquals(male ? "父の台詞 Jun/雪$h" : "母の台詞 Jun/雪$s",received.display(received.speakerText(text)));
        }
        var regular = new com.stardew.craft.npc.data.HouseholdDialogueLine(
                "stardewcraft.married.children.common.onekid_0.0",java.util.List.of("true"));
        assertEquals(regular,com.stardew.craft.npc.data.HouseholdDialogueLine.parse(regular.reference()));
        assertEquals(text,regular.speakerText(text));
    }

    @Test
    void everyHouseholdHasMorningEveningAndRoomDialogueInEveryLanguage() throws Exception {
        var names = java.util.List.of("abigail","alex","elliott","emily","haley","harvey","leah",
                "maru","penny","sam","sebastian","shane","krobus");
        var locales = java.util.List.of("en_us","zh_cn","de_de","es_es","fr_fr","hu_hu",
                "it_it","ja_jp","ko_kr","pt_br","ru_ru","tr_tr");
        var pages = new HashSet<String>();
        for (var npc : names) {
            var rows = json("/data/stardewcraft/npc/dialogue/" + npc + ".json").getAsJsonObject("married_home");
            for (var key : java.util.List.of("Indoor_Day_1","Rainy_Day_3","Indoor_Night_4",
                    "Rainy_Night_5","spouseRoom_" + Character.toUpperCase(npc.charAt(0)) + npc.substring(1))) {
                assertTrue(rows.has(key), npc + " " + key);
            }
            for (var prefix : java.util.List.of("OneKid_", "TwoKids_"))
                for (int variant=0; variant<4; variant++)
                    assertTrue(rows.has(prefix + variant), npc + " " + prefix + variant);
            for (var row : rows.asMap().values()) {
                var v = row.getAsJsonObject();
                for (int i=0; i<v.get("parts").getAsInt(); i++) pages.add(v.get("text").getAsString() + "." + i);
            }
        }
        assertTrue(pages.size() >= 950);
        for (var locale : locales) {
            var translations = json("/assets/stardewcraft/lang/" + locale + ".json");
            for (String key : pages) {
                var line = translations.get(key);
                assertNotNull(line,locale + " " + key);
                String text = line.getAsString();
                assertFalse(text.isBlank() || text.contains("#$e#") || text.contains("$c .5#")
                        || text.matches(".*\\[\\d+[ \\d]*\\].*"),locale + " " + key);
            }
        }
    }

    private com.google.gson.JsonObject json(String path) throws java.io.IOException {
        try (var in = getClass().getResourceAsStream(path)) {
            assertNotNull(in,path);
            return com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(in,
                    java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    @Test
    void dinnerCantRepeatAfterReloadAndFarmersKissFromTheSide() {
        var state = friends.getOrCreate(player,"leah");
        assertEquals(0,state.nextHomePart(7,"Indoor_Night_0"));
        state.readHomePart(7,"Indoor_Night_0",1);
        friends = NpcFriendshipDataManager.load(friends.save(new CompoundTag(),null),null);
        state = friends.get(player,"leah");
        assertEquals(1,state.nextHomePart(7,"Indoor_Night_0"));
        assertEquals(-1,state.nextHomePart(7,"Rainy_Night_1"));
        assertEquals(-1,state.nextHomePart(6,"funReturn_Leah"));
        assertEquals(0,state.nextHomePart(8,"Indoor_Day_0"));
        assertTrue(FarmerKiss.withinReach(-.85,0,.1));
        assertFalse(FarmerKiss.withinReach(0,0,1));
        assertFalse(FarmerKiss.withinReach(.85,1,0));
    }

    @Test
    void farmersShareOneMarriageAndCanFileOrWithdrawAfterReload() {
        UUID partner = UUID.randomUUID();
        assertTrue(friends.farmers().date(player, partner));
        assertFalse(friends.farmers().date(partner, player));
        assertTrue(friends.farmers().engage(partner, player, 13));
        assertFalse(friends.farmers().engage(player, UUID.randomUUID(), 13));
        friends.getOrCreate(player, "penny").addPoints(2500, 2500);
        assertFalse(friends.engage(player, "penny", 13));
        friends = NpcFriendshipDataManager.load(friends.save(new CompoundTag(), null), null);
        assertEquals(partner, friends.farmers().commitment(player).proposer());
        assertFalse(friends.farmers().finish(player, 13));
        assertFalse(friends.farmers().finish(partner, 12));
        assertTrue(friends.farmers().finish(partner, 13));
        assertEquals(partner.toString(), friends.marriedPartnerKey(player));
        friends.fileDivorce(player, partner.toString());
        friends = NpcFriendshipDataManager.load(friends.save(new CompoundTag(), null), null);
        assertTrue(friends.filedForDivorce(player));
        assertTrue(friends.cancelDivorce(player));
        assertFalse(friends.cancelDivorce(player));
        assertFalse(friends.farmers().breakUp(player, partner));
        friends.farmers().divorce(player, partner);
        assertNull(friends.marriedPartnerKey(player));
        assertFalse(friends.hasCommitment(partner));
        assertTrue(friends.engage(player, "penny", 17));
        assertFalse(FarmerProposalService.eligible(friends, partner, player, FarmerProposalService.Offer.RING));
    }

    @Test
    void roommateDoesNotRequireDatingAndKeepsItsOwnStatusAcrossReload() {
        friends.getOrCreate(player, "krobus").addPoints(2500, 2500);
        assertTrue(friends.engage(player, "krobus", 10, east));
        friends = NpcFriendshipDataManager.load(friends.save(new CompoundTag(), null), null);
        assertFalse(friends.get(player, "krobus").isDating());
        assertTrue(friends.get(player, "krobus").isRoommate());
        assertFalse(friends.finishWedding(player, 9));
        assertTrue(friends.finishWedding(player, 10));
        friends.get(player, "krobus").divorce();
        assertFalse(friends.get(player, "krobus").isRoommate());
        assertFalse(friends.hasCommitment(player));
    }

    @Test
    void shrineForgetsOnlyThisFarmersNpcExesAndQueuesOneGreeting() {
        var other = UUID.randomUUID();
        friends.getOrCreate(player,"leah").divorce();
        friends.getOrCreate(player,"sam").divorce();
        friends.getOrCreate(other,"penny").divorce();
        friends.getOrCreate(player,"penny").addPoints(2000,2500);
        assertEquals(2,friends.forgetFormerSpouses(player));
        assertEquals(0,friends.forgetFormerSpouses(player));
        friends = NpcFriendshipDataManager.load(friends.save(new CompoundTag(),null),null);
        assertTrue(friends.get(other,"penny").isDivorced());
        assertEquals(2000,friends.get(player,"penny").points());
        for (var npc : java.util.List.of("leah","sam")) {
            var state = friends.get(player,npc);
            assertFalse(state.isDivorced());
            assertTrue(state.takeWipedGreeting());
            assertFalse(state.takeWipedGreeting());
            assertEquals(0,state.points());
        }
    }

    private void engage(UUID home) {
        friends.getOrCreate(player, "alex").addPoints(2500, 2500);
        assertTrue(friends.engage(player, "alex", 10, home));
    }

    private FarmInstance home(UUID request) {
        return friends.resolveMarriageFarm(player, "alex", request, farms, upgraded::contains);
    }

    @Test
    void boundFarmSurvivesChangingSelectedFarmAndReload() {
        engage(east);
        assertTrue(farms.selectFarm(player, west));
        assertEquals(west, farms.getFarmForPlayer(player).getInstanceId());
        assertEquals(east, home(null).getInstanceId());
        assertTrue(friends.finishWedding(player, 12));
        friends = NpcFriendshipDataManager.load(friends.save(new CompoundTag(), null), null);
        assertEquals(east, home(west).getInstanceId());
        assertEquals(12, friends.get(player, "alex").weddingDay());
    }

    @Test
    void ambiguousLegacyMarriageRequiresAnEligibleChoiceAndKeepsIt() {
        engage(null);
        assertTrue(friends.finishWedding(player, 10));
        assertNull(home(null));
        assertNull(home(visitorFarm));
        assertNull(friends.resolveMarriageFarm(player, "haley", west, farms, upgraded::contains));
        assertNull(friends.resolveMarriageFarm(UUID.randomUUID(), "alex", west, farms, upgraded::contains));
        assertEquals(east, home(east).getInstanceId());
        friends = NpcFriendshipDataManager.load(friends.save(new CompoundTag(), null), null);
        assertEquals(east, home(west).getInstanceId());
        assertEquals(player, friends.spouseOwner("alex"));
    }

    @Test
    void legacyRecordOnlyAutoRecoversWhenExactlyOneMemberHomeIsUpgraded() {
        engage(null);
        upgraded.remove(east);
        upgraded.remove(west);
        assertNull(home(null));
        assertNull(home(west));
        upgraded.add(east);
        assertEquals(east, home(null).getInstanceId());
    }

    @Test
    void lostFarmOrLostMembershipRequiresExplicitRecoveryEvenWithOneCandidate() {
        engage(east);
        assertTrue(farms.getFarmByInstanceId(east).removeMember(player));
        assertNull(home(null));
        assertNull(home(east));
        assertEquals(west, home(west).getInstanceId());
    }

    @Test
    void lostCabinWithRetainedMembershipWaitsForResidentAfterReload() {
        engage(east);
        assertTrue(friends.finishWedding(player, 10));
        upgraded.remove(east);
        friends = NpcFriendshipDataManager.load(friends.save(new CompoundTag(), null), null);
        assertNull(home(null));
        assertNull(home(east));
        assertNull(home(visitorFarm));
        assertEquals(player, friends.spouseOwner("alex"));
        assertEquals(west, home(west).getInstanceId());
        upgraded.add(east);
        assertEquals(west, home(east).getInstanceId());
    }

    @Test
    void deletedFarmCannotBeReplacedByAReusedSlotOrStaleChoice() {
        engage(UUID.randomUUID());
        assertNull(home(null));
        assertNull(home(visitorFarm));
        assertEquals(west, home(west).getInstanceId());
        friends.get(player, "alex").divorce();
        assertNull(home(east));
    }
}
