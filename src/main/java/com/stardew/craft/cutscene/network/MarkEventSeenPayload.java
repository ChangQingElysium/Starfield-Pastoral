package com.stardew.craft.cutscene.network;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.cutscene.server.EventSeenData;
import com.stardew.craft.cutscene.server.JodiDinner;
import com.stardew.craft.warp.ModTeleport;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import com.stardew.craft.port.net.minecraft.network.codec.ByteBufCodecs;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;
import com.stardew.craft.port.net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;

/**
 * Client → Server: notify that the player finished watching an event.
 */
public record MarkEventSeenPayload(String eventId, long sessionId, boolean skipped) implements CustomPacketPayload {

    public static final Type<MarkEventSeenPayload> TYPE = new Type<>(
            new ResourceLocation(StardewCraft.MODID, "mark_event_seen"));

    public MarkEventSeenPayload(String eventId, long sessionId) {
        this(eventId, sessionId, false);
    }

    // Completions from older clients end at the session ID.
    public static final StreamCodec<ByteBuf, MarkEventSeenPayload> STREAM_CODEC = StreamCodec.of((buf, p) -> {
        ByteBufCodecs.STRING_UTF8.encode(buf, p.eventId);
        ByteBufCodecs.VAR_LONG.encode(buf, p.sessionId);
        if (p.skipped) buf.writeBoolean(true);
    }, buf -> new MarkEventSeenPayload(ByteBufCodecs.STRING_UTF8.decode(buf), ByteBufCodecs.VAR_LONG.decode(buf),
            buf.isReadable() && buf.readBoolean()));

    public static boolean endsAtHome(String eventId, boolean skipped) {
        return "emily_ten_hearts_camping".equals(eventId) || !skipped && "maru_comet_watch".equals(eventId);
    }

