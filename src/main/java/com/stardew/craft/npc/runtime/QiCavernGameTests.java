package com.stardew.craft.npc.runtime;

import com.stardew.craft.block.mine.MineLadderBlock;
import com.stardew.craft.blockentity.MineChestBlockEntity;
import com.stardew.craft.core.ModMiningDimensions;
import com.stardew.craft.cutscene.network.AbortCutscenePayload;
import com.stardew.craft.cutscene.data.EventRegistry;
import com.stardew.craft.cutscene.network.CutsceneServerActionPayload;
import com.stardew.craft.cutscene.network.MarkEventSeenPayload;
import com.stardew.craft.cutscene.network.TriggerEventPayload;
import com.stardew.craft.cutscene.server.EventSeenData;
import com.stardew.craft.cutscene.server.ServerCutsceneTracker;
import com.stardew.craft.mining.MiningCoordinates;
import com.stardew.craft.mining.OrdinaryMineLayout;
import com.stardew.craft.mining.SkullCavernTreasurePool;
import com.stardew.craft.network.MineRewardStatePacket;
import com.stardew.craft.network.PlayerDataSyncPacket;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.player.PlayerStardewData;
import com.stardew.craft.player.ProfessionType;
import com.stardew.craft.player.SkillType;
import com.stardew.craft.secretnote.SecretNoteRegistry;
import com.stardew.craft.secretnote.SecretNoteService;
import com.stardew.craft.secretnote.SecretNoteStoryFlags;
import com.stardew.craft.secretnote.SecretNoteStoryTriggerService;
import java.util.ArrayList;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_skull_runtime")
@PrefixGameTestTemplate(false)
public final class QiCavernGameTests {
    private enum Playback { DRINK, NO_DRINK_ACTION, CLIENT_ABORT, RELOAD_DURING_SCENE }

