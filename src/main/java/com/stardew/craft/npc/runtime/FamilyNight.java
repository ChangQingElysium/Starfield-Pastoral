package com.stardew.craft.npc.runtime;

import com.stardew.craft.api.v1.npc.StardewNpcProfiles;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.farm.FarmhouseRenovation;
import com.stardew.craft.farm.FarmhouseUpgrades;
import com.stardew.craft.farm.SpouseResidence;
import com.stardew.craft.npc.runtime.HouseholdChildren.Birth;
import com.stardew.craft.npc.runtime.HouseholdChildren.Stage;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.player.PlayerDisplayName;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.util.StardewDeterministicRandom;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

public final class FamilyNight {
    private FamilyNight() {}

    private static List<SpouseResidence> homes(ServerLevel level, UUID owner) {
        var farms = FarmInstanceRegistry.get(level.getServer());
        return farms.getFarmsForPlayer(owner).stream()
                .filter(farm -> !farms.getPendingDebugFarmDeletions().contains(farm.getInstanceId()))
                .map(farm -> SpouseResidence.ofResident(level, farm, owner)).filter(java.util.Objects::nonNull)
                .sorted(Comparator.comparing(SpouseResidence::id)).toList();
    }

    /** Stats.checkForFullHouseAchievement counts the married farmer's own household. */
    static void checkFullHouse(ServerPlayer player) {
        var valley = player.server.getLevel(ModDimensions.STARDEW_VALLEY);
        if (valley == null) return;
        var relations = NpcFriendshipDataManager.get(valley);
        String partner = relations.marriedPartnerKey(player.getUUID());
        if (partner == null) return;
        var family = HouseholdChildren.get(player.server);
        boolean qualifies;
        if (relations.farmers().commitment(player.getUUID()) != null) {
            qualifies = homes(valley,player.getUUID()).stream().anyMatch(home -> family.children(home.id()).size() >= 2);
        } else {
            var home = SpouseResidence.of(valley,partner);
            qualifies = home != null && family.children(home.id()).size() >= 2;
        }
        if (qualifies) {
            var achievement = player.server.getAdvancements().getAdvancement(new net.minecraft.resources.ResourceLocation(
                    "stardewcraft","adventure/full_house"));
            if (achievement != null) player.getAdvancements().award(achievement,"family");
        }
    }

    private static boolean crib(ServerLevel level, SpouseResidence home) {
        var upgrades = FarmhouseUpgrades.get(level.getServer());
        return home != null && (home.cabin() == null ? upgrades.tier(home.id()) >= 2
                && !FarmhouseRenovation.CRIB.installed(upgrades.renovations(home.id()))
                : home.cabin().tier() >= 2 && !FarmhouseRenovation.CRIB.installed(home.cabin().flags()));
    }

    private static boolean in(ServerPlayer player, ServerLevel level, SpouseResidence home) {
        return player != null && home != null && player.level() == level && home.contains(player.blockPosition());
    }

    private static boolean stillTogether(ServerLevel level, Birth birth) {
        var data = NpcFriendshipDataManager.get(level);
        String partner = birth.otherFarmer() == null ? birth.npc() : birth.otherFarmer().toString();
        return partner.equals(data.marriedPartnerKey(birth.farmer())) && !data.filedForDivorce(birth.farmer())
                && (birth.otherFarmer() == null || !data.filedForDivorce(birth.otherFarmer()));
    }

    private static boolean male(UUID player) { return PlayerDataManager.getPlayerData(player).isMale(); }

    static boolean npcMale(String npc) {
        return StardewNpcProfiles.resolve(npc).map(p -> p.profile().gender() == 0).orElse(false);
    }

    public static boolean occupiesNight(MinecraftServer server, UUID player, int day) {
        return HouseholdChildren.get(server).births.values().stream().anyMatch(b ->
                b.parent(player) && b.stage() != Stage.EXPECTING && b.day() <= day);
    }

    /** Capture the house shared that night before the individual wake-up warps run. */
    public static void overnight(ServerLevel valley, int day) {
        boolean wedding = valley.getServer().getPlayerList().getPlayers().stream().anyMatch(NpcMarriage::weddingDue);
        overnight(valley,day,wedding,java.util.Set.of());
    }