    @SuppressWarnings("null")
    public static void handle(MarkEventSeenPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            ServerPlayer player = (ServerPlayer) context.player();
            if (!com.stardew.craft.cutscene.server.ServerCutsceneTracker.authorizeCompletion(
                    player, payload.sessionId, payload.eventId)) {
                com.mojang.logging.LogUtils.getLogger().warn(
                        "Rejected unauthorized cutscene completion '{}' from {}",
                        payload.eventId, player.getName().getString());
                return;
            }
            if (com.stardew.craft.npc.runtime.PennyBedroom.OFFER.equals(payload.eventId)
                    && !com.stardew.craft.npc.runtime.PennyBedroom.finishOffer(player)) {
                com.stardew.craft.cutscene.server.ServerCutsceneTracker.failActiveEvent(player, "unfinished bedroom invitation");
                return;
            }
            if (com.stardew.craft.cutscene.server.HouseholdFarmVisit.COMMUNITY_TOUR.equals(payload.eventId)) {
                com.stardew.craft.cutscene.server.ServerCutsceneTracker.markServerMovedPlayer(player);
                com.stardew.craft.event.InteriorPortalInteractionEvents.returnOutsideCommunityCenter(player);
            }
            // Cutscene ended client-side: release server-side action lock
            if (com.stardew.craft.npc.runtime.NpcMarriage.CEREMONY.equals(payload.eventId)) {
                com.stardew.craft.cutscene.server.WeddingProcession.finish(player);
                if (com.stardew.craft.cutscene.server.WeddingProcession.guest(player)) {
                    com.stardew.craft.cutscene.server.ServerCutsceneTracker.clear(player);
                    return;
                }
            }
            if (com.stardew.craft.farm.GrandpaEvaluation.isDream(payload.eventId))
                com.stardew.craft.cutscene.server.ServerCutsceneTracker.finishGrandpaVisit(player);
            com.stardew.craft.cutscene.server.ServerCutsceneTracker.clear(player);
            if (com.stardew.craft.festival.desert.DesertFestivalMakeoverService.finish(player, payload.eventId)) return;
            com.stardew.craft.gingerisland.WillyDockRooms.finishFirstVisit(player, payload.eventId);
            com.stardew.craft.gingerisland.LeoIslandHeartEvents.finish(player, payload.eventId);
            com.stardew.craft.gingerisland.FieldOffice.finish(player, payload.eventId);
            com.stardew.craft.gingerisland.Birdie.finish(player, payload.eventId);
            com.stardew.craft.gingerisland.GourmandRequests.complete(player, payload.eventId);
            com.stardew.craft.gingerisland.HutFirstParrot.finishResponse(player, payload.eventId);
            com.stardew.craft.festival.EggFestivalService.onCutsceneCompleted(player, payload.eventId);
            com.stardew.craft.festival.FlowerDanceService.onCutsceneCompleted(player, payload.eventId);
            com.stardew.craft.festival.LuauFestivalService.onCutsceneCompleted(player, payload.eventId);
            com.stardew.craft.festival.MoonlightJelliesFestivalService.onCutsceneCompleted(player, payload.eventId);
            com.stardew.craft.festival.FestivalOfIceService.onCutsceneCompleted(player, payload.eventId);
            com.stardew.craft.quest.DarkTalismanQuestService.onCutsceneCompleted(player, payload.eventId);
            com.stardew.craft.interior.PamHouse.finishDedication(player, payload.eventId);
            EventSeenData data = EventSeenData.get(player.serverLevel());
            boolean winterStarRuntimeEvent = com.stardew.craft.festival.WinterStarFestivalService
                    .onCutsceneCompleted(player, payload.eventId);
            if (!winterStarRuntimeEvent) {
                if (com.stardew.craft.npc.runtime.ElliottReadingTour.EVENT.equals(payload.eventId))
                    com.stardew.craft.npc.runtime.ElliottReadingTour.depart(player);
                if (payload.skipped && com.stardew.craft.npc.runtime.LeahPaintingLesson.EVENT.equals(payload.eventId)
                        && !data.hasSeen(player.getUUID(), payload.eventId)) {
                    com.stardew.craft.npc.runtime.LeahPaintingLesson.prize(player, true);
                }
                if (payload.skipped && "sam_composer_demo".equals(payload.eventId)
                        && !data.hasSeen(player.getUUID(), payload.eventId)) {
                    com.stardew.craft.npc.runtime.SamComposerGift.skippedDemo(player);
                }
                if (payload.skipped && !data.hasSeen(player.getUUID(), payload.eventId)) {
                    com.stardew.craft.npc.runtime.TownCeremonyAwards.heroTrophy(player, payload.eventId, true);
                }
                if ("willy_panning".equals(payload.eventId) && !data.hasSeen(player.getUUID(), payload.eventId))
                    com.stardew.craft.communitycenter.reward.panning.OrePanPointManager.finishMountainLesson(player);
                if (com.stardew.craft.communitycenter.state.FarmTownHistory.RACCOON_SONG.equals(payload.eventId))
                    com.stardew.craft.communitycenter.state.FarmTownHistory.finishRaccoonSong(player);
                data.markSeen(player.getUUID(), payload.eventId);
                if (com.stardew.craft.cutscene.data.EventRegistry.equivalentIds(payload.eventId)
                        .contains(com.stardew.craft.item.PowerSpecialItemService.SPRING_ONION_EVENT)) {
                    com.stardew.craft.item.PowerSpecialItemService.restoreSpringOnionMastery(player);
                }
                // SDV GameLocation cleanup: eventSeen_<event id> becomes an
                // active dialogue topic so every NPC with a matching entry can
                // react once, followed by the vanilla memory topics.
                com.stardew.craft.npc.runtime.NpcDialogueEventData
                        .get(player.getServer())
                        .activateEventSeen(player.getUUID(), payload.eventId);
            }

            if ("abigail_spirit_board".equals(payload.eventId)
                    && player.serverLevel().dimension() == ModDimensions.STARDEW_VALLEY) {
                com.stardew.craft.npc.runtime.NpcSpawnManager.hideForToday(player.serverLevel(), "abigail");
            }
            if ("shane_forest_cliffs".equals(payload.eventId)
                    && player.serverLevel().dimension() == ModDimensions.STARDEW_VALLEY) {
                com.stardew.craft.npc.runtime.NpcSpawnManager.hideForToday(player.serverLevel(), "shane");
            }
            if ("haley_charity_cakewalk".equals(payload.eventId)) {
                com.stardew.craft.cutscene.server.QuestItemDelivery.CAKE.clear(player);
            }
            if ("marnie_cave_carrot_delivery".equals(payload.eventId)) {
                com.stardew.craft.cutscene.server.QuestItemDelivery.CARROT.clear(player);
            }
            if (("leah_carving".equals(payload.eventId) || "leah_online_shop".equals(payload.eventId) || "leah_phone".equals(payload.eventId))
                    && player.level().dimension() == ModDimensions.STARDEW_VALLEY) {
                com.stardew.craft.interior.InteriorPortalRegistry.resolve("leah_cottage_exit").ifPresent(exit ->
                        ModTeleport.to(player, player.serverLevel(), exit.x(), exit.y(), exit.z(), exit.yaw(), exit.pitch()));
            }
            boolean girls = "bachelorettes_confrontation".equals(payload.eventId);
            if (girls || "bachelors_saloon_confrontation".equals(payload.eventId)) {
                var topics = com.stardew.craft.npc.runtime.NpcDialogueEventData.get(player.server);
                topics.activate(player.getUUID(), girls ? "dumped_Girls" : "dumped_Guys", 7);
                topics.activate(player.getUUID(), girls ? "secondChance_Girls" : "secondChance_Guys", 14);
                if (player.serverLevel().dimension() == ModDimensions.STARDEW_VALLEY) {
                    com.stardew.craft.interior.InteriorPortalRegistry.resolve(girls ? "2_willow_lane_exit" : "saloon_exit").ifPresent(exit ->
                            ModTeleport.to(player, player.serverLevel(), exit.x(), exit.y(), exit.z(), exit.yaw(), exit.pitch()));
                }
            }
            if (JodiDinner.isDinner(payload.eventId)) {
                JodiDinner.clearDelivery(player);
                // The source event exits the house after the fade. Land one block past
                // the exterior door approach to keep the player from reopening it.
                if (player.serverLevel().dimension() == ModDimensions.STARDEW_VALLEY) {
                    ModTeleport.to(player, player.serverLevel(), new BlockPos(-29, 64, 41), 0, 0);
                }
            }

            if (endsAtHome(payload.eventId, payload.skipped)) {
                com.stardew.craft.player.PassOutService.returnToHomeBed(player, player.serverLevel(), 0, 0);
                PacketDistributor.sendToPlayer(player, new CutsceneAnchorPayload("camping_home",
                        player.getX(), player.getY(), player.getZ()));
                if (player.server.isSingleplayer() && !player.server.isPublished()) {
                    com.stardew.craft.event.DimensionEventHandler.triggerAdvance(player.serverLevel(),
                            com.stardew.craft.time.StardewTimeManager.get().getCurrentTime(), payload.eventId);
                }
            }

            // Sync back full list to confirm
            var seen = data.getSeenEvents(player.getUUID());
            PacketDistributor.sendToPlayer(player, new SyncEventSeenPayload(new ArrayList<>(seen)));

            // If this was a queued wake_up event, drop it from the queue and
            // dispatch the next one (if any). No-op for other trigger types.
            com.stardew.craft.cutscene.server.WakeUpEventScheduler.onEventCompleted(
                    player, payload.eventId);
        });
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
