package com.stardew.craft.shop;

import com.stardew.craft.communitycenter.state.CCStoryFlags;
import com.stardew.craft.communitycenter.state.CommunityCenterOwnership;
import com.stardew.craft.festival.FestivalService;
import com.stardew.craft.network.ObjectDialogueService;
import com.stardew.craft.network.payload.OpenMailPayload;
import com.stardew.craft.npc.runtime.NpcFriendshipDataManager;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.player.PlayerStardewData;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.weather.WeatherManager;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;
import java.util.Map;

/**
 * Source: SDV map {@code LockedDoorWarp} actions and
 * {@code GameLocation.lockedDoorWarp}.
 */
public final class ShopHoursService {
    private static final String GUILD_NOTE = "stardewcraft.marlon.guild_notice";
    private static final String TOWN_KEY_FLAG = "HasTownKey";
    private static final String WILLY_EXTENDED_HOURS_FLAG = "willyHours";

    private static final Map<String, DoorHours> DOOR_HOURS = Map.ofEntries(
        Map.entry("wizard_tower_enter", new DoorHours(600, 2300, false, false)),
        Map.entry("leah_cottage_enter", new DoorHours(1000, 1800, false, false)),
        Map.entry("elliott_cabin_enter", new DoorHours(1000, 1800, false, false)),
        Map.entry("pierre_house_enter", new DoorHours(900, 2100, true, true)),
        Map.entry("leo_mountain_enter", new DoorHours(600, 2300, false, true)),
        Map.entry("museum_enter", new DoorHours(800, 1800, false, true)),
        Map.entry("blacksmith_enter", new DoorHours(900, 1600, false, true)),
        Map.entry("saloon_enter", new DoorHours(1200, 2400, false, true)),
        Map.entry("clinic_enter", new DoorHours(900, 1500, false, true)),
        Map.entry("carpenter_shop_enter", new DoorHours(900, 2000, false, true)),
        Map.entry("marnie_ranch_enter", new DoorHours(900, 1800, false, false)),
        Map.entry("adventurer_guild_enter", new DoorHours(1400, 2600, false, false)),
        Map.entry("fish_shop_enter", new DoorHours(900, 1700, false, false)),
        Map.entry("oasis_enter", new DoorHours(900, 2350, false, true)),
        Map.entry("joja_mart_enter", new DoorHours(900, 2300, false, true))
    );

    private ShopHoursService() {
    }

    /** @return whether the interaction was consumed because the door is closed. */
    public static boolean blockClosedPortal(ServerPlayer player, String targetId) {
        Component reason = closedPortalReason(player, targetId);
        if (reason == null) return false;
        if (reason.getContents() instanceof TranslatableContents text
                && GUILD_NOTE.equals(text.getKey())) {
            PacketDistributor.sendToPlayer(player,
                    new OpenMailPayload(GUILD_NOTE, GUILD_NOTE, "", 0, "",
                            List.of(), 0, "", "", false, 0));
        } else {
            ObjectDialogueService.show(player, reason);
        }
        return true;
    }