    public static void overnight(ServerLevel valley, int day, boolean wedding, java.util.Set<UUID> nightSceneViewers) {
        var server = valley.getServer();
        var family = HouseholdChildren.get(server);
        var friends = NpcFriendshipDataManager.get(valley);
        var players = server.getPlayerList().getPlayers().stream().sorted(Comparator.comparing(ServerPlayer::getUUID)).toList();
        for (var b : List.copyOf(family.births.values())) {
            if (b.stage() == Stage.NAMING || b.stage() == Stage.CHOOSING_NAME) continue;
            if (!stillTogether(valley,b) || b.stage() != Stage.EXPECTING && b.day() < day) {
                if (b.stage() == Stage.ASK || b.stage() == Stage.ASK_PARTNER)
                    closeQuestion(server,b,Component.empty(),Component.empty());
                family.remove(b.id());
            } else if (!wedding && b.stage() == Stage.EXPECTING && b.day() <= day) {
                if (nightSceneViewers.contains(b.farmer()) || b.otherFarmer() != null && nightSceneViewers.contains(b.otherFarmer())) continue;
                var online = server.getPlayerList();
                var spouse = b.otherFarmer() == null ? null : online.getPlayer(b.otherFarmer());
                deliver(valley,family,b,day,online.getPlayer(b.farmer()),spouse);
            }
        }
        if (wedding) return;
        for (var player : players) {
            var id = player.getUUID();
            if (nightSceneViewers.contains(id) || player.level() != valley || friends.filedForDivorce(id)
                    || family.births.values().stream().anyMatch(b -> b.parent(id))) continue;
            var partner = friends.marriedPartnerKey(id);
            if (partner == null) continue;
            var roll = StardewDeterministicRandom.createFromDoubles(day, valley.getSeed()/2L, 470124797,
                    id.getLeastSignificantBits(), 0);
            if (roll.nextDouble() >= .05) continue;
            var pair = friends.farmers().commitment(id);
            UUID other = null;
            SpouseResidence home;
            boolean adoption;
            if (pair == null) {
                var state = friends.get(id,partner);
                if (state.isRoommate() || state.points() < 2500 || day - state.weddingDay() < 7) continue;
                var runtime = NpcRuntimeDataManager.get(valley).states().get(partner);
                if (runtime != null && runtime.isHiddenOnDay(day)) continue;
                home = SpouseResidence.of(valley,partner);
                if (!in(player,valley,home)) continue;
                adoption = male(id) == npcMale(partner);
            } else {
                other = pair.other(id);
                var spouse = server.getPlayerList().getPlayer(other);
                if (spouse == null || nightSceneViewers.contains(other) || friends.filedForDivorce(other)) continue;
                home = java.util.stream.Stream.concat(homes(valley,id).stream(), homes(valley,other).stream())
                        .filter(h -> in(player,valley,h) && in(spouse,valley,h)).findFirst().orElse(null);
                adoption = male(id) == male(other);
            }
            if (!crib(valley,home) || !family.space(home.id(),day) || family.cribInUse(home.id(),day)) continue;
            family.put(new Birth(UUID.randomUUID(),id,other,other == null ? partner : "",home.id(),id,day,Stage.ASK,adoption,false));
        }
    }

    static void deliver(ServerLevel level, HouseholdChildren family, Birth birth, int day, ServerPlayer primary, ServerPlayer spouse) {
        if (primary == null) return;
        UUID residence;
        UUID naming = birth.farmer();
        int seedDay = day;
        if (birth.otherFarmer() != null) {
            if (spouse == null) return;
            var home = chooseDeliveryHome(level,family,primary,spouse);
            if (home == null) return;
            residence = home.id();
            var pair = NpcFriendshipDataManager.get(level).farmers().between(primary.getUUID(),spouse.getUUID());
            if (pair == null || !pair.married()) return;
            naming = family.children(residence).size() % 2 == 0 ? pair.recipient() : pair.proposer();
            // PlayerCoupleBirthingEvent uses zero-based WorldDate.TotalDays. BirthingEvent uses Stats.DaysPlayed.
            seedDay = day - 1;
        } else {
            var home = npcBirthHome(level,birth);
            if (home == null) return;
            residence = home.id();
        }
        var kids = family.children(residence);
        boolean boy = kids.isEmpty() ? StardewDeterministicRandom.createFromDoubles(level.getSeed(),seedDay,0,0,0).nextDouble() < .5
                : !com.stardew.craft.port.PortJava.getFirst(kids).boy();
        boolean partnerMale = spouse == null ? npcMale(birth.npc()) : male(spouse.getUUID());
        family.put(birth.delivery(residence,naming,day,boy,male(primary.getUUID()) == partnerMale));
    }

