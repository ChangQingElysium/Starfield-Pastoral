package com.stardew.craft.npc.runtime;

import com.stardew.craft.port.PortItemData;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.network.payload.RequestNpcFriendshipOverviewPayload;
import com.stardew.craft.network.payload.SyncNpcFriendshipOverviewPayload;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.player.FarmerPortraitSkin;
import com.stardew.craft.player.PlayerStardewData;
import com.stardew.craft.item.ModItems;
import com.mojang.authlib.properties.Property;
import io.netty.buffer.Unpooled;
import com.stardew.craft.port.net.minecraft.core.component.DataComponents;
import com.stardew.craft.port.net.minecraft.network.RegistryFriendlyByteBuf;
import com.stardew.craft.port.net.minecraft.world.item.component.DyedItemColor;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_farmhouse_exterior")
@PrefixGameTestTemplate(false)
public final class MarriageSocialGameTests {
    @GameTest(batch = "social_page_shows_offline_marriages_and_roommates", templateNamespace = "stardewcraft_farmhouse_exterior", template = "empty")
    public static void socialPageShowsOfflineMarriagesAndRoommates(GameTestHelper h) throws ReflectiveOperationException {
        var level = h.getLevel();
        var friends = NpcFriendshipDataManager.get(level);
        var pairs = friends.farmers();
        var profiles = PlayerDataManager.get();
        var ids = java.util.stream.IntStream.range(0, 7).mapToObj(i -> UUID.randomUUID()).toList();
        var packets = new ArrayList<CustomPacketPayload>();
        var viewer = MarriageHouseholdGameTests.recordingPlayer(level, ids.get(0), "Reader", packets::add);
        var field = net.minecraft.server.players.PlayerList.class.getDeclaredField("players");
        field.setAccessible(true);
        @SuppressWarnings("unchecked")
        var online = (List<net.minecraft.server.level.ServerPlayer>) field.get(level.getServer().getPlayerList());
        try {
            for (int i = 0; i < 6; i++) profiles.getOrCreateData(ids.get(i)).setProfile("Farmer" + i, "Plums", i % 2);
            profiles.getOrCreateData(ids.get(6)); // Placeholder created without character customization.
            h.assertTrue(pairs.engage(ids.get(1), ids.get(2), 3) && pairs.finish(ids.get(1), 3), "Offline player couple");
            var household = friends.getOrCreate(ids.get(3), "elliott");
            household.addPoints(2500, 2749);
            h.assertTrue(friends.engage(ids.get(3), "elliott", 3) && friends.finishWedding(ids.get(3), 3), "NPC spouse");
            var roommate = friends.getOrCreate(ids.get(4), "krobus");
            roommate.addPoints(2500, 2749);
            h.assertTrue(friends.engage(ids.get(4), "krobus", 3) && friends.finishWedding(ids.get(4), 3), "Roommate");
            var former = friends.getOrCreate(viewer.getUUID(), "penny");
            former.divorce();
            RequestNpcFriendshipOverviewPayload.sendOverviewTo(viewer);
            var roster = farmers(packets);
            for (int i = 1; i <= 5; i++) {
                var expected = i <= 3 ? SocialRelationship.MARRIED_TO_OTHER : SocialRelationship.SINGLE;
                var id = ids.get(i);
                var row = roster.rows().stream().filter(r -> r.id().equals(id)).findFirst().orElseThrow();
                h.assertTrue(row.status() == expected && row.name().equals("Farmer" + i), "Offline character " + i + " is " + expected);
            }
            h.assertTrue(roster.rows().stream().noneMatch(r -> r.id().equals(viewer.getUUID()) || r.id().equals(ids.get(6))), "Viewer and incomplete profile omitted");
            h.assertTrue(npc(packets,"elliott") == SocialRelationship.MARRIED_TO_OTHER && npc(packets,"penny") == SocialRelationship.DIVORCED,
                    "View of another farmer's NPC spouse and own former spouse");

            packets.clear();
            var host = MarriageHouseholdGameTests.recordingPlayer(level, ids.get(4), "Farmer4", packets::add);
            RequestNpcFriendshipOverviewPayload.sendOverviewTo(host);
            h.assertTrue(npc(packets,"krobus") == SocialRelationship.HOUSEMATE, "Own roommate is identified");

            packets.clear();
            var partner = MarriageHouseholdGameTests.recordingPlayer(level, ids.get(1), "Farmer1", packets::add);
            RequestNpcFriendshipOverviewPayload.sendOverviewTo(partner);
            h.assertTrue(farmers(packets).rows().stream().anyMatch(r -> r.id().equals(ids.get(2)) && r.status() == SocialRelationship.MARRIED),
                    "Spouse sees own marriage after reopening");

            viewer.containerMenu = new com.stardew.craft.menu.StardewGameMenu(1, viewer.getInventory());
            online.add(viewer);
            packets.clear();
            friends.fileDivorce(ids.get(1), ids.get(2).toString());
            friends.settleDivorces(level);
            h.assertTrue(farmers(packets).rows().stream().anyMatch(r -> r.id().equals(ids.get(2)) && r.status() == SocialRelationship.SINGLE),
                    "Open observer menu updates when both former spouses are offline");
            packets.clear();
            RequestNpcFriendshipOverviewPayload.sendOverviewTo(partner);
            h.assertTrue(farmers(packets).rows().stream().anyMatch(r -> r.id().equals(ids.get(2)) && r.status() == SocialRelationship.DIVORCED),
                    "Former spouse sees divorce");
            packets.clear();
            RequestNpcFriendshipOverviewPayload.sendOverviewTo(viewer);
            h.assertTrue(farmers(packets).rows().stream().anyMatch(r -> r.id().equals(ids.get(2)) && r.status() == SocialRelationship.SINGLE),
                    "Third farmer sees the newly single farmer");
            StardewCraft.LOGGER.info("[MARRIAGE-SOCIAL] Passed public and private labels, offline roster, live observer update at overnight divorce, NPC spouse and Krobus roommate");
            h.succeed();
        } finally {
            online.remove(viewer);
            if (pairs.divorced(ids.get(1), ids.get(2))) pairs.date(ids.get(1), ids.get(2));
            pairs.breakUp(ids.get(1), ids.get(2));
            for (var id : ids) {
                friends.clearPlayer(id);
                profiles.removePlayerData(id);
            }
        }
    }