    @GameTest(templateNamespace="stardewcraft_skull_runtime", template="ring_utilities", timeoutTicks=400)
    public static void hundredthFloorMeeting(GameTestHelper h) {
        var level = h.getLevel().getServer().getLevel(ModMiningDimensions.STARDEW_MINING);
        var event = SecretNoteStoryTriggerService.EVENT;
        var seen = EventSeenData.get(level);
        for (var playback : Playback.values()) {
            var packets = new ArrayList<CustomPacketPayload>();
            var player = MarriageHouseholdGameTests.recordingPlayer(level, UUID.randomUUID(), "CavernGuest", packets::add);
            var id = player.getUUID();
            var data = PlayerDataManager.getPlayerData(player);
            try {
                h.assertTrue(SecretNoteService.debugDiscover(player, SecretNoteRegistry.byVanillaNumber(10)), "Read note 10");
                SecretNoteStoryTriggerService.restoreOnLogin(player);
                h.assertTrue(data.getMaxHealth() == 100, "Reading the note alone must not award milk");
                MiningCoordinates.teleportPlayerToFloor(player, level, 219);
                packets.clear();
                MineLadderBlock.descendOneFloor(player, level, player.blockPosition());
                var start = packets.stream().filter(TriggerEventPayload.class::isInstance).map(TriggerEventPayload.class::cast)
                        .filter(p -> event.equals(p.eventId())).findFirst().orElseThrow(() -> new AssertionError("No meeting on floor 100"));
                h.assertTrue(packets.stream().anyMatch(p -> p instanceof MineRewardStatePacket state
                        && state.floors().startsWith("-")), "Story chest must open for the viewer");
                var ctx = MarriageRecoveryGameTests.context(player);
                var chest = (MineChestBlockEntity) level.getBlockEntity(OrdinaryMineLayout.load(level, 220).position(220, 9, 9));
                h.assertTrue(chest != null, "Missing hundredth floor chest");
                if (playback == Playback.DRINK) {
                    var random = net.minecraft.util.RandomSource.create(100);
                    var empty = new java.util.TreeSet<Integer>();
                    for (int slot = 0; slot < 26; slot++)
                        for (int i = 0; i < 256; i++)
                            if (SkullCavernTreasurePool.rollSlot(slot, random, player).isEmpty()) empty.add(slot);
                    h.assertTrue(empty.isEmpty(), "Empty random loot slots: " + empty);
                    h.assertTrue(!chest.getOrCreatePlayerInventory(UUID.randomUUID()).get(13).isEmpty(), "Missing teammate loot");
                    var commands = EventRegistry.getById(event).rawCommands();
                    for (int i = 0; i < commands.size(); i++) {
                        if ("eat_item".equals(commands.get(i).get("cmd").getAsString()))
                            CutsceneServerActionPayload.handle(new CutsceneServerActionPayload(event, start.sessionId(),
                                    i, "consume_served_item", commands.get(i).get("item").getAsString()), ctx);
                    }
                    h.assertTrue(data.getMaxHealth() == 125, "Milk action did not apply during playback");
                }
                boolean finished = playback == Playback.DRINK || playback == Playback.NO_DRINK_ACTION;
                if (playback == Playback.CLIENT_ABORT) {
                    AbortCutscenePayload.handle(new AbortCutscenePayload(event, start.sessionId()), ctx);
                    var menu = chest.createMenu(1, player.getInventory(), player);
                    h.assertTrue(!menu.getSlot(13).hasItem() && data.getMaxHealth() == 125,
                            "Client failed to start: chest must be exchanged for the permanent bonus");
                    menu.removed(player);
                } else if (playback == Playback.RELOAD_DURING_SCENE) {
                    // A saved world can contain the claim but no live playback session after restart.
                    ServerCutsceneTracker.clear(id);
                    data = PlayerStardewData.fromNBT(data.toNBT(level.registryAccess()), id, level.registryAccess());
                    PlayerDataManager.get().savePlayerData(id, data);
                    SecretNoteStoryTriggerService.restoreOnLogin(player);
                } else {
                    MarkEventSeenPayload.handle(new MarkEventSeenPayload(event, start.sessionId()), ctx);
                }
                h.assertTrue(seen.hasSeen(id, event) == finished, "Only successful playback counts as seen");
                h.assertTrue(chest.getOrCreatePlayerInventory(id).get(13).isEmpty(), "Duplicate loot after milk");
                h.assertTrue(data.getMaxHealth() == 125 && data.hasMailFlag(SecretNoteStoryFlags.QI_CAVE)
                        && !data.hasMailFlag(SecretNoteStoryFlags.QI_CAVE_SCENE_PENDING), "Unsettled milk: " + playback);
                h.assertTrue(packets.stream().anyMatch(p -> p instanceof PlayerDataSyncPacket sync
                        && sync.data().getInt("MaxHealth") == 125), "Missing health sync");
                var saved = PlayerStardewData.fromNBT(data.toNBT(level.registryAccess()), id, level.registryAccess());
                PlayerDataManager.get().savePlayerData(id, saved);
                SecretNoteStoryTriggerService.restoreOnLogin(player);
                h.assertTrue(saved.getMaxHealth() == 125, "Reload repeated the reward");
                if (!finished) continue;
                saved.removeMailFlag(SecretNoteStoryFlags.QI_CAVE);
                saved.setMaxHealth(100);
                SecretNoteStoryTriggerService.restoreOnLogin(player);
                h.assertTrue(saved.getMaxHealth() == 125, "Completed meeting without a receipt was not recovered");
                saved.addExperience(SkillType.COMBAT, 15000);
                saved.addProfession(ProfessionType.FIGHTER);
                saved.addProfession(ProfessionType.DEFENDER);
                saved.setMaxHealth(180);
                SecretNoteStoryTriggerService.restoreOnLogin(player);
                h.assertTrue(saved.getMaxHealth() == 205, "Missing milk bonus with combat professions");
            } finally {
                ServerCutsceneTracker.clear(player);
                seen.clearSeen(id, event);
                com.stardew.craft.mining.SkullCavernSessionManager.onPlayerLeave(player, level);
                com.stardew.craft.mining.MiningDataManager.clearPlayerData(player);
                PlayerDataManager.get().removePlayerData(id);
            }
        }
        h.succeed();
    }
}