    private static SpouseResidence npcBirthHome(ServerLevel level, Birth birth) {
        var farm = NpcFriendshipDataManager.get(level).marriageFarm(level,birth.farmer(),birth.npc());
        return SpouseResidence.ofResident(level,farm,birth.farmer());
    }

    private static SpouseResidence chooseDeliveryHome(ServerLevel level, HouseholdChildren family, ServerPlayer primary, ServerPlayer spouse) {
        SpouseResidence firstSuitable = null;
        var parents = java.util.stream.Stream.of(primary,spouse).sorted(Comparator.comparing(ServerPlayer::getUUID)).toList();
        for (var owner : parents) {
            for (var home : homes(level,owner.getUUID())) {
                int tier = home.cabin() == null ? FarmhouseUpgrades.get(level.getServer()).tier(home.id()) : home.cabin().tier();
                if (tier < 2 || family.children(home.id()).size() >= 2) continue;
                if (in(owner,level,home)) return home;
                if (firstSuitable == null) firstSuitable = home;
            }
        }
        if (firstSuitable != null) return firstSuitable;
        // Base game falls back to the farmer's current farmhouse. Distinct MC farms are separate saves.
        if (primary.level() != level) return null;
        var pos = primary.blockPosition();
        var farm = com.stardew.craft.farm.FarmhouseInterior.farmAt(level,pos);
        if (farm == null || (!farm.isFarmer(primary.getUUID()) && !farm.isFarmer(spouse.getUUID()))) return null;
        return SpouseResidence.interiorAt(level,farm,pos);
    }

    static Component label(String key, Object... args) {
        return Component.translatable("stardewcraft.family.child." + key, args);
    }

    private static Component partner(ServerPlayer viewer, Birth b) {
        if (b.otherFarmer() == null) return Component.translatable("entity.stardewcraft.npc." + b.npc());
        var id = b.farmer().equals(viewer.getUUID()) ? b.otherFarmer() : b.farmer();
        return Component.literal(PlayerDisplayName.get(viewer.server,id));
    }

    private static Component birthIntro(ServerPlayer viewer,boolean adoption,boolean boy,Component spouse) {
        var term = label(boy ? "ChildTerm_Male" : "ChildTerm_Female");
        if (adoption) return label("BirthMessage_Adoption",term);
        return male(viewer.getUUID()) ? label("BirthMessage_SpouseMother",term,spouse) : label("BirthMessage_PlayerMother",term);
    }

    static void showNotice(ServerPlayer viewer,HouseholdChildren.ArrivalNotice notice) {
        var spouse = Component.literal(PlayerDisplayName.get(viewer.server,notice.namer()));
        FamilyNightWindow.birth(viewer,notice.id(),notice.boy(),birthIntro(viewer,notice.adoption(),notice.boy(),spouse),notice.namer(),true);
    }

