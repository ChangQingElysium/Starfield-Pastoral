package com.stardew.craft.festival;

import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.network.payload.HudHintPayload;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.warp.ModTeleport;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.UUID;

/** An absent guest leaves with their own household once the visit they attended has ended. */
final class FestivalHomecoming {
    record Visit(String festival, int year, int season, int day) {
        static Visit of(FestivalSessionState session) {
            return new Visit(session.festivalId(), session.year(), session.season(), session.day());
        }

        static Visit load(CompoundTag tag) {
            return new Visit(tag.getString("Festival"), tag.getInt("Year"), tag.getInt("Season"), tag.getInt("Day"));
        }

        CompoundTag save() {
            var tag = new CompoundTag();
            tag.putString("Festival", festival);
            tag.putInt("Year", year);
            tag.putInt("Season", season);
            tag.putInt("Day", day);
            return tag;
        }

        boolean stillOpen(FestivalSessionState session, UUID guest, int currentYear, int currentSeason, int currentDay) {
            return year == currentYear && season == currentSeason && day == currentDay && session != null
                && equals(of(session)) && session.hasActiveParticipant(guest);
        }
    }

    private FestivalHomecoming() {}

    // Also cover guests already in an open venue when upgrading an existing world.
    static void onDisconnect(ServerPlayer player) {
        var festival = ActiveFestivalHandlers.getParticipating(player).orElse(null);
        if (festival == null || FestivalService.isDebugActiveFestival(festival.festivalId())) return;
        var data = FestivalWorldData.get(player.serverLevel());
        data.getSession(festival.festivalId()).ifPresent(session -> data.rememberVisit(player.getUUID(), session));
    }

    static void onReconnect(ServerPlayer player) {
        var data = FestivalWorldData.get(player.serverLevel());
        var visit = data.visitFor(player.getUUID());
        if (visit == null) return;
        var session = data.getSession(visit.festival()).orElse(null);
        var time = StardewTimeManager.get();
        if (visit.stillOpen(session, player.getUUID(), time.getCurrentYear(), time.getCurrentSeason(), time.getCurrentDay())) return;
        if (player.level().dimension() == ModDimensions.STARDEW_VALLEY) sendHome(player, visit.festival());
        else data.forgetVisit(player.getUUID(), visit);
    }

    static void sendHome(ServerPlayer player, String festival) {
        var farm = FarmInstanceRegistry.get(player.server).getFarmForPlayer(player.getUUID());
        var level = player.server.getLevel(ModDimensions.STARDEW_VALLEY);
        boolean spiritVisit = SpiritEveFestivalService.FESTIVAL_ID.equals(festival);
        // A registered farm can still be waiting for its first terrain placement.
        // Do not teleport a festival visitor into an empty instance.
        boolean farmUnavailable = farm == null || (spiritVisit && !farm.isInitialized());
        if (farmUnavailable || level == null) {
            if (WinterStarFestivalService.FESTIVAL_ID.equals(festival)) {
                HudHintPayload.send(player, "stardewcraft.warp.farm.unavailable");
            } else {
                player.displayClientMessage(Component.translatable("stardewcraft.warp.farm.unavailable"), true);
            }
            if (farmUnavailable) {
                if (spiritVisit && level != null && player.serverLevel() == level)
                    SpiritEveFestivalService.moveToLastOutsideEntry(level, player);
                if (level != null && player.serverLevel() == level && EggFestivalService.FESTIVAL_ID.equals(festival))
                    EggFestivalService.returnOutsideWithoutFarm(level, player);
                if (level != null && player.serverLevel() == level && MoonlightJelliesFestivalService.FESTIVAL_ID.equals(festival))
                    MoonlightJelliesFestivalService.moveToLastOutsideEntry(level, player);
                forgetReturn(player, festival);
            }
            return;
        }
        ModTeleport.to(player, level, farm.festivalReturnPoint(level, player.getUUID()), farm.getSpawnYaw(), 0.0F);
        forgetReturn(player, festival);
    }

    private static void forgetReturn(ServerPlayer player, String festival) {
        var data = FestivalWorldData.get(player.serverLevel());
        var visit = data.visitFor(player.getUUID());
        if (visit != null && visit.festival().equals(festival)) data.forgetVisit(player.getUUID(), visit);
    }
}