    /** Pure admission query for continuous portals; never opens a dialogue. */
    @javax.annotation.Nullable
    public static Component closedPortalReason(ServerPlayer player, String targetId) {
        if (player != null && com.stardew.craft.gingerisland.QiWalnutRoom.ENTER.equals(targetId)) {
            return com.stardew.craft.gingerisland.QiWalnutRoom.closedReason(player.serverLevel(), player.blockPosition());
        }
        if ("stardewcraft:elliott_cabin_enter".equals(targetId) || "stardewcraft:leah_cottage_enter".equals(targetId)) {
            targetId = targetId.substring("stardewcraft:".length());
        }
        DoorHours hours = DOOR_HOURS.get(targetId);
        if (player == null || hours == null) {
            return null;
        }

        if ("joja_mart_enter".equals(targetId) && CommunityCenterOwnership.hasReopened(player))
            return Component.translatable("stardewcraft.shop.jojamart.out_of_business");
        PlayerStardewData playerData = PlayerDataManager.getPlayerData(player);
        if ("adventurer_guild_enter".equals(targetId) && !MarlonService.canEnterGuild(player)) {
            return Component.translatable(GUILD_NOTE);
        }
        // Forest.checkAction checks the invitation before LockedDoorWarp, even with the town key.
        if (targetId.equals("wizard_tower_enter") && !playerData.hasMailFlag(CCStoryFlags.WIZARD_JUNIMO_NOTE)
                && !playerData.hasMailFlag(CCStoryFlags.JOJA_MEMBER) && !CCStoryFlags.finishedCommunityCenter(playerData)) {
            return Component.translatable("stardewcraft.shop.hours.wizard_tower_locked");
        }
        if (targetId.equals("leo_mountain_enter") && !com.stardew.craft.gingerisland.LeoMountainHouse.accessible(player))
            return Component.translatable("stardewcraft.shop.hours.locked");
        if (storesClosedForFestival()) {
            return Component.translatable("stardewcraft.shop.hours.locked");
        }

        StardewTimeManager time = StardewTimeManager.get();
        boolean hasTownKey = playerData.hasMailFlag(TOWN_KEY_FLAG)
                && !("elliott_cabin_enter".equals(targetId) && FestivalService.isPassiveVenuePresent(
                        player.serverLevel(), com.stardew.craft.festival.nightmarket.NightMarketPainterService.FESTIVAL_ID));
        if (hours.closedOnWednesday()
            && isWednesday(time.getCurrentDay())
            && !CommunityCenterOwnership.hasReopened(player)
            && !hasTownKey) {
            return Component.translatable("stardewcraft.shop.hours.closed_wednesday");
        }

        int openClock = targetId.equals("fish_shop_enter")
            && playerData.hasMailFlag(WILLY_EXTENDED_HOURS_FLAG)
            ? 800
            : hours.openClock();

        int currentMinutes = time.getCurrentTime();
        boolean duringHours = currentMinutes >= clockToMinutes(openClock)
                && currentMinutes < clockToMinutes(hours.closeClock());
        String resident = switch (targetId) {
            case "leah_cottage_enter" -> "leah";
            case "elliott_cabin_enter" -> "elliott";
            default -> null;
        };
        if (greenRainKeepsDoorOpen(player, time, hours)) return null;
        if (duringHours || hasTownKey) {
            if (resident == null || time.getCurrentSeason() == 3
                    || NpcFriendshipDataManager.get(player.serverLevel()).getPointsForNpc(player.getUUID(), resident) >= 500)
                return null;
            if (duringHours) return Component.translatable("stardewcraft.shop.hours.friends_only",
                    Component.translatable("entity.stardewcraft.npc." + resident));
        }
        if (resident != null) return Component.translatable("stardewcraft.shop.hours.locked");

        return Component.translatable(
            "stardewcraft.shop.hours.locked_range",
            timeComponent(openClock),
            timeComponent(hours.closeClock())
        );
    }

    public static boolean storesClosedForFestival() {
        StardewTimeManager time = StardewTimeManager.get();
        return FestivalService.getActiveFestivalForDate(time.getCurrentDay(), time.getCurrentSeason())
            .map(festival -> festival.startTime() < 1900)
            .orElse(false);
    }

    private static boolean greenRainKeepsDoorOpen(ServerPlayer player, StardewTimeManager time, DoorHours hours) {
        return hours.greenRainOverride()
            && time.getCurrentYear() == 1
            && WeatherManager.isGreenRainAt(player.serverLevel(), player.blockPosition());
    }

    private static boolean isWednesday(int dayOfSeason) {
        return Math.floorMod(dayOfSeason - 1, 7) == 2;
    }

    private static int clockToMinutes(int clock) {
        return (clock / 100) * 60 + clock % 100;
    }

    public static Component timeComponent(int clock) {
        int hour24 = clock / 100;
        int minute = clock % 100;
        int normalizedHour = Math.floorMod(hour24, 24);
        int hour12 = normalizedHour % 12;
        if (hour12 == 0) {
            hour12 = 12;
        }
        String meridiemKey = normalizedHour < 12
            ? "stardewcraft.shop.hours.am"
            : "stardewcraft.shop.hours.pm";
        return Component.translatable(
            "stardewcraft.shop.hours.time",
            hour12,
            String.format("%02d", minute),
            Component.translatable(meridiemKey),
            normalizedHour
        );
    }

    private record DoorHours(
        int openClock,
        int closeClock,
        boolean closedOnWednesday,
        boolean greenRainOverride
    ) {
    }
}
