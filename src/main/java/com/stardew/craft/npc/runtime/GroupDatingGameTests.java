package com.stardew.craft.npc.runtime;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.cutscene.network.MarkEventSeenPayload;
import com.stardew.craft.cutscene.network.TriggerEventPayload;
import com.stardew.craft.cutscene.server.ServerCutsceneTracker;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_farmhouse_exterior")
@PrefixGameTestTemplate(false)
public final class GroupDatingGameTests {
    private static final List<String> WOMEN = List.of("abigail", "emily", "haley", "leah", "maru", "penny");
    private static final List<String> MEN = List.of("alex", "elliott", "harvey", "sam", "sebastian", "shane");

    @GameTest(batch = "group_dating_reconciles_both_households", templateNamespace = "stardewcraft_farmhouse_exterior", template = "empty")
    public static void groupDatingReconcilesBothHouseholds(GameTestHelper helper) {
        var level = helper.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        var packets = new ArrayList<CustomPacketPayload>();
        var girls = MarriageHouseholdGameTests.recordingPlayer(level, UUID.randomUUID(), "Willow", packets::add);
        var guys = MarriageHouseholdGameTests.recordingPlayer(level, UUID.randomUUID(), "Stardrop", packets::add);
        finish(helper, girls, "bachelorettes_confrontation", packets);
        finish(helper, guys, "bachelors_saloon_confrontation", packets);
        var live = NpcDialogueEventData.get(level.getServer());
        // Advance a saved copy so the other households on the server keep their own clock.
        var topics = NpcDialogueEventData.load(live.save(new CompoundTag()), level.registryAccess());
        for (int mornings = 0; mornings <= 15; mornings++) {
            checkGroup(helper, girls, WOMEN, "Girls", topics, mornings);
            checkGroup(helper, guys, MEN, "Guys", topics, mornings);
            for (var outsider : WOMEN)
                helper.assertTrue(NpcInteractionService.groupDatingKey(guys, outsider, topics, true) == null, "Unaffected " + outsider);
            for (var outsider : MEN)
                helper.assertTrue(NpcInteractionService.groupDatingKey(girls, outsider, topics, true) == null, "Unaffected " + outsider);
            if (mornings == 8)
                topics = NpcDialogueEventData.load(topics.save(new CompoundTag()), level.registryAccess());
            topics.onNewDay();
        }
        StardewCraft.LOGGER.info("[GROUP-DATING] Passed both event completions, twelve personal dialogue sheets, per-player isolation, expiry and reconciliation after reload");
        helper.succeed();
    }

    @GameTest(batch = "confrontation_actors_hop_in_place", templateNamespace="stardewcraft_farmhouse_exterior",template="empty")
    public static void confrontationActorsHopInPlace(GameTestHelper h) {
        var level = h.getLevel();
        var farmer = com.stardew.craft.entity.ModEntities.EVENT_PLAYER_ACTOR.get().create(level);
        var npc = com.stardew.craft.entity.ModEntities.EVENT_ACTOR.get().create(level);
        var floor = net.minecraft.world.phys.Vec3.atBottomCenterOf(h.absolutePos(new net.minecraft.core.BlockPos(2,2,2)));
        final float height = .89F;
        for (var actor : List.of(farmer,npc)) {
            actor.setPos(floor);
            actor.tickCount = 100;
            ((com.stardew.craft.cutscene.runtime.StoryHop.Actor)actor).startStoryHop(height);
        }
        for (float tick : new float[]{0, 2.5F, 5.25F, 8, 10.5F, 12}) {
            farmer.tickCount = npc.tickCount = 100 + (int)tick;
            float partial = tick - (int)tick;
            float drawn = farmer.storyHopOffset(partial);
            h.assertTrue(Math.abs(drawn - npc.storyHopOffset(partial)) < 1e-5F, "Farmer and villagers share the hop clock");
            h.assertTrue(drawn >= 0 && drawn <= height && (tick == 0 || tick >= 10.5F ? drawn == 0 : drawn > 0),
                    "Rendered height at "+tick);
            if (tick == 5.25F) h.assertTrue(Math.abs(drawn-height) < 1e-5F, "Full height at midpoint");
            h.assertTrue(farmer.position().equals(floor) && npc.position().equals(floor), "Floor and seating anchors stay fixed");
        }
        StardewCraft.LOGGER.info("[GROUP-HOP] Passed player and villager floor, takeoff, peak and landing for the two confrontations");
        h.succeed();
    }

    private static void checkGroup(GameTestHelper helper, ServerPlayer viewer, List<String> names,
                                   String group, NpcDialogueEventData topics, int mornings) {
        for (String npc : names) {
            String cold = NpcInteractionService.groupDatingKey(viewer, npc, topics, true);
            helper.assertTrue(mornings <= 7 ? ("dumped_" + group).equals(cold) : cold == null,
                    npc + " cold shoulder after " + mornings + " nights");
            if (mornings < 8) continue;
            String secondChance = NpcInteractionService.groupDatingKey(viewer, npc, topics, false);
            boolean heard = npc.equals(com.stardew.craft.port.PortJava.getFirst(names)) && mornings > 8;
            helper.assertTrue(mornings <= 14 && !heard ? ("secondChance_" + group).equals(secondChance) : secondChance == null,
                    npc + " reconciliation after " + mornings + " nights");
            if (mornings == 8 && npc.equals(com.stardew.craft.port.PortJava.getFirst(names))) topics.markConsumed(viewer.getUUID(), npc, secondChance);
        }
    }

    private static void finish(GameTestHelper helper, ServerPlayer player, String event, List<CustomPacketPayload> packets) {
        packets.clear();
        helper.assertTrue(ServerCutsceneTracker.startEvent(player, event), "Start registered event " + event);
        var session = packets.stream().filter(TriggerEventPayload.class::isInstance).map(TriggerEventPayload.class::cast)
                .filter(packet -> event.equals(packet.eventId())).findFirst().orElseThrow().sessionId();
        MarkEventSeenPayload.handle(new MarkEventSeenPayload(event, session), MarriageRecoveryGameTests.context(player));
    }
}