    @GameTest(batch = "offline_farmer_keeps_social_portrait", templateNamespace = "stardewcraft_farmhouse_exterior", template = "empty")
    public static void offlineFarmerKeepsSocialPortrait(GameTestHelper h) {
        var level = h.getLevel();
        var packets = new ArrayList<CustomPacketPayload>();
        var viewer = MarriageHouseholdGameTests.recordingPlayer(level, UUID.randomUUID(), "Viewer", packets::add);
        var id = UUID.randomUUID();
        var subject = MarriageHouseholdGameTests.recordingPlayer(level, id, "Portrait", ignored -> {});
        var profiles = PlayerDataManager.get();
        try {
            var data = profiles.getOrCreateData(id);
            data.setProfile("Portrait", "Plums", 1);
            subject.getGameProfile().getProperties().put("textures", new Property("textures", "textureData", "signature"));
            subject.getGameProfile().getProperties().put("unrelated", new Property("unrelated", "unrelatedData"));
            data.rememberPortraitSkin(subject);
            data.setWizardSkin("ari");
            var shirt = ModItems.DYEABLE_SAILOR_SHIRT.toStack();
            PortItemData.set(shirt, DataComponents.DYED_COLOR, new DyedItemColor(0x318db6, true));
            data.setEquippedShirtStack(shirt);
            data.setEquippedHatStack(ModItems.STRAW_HAT.toStack());
            data.setEquippedPantsStack(ModItems.TRIMMED_LUCKY_PURPLE_SHORTS.toStack());

            var tag = data.toNBT(level.registryAccess());
            h.assertTrue(!com.stardew.craft.network.PlayerDataSyncPacket.fromPlayerData(data).data().contains("PortraitTexture"),
                    "Routine player updates omit portrait textures");
            tag.putByte("PortraitLayers", (byte)65);
            profiles.savePlayerData(id, PlayerStardewData.fromNBT(tag, id, level.registryAccess()));
            FarmerPortrait.send(viewer, id);
            h.assertTrue(packets.isEmpty(), "Closed menu ignores portrait requests");
            viewer.containerMenu = new com.stardew.craft.menu.StardewGameMenu(1, viewer.getInventory());
            FarmerPortrait.send(viewer, viewer.getUUID());
            FarmerPortrait.send(viewer, UUID.randomUUID());
            h.assertTrue(packets.isEmpty(), "Self and absent farmers have no public portrait");
            FarmerPortrait.send(viewer, id);
            h.assertTrue(packets.size() == 1 && com.stardew.craft.port.PortJava.getFirst(packets) instanceof FarmerPortrait, "One offline result");
            var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess());
            try {
                FarmerPortrait.CODEC.encode(buf, (FarmerPortrait)com.stardew.craft.port.PortJava.getFirst(packets));
                var restored = FarmerPortrait.CODEC.decode(buf);
                var outfit = restored.clothing();
                h.assertTrue(restored.skin().equals(new FarmerPortraitSkin("textureData", "signature", 65))
                        && restored.skin().profile(id).getProperties().size() == 1, "Skin, signature and layer mask survive the wire");
                h.assertTrue(id.equals(outfit.playerId()) && outfit.wizardSkin().equals("ari")
                        && outfit.hat().is(ModItems.STRAW_HAT) && outfit.pants().is(ModItems.TRIMMED_LUCKY_PURPLE_SHORTS)
                        && net.minecraft.world.item.ItemStack.matches(shirt, outfit.shirt()), "Offline outfit keeps item and dye components");
            } finally {
                buf.release();
            }
            tag.remove("PortraitLayers");
            tag.remove("PortraitTexture");
            tag.remove("PortraitSignature");
            var legacy = PlayerStardewData.fromNBT(tag, id, level.registryAccess());
            h.assertTrue(legacy.portraitSkin().equals(FarmerPortraitSkin.DEFAULT)
                    && net.minecraft.world.item.ItemStack.matches(shirt, legacy.getEquippedShirtStack()), "Legacy saves retain their clothes");
            StardewCraft.LOGGER.info("[MARRIAGE-PORTRAIT] Passed signed texture field, layer mask, offline dyed outfit, wizard skin, legacy save and menu visibility");
            h.succeed();
        } finally {
            profiles.removePlayerData(id);
        }
    }

    private static FarmerSocialOverview farmers(List<CustomPacketPayload> packets) {
        return packets.stream().filter(FarmerSocialOverview.class::isInstance).map(FarmerSocialOverview.class::cast).findFirst().orElseThrow();
    }

    private static SocialRelationship npc(List<CustomPacketPayload> packets, String id) {
        return packets.stream().filter(SyncNpcFriendshipOverviewPayload.class::isInstance).map(SyncNpcFriendshipOverviewPayload.class::cast)
                .flatMap(p -> p.entries().stream()).filter(row -> row.npcId().equals(id)).findFirst().orElseThrow().relationship();
    }
}