    static void show(ServerPlayer player, Birth b) {
        if (b.stage() == Stage.EXPECTING) return;
        var id = player.getUUID();
        if (b.stage() == Stage.CHOOSING_NAME) {
            if (id.equals(b.namingParent())) FamilyNightWindow.resumeNaming(player,b);
        } else if (b.stage() == Stage.NAMING) {
            if (id.equals(b.namingParent())) FamilyNightWindow.birth(player,b.id(),b.boy(),
                    birthIntro(player,b.adoption(),b.boy(),partner(player,b)),b.namingParent(),b.otherFarmer() != null);
        } else if (b.stage() == Stage.ASK && b.farmer().equals(id)) {
            String key = b.otherFarmer() == null ? "HaveBabyQuestion" : "HavePlayerBabyQuestion";
            var who = b.otherFarmer() == null ? Component.literal(PlayerDisplayName.get(player)) : partner(player,b);
            FamilyNightWindow.question(player,b,label(key + (b.adoption() ? "_Adoption" : ""),who));
        } else if (b.stage() == Stage.ASK_PARTNER) {
            if (id.equals(b.farmer())) FamilyNightWindow.proposal(player,b,true,
                    Component.translatable("message.stardewcraft.festival.flower_dance.proposal_pending"));
            else {
                var key = (b.adoption() ? "AskedToAdoptBaby_" : "AskedToHaveBaby_") + (male(b.farmer()) ? "Male" : "Female");
                FamilyNightWindow.proposal(player,b,false,label(key,partner(player,b)));
            }
        }
    }

    static void readArrival(ServerPlayer player, UUID token) {
        var level = player.server.getLevel(ModDimensions.STARDEW_VALLEY);
        if (level == null) return;
        var family = HouseholdChildren.get(player.server);
        if (!family.beginCoupleNaming(token,player.getUUID())) {
            var current = family.births.get(token);
            if (current == null || current.stage() != Stage.CHOOSING_NAME || !current.namingParent().equals(player.getUUID()))
                FamilyNightWindow.closeBirth(player,token);
            return;
        }
        var birth = family.births.get(token);
        CribInfant.arrive(level,birth.home(),StardewTimeManager.get().getAbsoluteDay());
        checkFullHouse(player);
        ChildSocialOverview.householdChanged(player.server);
        FamilyNightWindow.resumeNaming(player,birth);
    }

    static void answer(ServerPlayer player, UUID token, boolean yes, String name) {
        var level = player.server.getLevel(ModDimensions.STARDEW_VALLEY);
        if (level == null) return;
        var family = HouseholdChildren.get(player.server);
        var id = player.getUUID();
        if (!yes && name.isEmpty() && family.readNotice(token,id)) return;
        var b = family.births.get(token);
        if (b == null || !b.parent(id)) {
            if (yes && !name.isEmpty()) FamilyNightWindow.closeBirth(player,token);
            return;
        }
        if (b.stage() == Stage.NAMING || b.stage() == Stage.CHOOSING_NAME) {
            if (!yes || name.isEmpty() || !id.equals(b.namingParent())) return;
            // The player may have lost the old address while the naming screen was disconnected.
            if (b.otherFarmer() == null && homes(level,id).stream().noneMatch(home -> home.id().equals(b.home()))) {
                var home = npcBirthHome(level,b);
                if (home == null) {
                    family.put(b.advance(Stage.EXPECTING,b.day()));
                    FamilyNightWindow.closeBirth(player,token);
                    return;
                }
                family.put(b.inHome(home.id()));
            }
            var child = family.name(token,id,name,StardewTimeManager.get().getAbsoluteDay());
            if (child != null) {
                if (level.getEntity(token) instanceof CribInfant baby)
                    baby.setCustomName(Component.literal(child.name()));
                checkFullHouse(player);
                if (b.otherFarmer() != null) {
                    UUID other = player.getUUID().equals(b.farmer()) ? b.otherFarmer() : b.farmer();
                    var spouse = player.server.getPlayerList().getPlayer(other);
                    if (spouse != null) checkFullHouse(spouse);
                } else {
                    homes(level,id).stream().filter(home -> home.id().equals(child.home())).findFirst()
                            .flatMap(home -> com.stardew.craft.farm.FarmhouseInterior.afterBirth(player,level,home))
                            .ifPresent(feet -> {
                                player.teleportTo(level,feet.x,feet.y,feet.z,player.getYRot(),player.getXRot());
                                player.fallDistance = 0;
                            });
                }
                ChildSocialOverview.householdChanged(player.server);
                String sex = child.boy() ? "Male" : "Female";
                var message = label("Arrival_"+sex, PlayerDisplayName.get(player), partner(player,b), child.name());
                for (var member : player.server.getPlayerList().getPlayers())
                    if (child.announcesTo(player.server,member.getUUID())) member.sendSystemMessage(message);
                FamilyNightWindow.closeBirth(player,token);
            }
            return;
        }
        if (b.stage() == Stage.ASK_PARTNER && id.equals(b.otherFarmer()) && name.isEmpty()) {
            answerProposal(player,token,yes ? FarmerProposalWindow.Reply.ACCEPT : FarmerProposalWindow.Reply.DECLINE);
            return;
        }
        if (!name.isEmpty() || !stillTogether(level,b) || b.day() != StardewTimeManager.get().getAbsoluteDay()) return;
        if (b.stage() != Stage.ASK || !id.equals(b.farmer())) return;
        if (!yes) { family.remove(token); return; }
        if (b.otherFarmer() != null) {
            var other = player.server.getPlayerList().getPlayer(b.otherFarmer());
            if (other == null) { family.remove(token); return; }
            family.put(b.advance(Stage.ASK_PARTNER,b.day()));
            return;
        }
        if (homes(level,b.farmer()).stream().noneMatch(h -> h.id().equals(b.home()) && crib(level,h))
                || !family.space(b.home(),b.day())) {
            family.remove(token); return;
        }
        family.put(b.advance(Stage.EXPECTING,b.day()+14));
    }

