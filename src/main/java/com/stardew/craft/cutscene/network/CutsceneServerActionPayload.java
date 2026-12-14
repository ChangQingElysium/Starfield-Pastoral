package com.stardew.craft.cutscene.network;

import com.mojang.logging.LogUtils;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.player.PlayerStardewData;
import com.stardew.craft.quest.QuestManager;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import com.stardew.craft.port.net.minecraft.network.codec.ByteBufCodecs;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import com.stardew.craft.port.net.neoforged.neoforge.network.handling.IPayloadContext;
import org.slf4j.Logger;

/**
 * Client → Server: execute a server-side action from a cutscene command.
 * Supports cutscene state changes which must run on the server.
 */
public record CutsceneServerActionPayload(
        String eventId,
        long sessionId,
        int commandToken,
        String action,
        String value
) implements CustomPacketPayload {
    private static final Logger LOGGER = LogUtils.getLogger();

    public static final Type<CutsceneServerActionPayload> TYPE = new Type<>(
            new ResourceLocation(StardewCraft.MODID, "cutscene_server_action"));

    public static final StreamCodec<ByteBuf, CutsceneServerActionPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public CutsceneServerActionPayload decode(ByteBuf buffer) {
            return new CutsceneServerActionPayload(
                    ByteBufCodecs.STRING_UTF8.decode(buffer),
                    ByteBufCodecs.VAR_LONG.decode(buffer),
                    ByteBufCodecs.VAR_INT.decode(buffer),
                    ByteBufCodecs.STRING_UTF8.decode(buffer),
                    ByteBufCodecs.STRING_UTF8.decode(buffer));
        }

        @Override
        public void encode(ByteBuf buffer, CutsceneServerActionPayload payload) {
            ByteBufCodecs.STRING_UTF8.encode(buffer, payload.eventId);
            ByteBufCodecs.VAR_LONG.encode(buffer, payload.sessionId);
            ByteBufCodecs.VAR_INT.encode(buffer, payload.commandToken);
            ByteBufCodecs.STRING_UTF8.encode(buffer, payload.action);
            ByteBufCodecs.STRING_UTF8.encode(buffer, payload.value);
        }
    };

    @SuppressWarnings("null")
    public static void handle(CutsceneServerActionPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            ServerPlayer player = (ServerPlayer) context.player();
            if ("scene_camera".equals(payload.action)) {
                // Not a state change: the viewer follows a distant shot and returns at the end.
                if (!com.stardew.craft.cutscene.server.ServerCutsceneTracker.moveViewerToCamera(
                        player, payload.sessionId, payload.eventId, payload.value)) {
                    LOGGER.debug("Kept viewer in place for {} camera {}", payload.eventId, payload.value);
                }
                return;
            }
            if (!com.stardew.craft.cutscene.server.ServerCutsceneTracker.authorizeAction(
                    player, payload.sessionId, payload.eventId, payload.commandToken,
                    payload.action, payload.value)) {
                LOGGER.warn("Rejected unauthorized cutscene action {} at {}#{} from {}",
                        payload.action, payload.eventId, payload.commandToken,
                        player.getName().getString());
                return;
            }
            if (com.stardew.craft.farm.MarlonSlimeVisit.EVENT.equals(payload.eventId) && "add_item".equals(payload.action)) {
                com.stardew.craft.farm.MarlonSlimeVisit.award(player);
                return;
            }
            if (LegacyCutsceneActionAdapter.tryExecute(payload.action, payload.value, player)) {
                return;
            }
            switch (payload.action) {
                case "consume_served_item" -> {
                    var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(new ResourceLocation(payload.value));
                    if (com.stardew.craft.npc.runtime.PennyBedroom.OFFER.equals(payload.eventId)) {
                        com.stardew.craft.npc.runtime.PennyBedroom.serve(player, item);
                    } else if (com.stardew.craft.secretnote.SecretNoteStoryTriggerService.EVENT.equals(payload.eventId)
                            && item instanceof com.stardew.craft.item.misc.IridiumMilkItem) {
                        com.stardew.craft.item.misc.IridiumMilkItem.applyPermanentReward(player);
                    } else {
                        item.getDefaultInstance().finishUsingItem(player.level(), player);
                    }
                }
                case "heard_song" -> {
                    var answers = com.stardew.craft.npc.runtime.NpcDialogueEventData.get(player.server)
                            .answeredDialogueIds(player.getUUID());
                    PlayerDataManager.getPlayerData(player).recordHeardSong(com.stardew.craft.sound.JukeboxTrackRegistry
                            .cutsceneCue(payload.value, answers));
                }
                case "record_dialogue_answer" -> com.stardew.craft.npc.runtime.NpcDialogueEventData
                        .get(player.server).markDialogueAnswer(player.getUUID(), payload.value);
                case "add_conversation_topic" -> {
                    int separator = payload.value.indexOf(':');
                    if (separator <= 0) return;
                    int days = Integer.parseInt(payload.value.substring(0, separator));
                    var topics = com.stardew.craft.npc.runtime.NpcDialogueEventData.get(player.server);
                    String topic = payload.value.substring(separator + 1);
                    if (days == 0) topics.startForToday(player.getUUID(), topic);
                    else if (days > 0) topics.activate(player.getUUID(), topic, days);
                }
                case "queue_npc_dialogue" -> {
                    String[] parts = payload.value.split(":", 2);
                    if (parts.length == 2) com.stardew.craft.npc.runtime.NpcDialogueEventData
                            .get(player.server).queueDialogue(player.getUUID(), parts[0], parts[1]);
                }
                case "add_quest" -> {
                    QuestManager mgr = QuestManager.of(player);
                    mgr.acceptQuest(payload.value, player);
                }
                case "remove_quest" -> {
                    QuestManager mgr = QuestManager.of(player);
                    if (mgr != null) {
                        mgr.removeQuest(payload.value, player);
                    }
                }
                case "set_flag" -> {
                    PlayerStardewData data = PlayerDataManager.getPlayerData(player);
                    data.addMailFlag(payload.value);
                    com.stardew.craft.player.PlayerDataEventHandler.syncPlayerData(player, data);
                    // canReadJunimoText 影响 bundle 界面渲染，需同步到客户端
                    if ("canReadJunimoText".equals(payload.value)) {
                        com.stardew.craft.communitycenter.network.BundleSyncPayload.sendFullSync(player);
                    }
                    if (com.stardew.craft.specialorder.SpecialOrderManager.BOARD_UNLOCK_FLAG.equals(payload.value)) {
                        net.minecraft.server.level.ServerLevel stardewLevel =
                            player.server.getLevel(com.stardew.craft.core.ModDimensions.STARDEW_VALLEY);
                        if (stardewLevel != null) {
                            com.stardew.craft.specialorder.SpecialOrderBoardInstaller.get(stardewLevel)
                                .ensurePlaced(stardewLevel);
                        }
                        com.stardew.craft.specialorder.SpecialOrderManager.syncState(player);
                    }
                }
                case "grant_rusty_key" -> {
                    com.stardew.craft.sewer.SewerService.grantFarmRustyKey(player);
                }
                case "grant_magnifying_glass" -> {
                    com.stardew.craft.secretnote.SecretNoteService.grantMagnifyingGlass(player);
                }
                case "fund_alex_project" -> {
                    var data = PlayerDataManager.getPlayerData(player);
                    if (data.hasMailFlag("gaveAlexMoney")) return;
                    if (!com.stardew.craft.player.PlayerStardewDataAPI.removeMoney(player, 5000)) {
                        com.stardew.craft.cutscene.server.ServerCutsceneTracker.failActiveEvent(player, "project funds no longer available");
                        com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player, new AbortCutscenePayload(payload.eventId, payload.sessionId));
                        player.displayClientMessage(net.minecraft.network.chat.Component.translatable("stardewcraft.uncertainty_statue.not_enough_money"), true);
                        return;
                    }
                    data.addMailFlag("gaveAlexMoney");
                    com.stardew.craft.player.PlayerDataEventHandler.syncPlayerData(player, data);
                }
                case "deliver_cave_carrot" -> {
                    if (!com.stardew.craft.cutscene.server.QuestItemDelivery.CARROT.accept(player)) {
                        com.stardew.craft.cutscene.server.ServerCutsceneTracker.failActiveEvent(player, "missing cave carrot");
                    }
                }
                case "forest_pylon_prize" -> com.stardew.craft.world.ForestPylon.giveSword(player);
                case "grant_emily_clothes" -> com.stardew.craft.item.cosmetic.EmilyClothingGift.award(player);
                case "light_grandpa_candles" -> com.stardew.craft.cutscene.server.ServerCutsceneTracker.lightGrandpaCandles(player);
                case "learn_fishing_basics" -> {
                    PlayerStardewData data = PlayerDataManager.getPlayerData(player);
                    data.learnFishingBasics();
                    com.stardew.craft.player.PlayerDataEventHandler.syncPlayerData(player, data);
                }
                case "grant_bear_knowledge" -> {
                    com.stardew.craft.secretnote.SecretNote23Service.grantBearKnowledge(player);
                }
                case "mark_opened_sewer" -> {
                    com.stardew.craft.sewer.SewerService.markOpenedSewer(player);
                }
                case "add_recipe" -> {
                    PlayerStardewData data = PlayerDataManager.getPlayerData(player);
                    if (data.unlockRecipe(payload.value)) {
                        // markDirty() only flags save; we must push to the client
                        // so JEI / crafting UIs see the new recipe immediately.
                        com.stardew.craft.player.PlayerDataEventHandler.syncPlayerData(player, data);
                    }
                }
                case "add_mail_now" -> {
                    com.stardew.craft.mail.MailService.addMail(player, payload.value);
                    PlayerStardewData data = PlayerDataManager.getPlayerData(player);
                    com.stardew.craft.player.PlayerDataEventHandler.syncPlayerData(player, data);
                }
                case "host_mail_for_tomorrow" -> {
                    if (com.stardew.craft.cutscene.server.ServerPreconditionEvaluator.isStoryHost(player)
                            && !com.stardew.craft.mail.MailService.hasOrWillReceiveMail(player, payload.value)) {
                        com.stardew.craft.mail.MailService.addMailForTomorrow(player, payload.value);
                    }
                }
                case "add_mail_for_tomorrow" -> {
                    com.stardew.craft.mail.MailService.addMailForTomorrow(player, payload.value);
                    PlayerStardewData data = PlayerDataManager.getPlayerData(player);
                    com.stardew.craft.player.PlayerDataEventHandler.syncPlayerData(player, data);
                }
                case "apply_unlock_source" -> {
                    com.stardew.craft.player.PlayerStardewDataAPI.applyUnlockSource(player, payload.value);
                }
                case "set_cave_choice" -> {
                    com.stardew.craft.farm.FarmCaveChoice choice =
                            com.stardew.craft.farm.FarmCaveChoice.fromName(payload.value);
                    if (choice == null) {
                        LOGGER.warn("Cutscene set_cave_choice: unknown value '{}'", payload.value);
                    } else if (!com.stardew.craft.farm.FarmCaveAPI.setCaveChoice(player, choice)) {
                        LOGGER.warn("Cutscene set_cave_choice failed for {} (no farm or not owner)",
                                player.getName().getString());
                    }
                }
                case "door" -> {
                    setDoorOpen(player, payload.value);
                }
                case "add_friendship" -> {
                    // value format: "npc_id:points"
                    String[] parts = payload.value.split(":", 2);
                    if (parts.length == 2) {
                        com.stardew.craft.npc.runtime.NpcInteractionService
                                .applyScriptFriendship(player, parts[0], Integer.parseInt(parts[1]));
                    }
                }
                case "add_item" -> {
                    // value format: "item_id:count"，item_id 自身含 ':'，按最后一个 ':' 切分
                    int sep = payload.value.lastIndexOf(':');
                    if (sep > 0 && sep < payload.value.length() - 1) {
                        String[] parts = { payload.value.substring(0, sep), payload.value.substring(sep + 1) };
                        try {
                            var rl = new ResourceLocation(parts[0]);
                            int count = Integer.parseInt(parts[1]);
                            var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(rl);
                            if (item != net.minecraft.world.item.Items.AIR) {
                                var stack = new net.minecraft.world.item.ItemStack(item, count);
                                if (!player.getInventory().add(stack)) {
                                    player.drop(stack, false);
                                }
                            }
                        } catch (Exception e) {
                            LOGGER.warn("Cutscene add_item failed: {}", e.getMessage());
                        }
                    }
                }
                case "add_item_if_missing" -> {
                    int sep = payload.value.lastIndexOf(':');
                    if (sep > 0 && sep < payload.value.length() - 1) {
                        try {
                            var rl = new ResourceLocation(payload.value.substring(0, sep));
                            int count = Integer.parseInt(payload.value.substring(sep + 1));
                            var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(rl);
                            if (item != net.minecraft.world.item.Items.AIR
                                    && player.getInventory().countItem(item) == 0) {
                                var stack = new net.minecraft.world.item.ItemStack(item, count);
                                if (!player.getInventory().add(stack)) {
                                    player.drop(stack, false);
                                }
                            }
                        } catch (Exception e) {
                            LOGGER.warn("Cutscene add_item_if_missing failed: {}", e.getMessage());
                        }
                    }
                }
                case "remove_item" -> {
                    // value format: "item_id:count"，item_id 自身含 ':'，按最后一个 ':' 切分
                    int sep = payload.value.lastIndexOf(':');
                    if (sep > 0 && sep < payload.value.length() - 1) {
                        String[] parts = { payload.value.substring(0, sep), payload.value.substring(sep + 1) };
                        try {
                            var rl = new ResourceLocation(parts[0]);
                            int count = Integer.parseInt(parts[1]);
                            var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(rl);
                            if (item == net.minecraft.world.item.Items.AIR
                                    || player.getInventory().countItem(item) < count
                                    || !removeItems(player, item, count)) {
                                LOGGER.warn("Cutscene remove_item skipped: {} lacks {}x{}",
                                        player.getName().getString(), count, rl);
                            }
                        } catch (Exception e) {
                            LOGGER.warn("Cutscene remove_item failed: {}", e.getMessage());
                        }
                    }
                }
                case "teleport_cc" -> {
                    if (!com.stardew.craft.cutscene.server.HouseholdFarmVisit.COMMUNITY_TOUR.equals(payload.eventId))
                        com.stardew.craft.cutscene.server.ServerCutsceneTracker.markServerMovedPlayer(player);
                    com.stardew.craft.event.InteriorPortalInteractionEvents.handleCCEntryForCutscene(player);
                    // Send the player their CC interior anchor so any anchor-tagged
                    // commands in the cutscene (Part B) resolve to the correct origin.
                    try {
                        net.minecraft.server.level.ServerLevel lvl = player.serverLevel();
                        net.minecraft.core.BlockPos origin = com.stardew.craft.interior.PlayerInteriorAllocator
                                .get(lvl).getCCOrigin(player.getUUID());
                        com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player,
                                new com.stardew.craft.cutscene.network.CutsceneAnchorPayload(
                                        "cc_interior",
                                        origin.getX(), origin.getY(), origin.getZ()));
                    } catch (Exception e) {
                        LOGGER.warn("Failed to send cc_interior anchor: {}", e.getMessage());
                    }
                }
                case "scene_sam_show" -> com.stardew.craft.cutscene.server.SamConcert.enter(player);
                case "scene_spouse_porch" -> com.stardew.craft.cutscene.server.FarmArrivalScene.visitSpousePorch(player);
                case "scene_farm_spawn" -> com.stardew.craft.cutscene.server.FarmArrivalScene.visitPorch(player);
                case "scene_location" -> {
                    // Coordinates were matched to this command in the server event manifest.
                    var feet = payload.value.split(",");
                    com.stardew.craft.warp.ModTeleport.to(player, player.serverLevel(),
                            Double.parseDouble(feet[0]), Double.parseDouble(feet[1]), Double.parseDouble(feet[2]),
                            player.getYRot(), player.getXRot());
                }
                case "place_player" -> {
                    placePlayer(player, payload.value);
                    if ("wizard_e112".equals(payload.eventId)
                            || com.stardew.craft.npc.runtime.TownCeremonyAwards.COMMUNITY.equals(payload.eventId)) {
                        com.stardew.craft.event.InteriorPortalInteractionEvents.clearInteriorState(player);
                    }
                }
                case "egg_festival_award_complete" -> {
                    com.stardew.craft.cutscene.server.ServerCutsceneTracker.markServerMovedPlayer(player);
                    com.stardew.craft.festival.EggFestivalService.onCutsceneCompleted(player, "egg_festival_award");
                }
                case "luau_taste" -> com.stardew.craft.festival.LuauFestivalService.onGovernorTaste(player, payload.eventId);
                case "choose_penny_bedroom" -> com.stardew.craft.npc.runtime.PennyBedroom.choose(player, payload.value);
                case "choose_marnie_portrait" -> com.stardew.craft.npc.runtime.LeahPaintingLesson.choose(player, Integer.parseInt(payload.value));
                case "joja_soda_prize" -> com.stardew.craft.npc.runtime.TownCeremonyAwards.sodaMachine(player, payload.eventId);
                case "stardew_hero_prize" -> com.stardew.craft.npc.runtime.TownCeremonyAwards.heroTrophy(player, payload.eventId, false);
                case "first_painting_prize" -> com.stardew.craft.npc.runtime.LeahPaintingLesson.prize(player, false);
                case "sam_boombox_prize" -> com.stardew.craft.npc.runtime.SamComposerGift.premiere(player);
                case "emily_outfit" -> com.stardew.craft.item.cosmetic.EmilyClothingGift.award(player, payload.sessionId);
                case "egg_hunt_prize" -> com.stardew.craft.festival.EggFestivalService.claimCutscenePrize(player);
                case "ice_fishing_prize" -> com.stardew.craft.festival.FestivalOfIceService.claimCutscenePrize(player);
                case "festival_ready" -> com.stardew.craft.cutscene.server.ServerCutsceneTracker
                        .arriveAtFestivalGate(player, payload.sessionId, payload.eventId, payload.commandToken, payload.value);
                case "egg_festival_blackout" -> {
                    com.stardew.craft.cutscene.server.ServerCutsceneTracker.markServerMovedPlayer(player);
                    com.stardew.craft.festival.EggFestivalService.onCutsceneBlackout(player, payload.value);
                }
                case "flower_dance_stage" -> {
                    com.stardew.craft.cutscene.server.ServerCutsceneTracker.markServerMovedPlayer(player);
                    com.stardew.craft.festival.FlowerDanceService.onCutsceneStage(player, payload.value);
                }
                case "moonlight_jellies_stage" -> {
                    com.stardew.craft.festival.MoonlightJelliesFestivalService.onCutsceneStage(player, payload.value);
                }
                case "winter_star_open_gift" -> {
                    com.stardew.craft.festival.WinterStarFestivalService.claimReturnGiftDuringCutscene(player);
                }
                default -> LOGGER.warn("Unknown cutscene server action: {}", payload.action);
            }
        });
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    private static boolean removeItems(ServerPlayer player, net.minecraft.world.item.Item item, int count) {
        if (count <= 0) return false;
        int remaining = count;
        for (int slot = 0; slot < player.getInventory().getContainerSize() && remaining > 0; slot++) {
            var stack = player.getInventory().getItem(slot);
            if (!stack.is(item)) continue;
            int remove = Math.min(stack.getCount(), remaining);
            stack.shrink(remove);
            remaining -= remove;
        }
        player.inventoryMenu.broadcastChanges();
        return remaining == 0;
    }

    private static void placePlayer(ServerPlayer player, String value) {
        String[] parts = value.split(",", 5);
        if (parts.length != 5) {
            LOGGER.warn("Cutscene place_player has invalid payload '{}'", value);
            return;
        }
        try {
            double x = Double.parseDouble(parts[0]);
            double y = Double.parseDouble(parts[1]);
            double z = Double.parseDouble(parts[2]);
            float yaw = Float.parseFloat(parts[3]);
            float pitch = Float.parseFloat(parts[4]);
            com.stardew.craft.cutscene.server.ServerCutsceneTracker.markServerMovedPlayer(player);
            com.stardew.craft.warp.ModTeleport.to(player, player.serverLevel(), x, y, z, yaw, pitch);
        } catch (NumberFormatException e) {
            LOGGER.warn("Cutscene place_player has invalid numbers '{}': {}", value, e.getMessage());
        }
    }

    private static void setDoorOpen(ServerPlayer player, String value) {
        int sep = value.lastIndexOf(':');
        if (sep <= 0 || sep >= value.length() - 1) {
            LOGGER.warn("Cutscene door action has invalid payload '{}'", value);
            return;
        }
        String[] coords = value.substring(0, sep).split(",", 3);
        if (coords.length != 3) {
            LOGGER.warn("Cutscene door action has invalid coordinates '{}'", value);
            return;
        }
        try {
            BlockPos pos = new BlockPos(
                    Integer.parseInt(coords[0]),
                    Integer.parseInt(coords[1]),
                    Integer.parseInt(coords[2]));
            boolean open = Boolean.parseBoolean(value.substring(sep + 1));
            BlockState state = player.level().getBlockState(pos);
            if (state.getBlock() instanceof DoorBlock
                    && state.hasProperty(DoorBlock.HALF)
                    && state.getValue(DoorBlock.HALF) == DoubleBlockHalf.UPPER) {
                pos = pos.below();
                state = player.level().getBlockState(pos);
                if (!(state.getBlock() instanceof DoorBlock)) {
                    LOGGER.warn("Cutscene door action found no lower door at {}", pos.toShortString());
                    return;
                }
            }
            if (!(state.getBlock() instanceof DoorBlock door) || !state.hasProperty(DoorBlock.OPEN)) {
                LOGGER.warn("Cutscene door action found no door at {}", pos.toShortString());
                return;
            }
            if (state.getValue(DoorBlock.OPEN) != open) {
                door.setOpen(player, player.level(), state, pos, open);
            }
        } catch (Exception e) {
            LOGGER.warn("Cutscene door action failed: {}", e.getMessage());
        }
    }
}