    static boolean answerProposal(ServerPlayer player, UUID token, FarmerProposalWindow.Reply reply) {
        var server = player.server;
        var family = HouseholdChildren.get(server);
        var b = family.births.get(token);
        if (b == null || b.stage() != Stage.ASK_PARTNER || !b.parent(player.getUUID())) return false;
        boolean sender = player.getUUID().equals(b.farmer());
        boolean accept = reply == FarmerProposalWindow.Reply.ACCEPT;
        if (sender && accept) return true;
        var first = server.getPlayerList().getPlayer(b.farmer());
        var second = server.getPlayerList().getPlayer(b.otherFarmer());
        var level = server.getLevel(ModDimensions.STARDEW_VALLEY);
        Component toSender = Component.empty(), toPartner = Component.empty();
        if (level == null || first == null || second == null || !stillTogether(level,b)
                || b.day() != StardewTimeManager.get().getAbsoluteDay()) {
            family.remove(token);
        } else if (sender) {
            family.remove(token);
            toPartner = Component.translatable("stardewcraft.family.proposal_withdrawn",PlayerDisplayName.get(first));
        } else {
            var key = (b.adoption() ? "AskedToAdoptBaby_" : "AskedToHaveBaby_") + (accept ? "Accepted_" : "Rejected_")
                    + (male(b.otherFarmer()) ? "Male" : "Female");
            toSender = label(key,PlayerDisplayName.get(second));
            if (accept) {
                family.put(b.advance(Stage.EXPECTING,b.day()+14));
                com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingEntityAndSelf(second,
                        new com.stardew.craft.network.payload.EmoteBroadcastPayload(second.getId(),20));
            } else family.remove(token);
        }
        closeQuestion(server,b,toSender,toPartner);
        return true;
    }

    static void left(ServerPlayer player) {
        var family = HouseholdChildren.get(player.server);
        for (var b : List.copyOf(family.births.values())) {
            if (b.otherFarmer() == null || !b.parent(player.getUUID()) || b.stage() != Stage.ASK && b.stage() != Stage.ASK_PARTNER) continue;
            family.remove(b.id());
            var other = b.farmer().equals(player.getUUID()) ? b.otherFarmer() : b.farmer();
            FamilyNightWindow.endQuestion(player.server.getPlayerList().getPlayer(other),b.id(),Component.empty());
        }
    }

    private static void closeQuestion(net.minecraft.server.MinecraftServer server, Birth b, Component first, Component second) {
        var players = server.getPlayerList();
        FamilyNightWindow.endQuestion(players.getPlayer(b.farmer()),b.id(),first);
        if (b.otherFarmer() != null) FamilyNightWindow.endQuestion(players.getPlayer(b.otherFarmer()),b.id(),second);
    }
}
