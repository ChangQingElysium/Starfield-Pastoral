package com.stardew.craft.communitycenter;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.communitycenter.menu.BundleMenu;
import com.stardew.craft.communitycenter.state.CCStoryFlags;
import com.stardew.craft.communitycenter.state.CommunityCenterOwnership;
import com.stardew.craft.communitycenter.state.CommunityCenterSavedData;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.cutscene.server.EventSeenData;
import com.stardew.craft.cutscene.server.ServerCutsceneTracker;
import com.stardew.craft.gingerisland.WillyRepairNight;
import com.stardew.craft.interior.door.DoorConnection;
import com.stardew.craft.mining.StructureLoader;
import com.stardew.craft.weather.WeatherTypeNormalizer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public final class AbandonedJojaMart {
    public static final String STRIKE = "abandoned_joja_lightning";
    public static final String FAREWELL = "abandoned_joja_farewell";
    public static final int PORTAL = 340017;
    private static final BlockPos ROOM = new BlockPos(100, -42, -31);
    public static final BlockPos NOTE = ROOM.offset(8, 1, 8);
    public static final BlockPos WATCH = new BlockPos(109, 65, -11);
    // The boards are gone. Both unobstructed 2x2 openings meet the viewer-facing wall surface.
    public static final DoorConnection DOOR = new DoorConnection(new Vec3(109, 66, -16),
            new Vec3(109, -40, -15), 2, -1, 1, 2);

    private AbandonedJojaMart() {}

    public static Set<UUID> queueRainNight(MinecraftServer server, String weather) {
        Set<UUID> viewers = new HashSet<>();
        if (server == null || !WeatherTypeNormalizer.isRain(weather)) return viewers;
        Set<UUID> scheduled = new HashSet<>();
        var players = server.getPlayerList().getPlayers();
        for (var player : players) {
            if (CommunityCenterOwnership.hasReopened(player)
                    && !CCStoryFlags.farmHasOrWillHave(player, CCStoryFlags.ABANDONED_OPEN)
                    && !CCStoryFlags.farmHasOrWillHave(player, CCStoryFlags.JOJA_MEMBER)
                    && !CCStoryFlags.farmHasOrWillHave(player, CCStoryFlags.CC_MOVIE_THEATER)) viewers.add(player.getUUID());
        }
        for (var player : players) {
            if (viewers.contains(player.getUUID()) && scheduled.add(CommunityCenterOwnership.key(player.getUUID())))
                CCStoryFlags.addFarmFlagForTomorrow(player, CCStoryFlags.ABANDONED_OPEN);
        }
        return viewers;
    }

    public static boolean canEnter(ServerPlayer player) {
        return player.level().dimension() == ModDimensions.STARDEW_VALLEY
                && CCStoryFlags.farmHasFlag(player, CCStoryFlags.ABANDONED_OPEN)
                && !CCStoryFlags.farmHasFlag(player, CCStoryFlags.JOJA_MEMBER)
                && !CCStoryFlags.farmHasFlag(player, CCStoryFlags.CC_MOVIE_THEATER);
    }

    /** A farmer already in this room can leave after a membership change, overnight repair or relog. */
    public static boolean canReturn(ServerPlayer player) {
        if (player.level().dimension() != ModDimensions.STARDEW_VALLEY) return false;
        BlockPos pos = player.blockPosition();
        return pos.getX() >= ROOM.getX() && pos.getX() < ROOM.getX() + 18
                && pos.getY() >= ROOM.getY() && pos.getY() < ROOM.getY() + 7
                && pos.getZ() >= ROOM.getZ() && pos.getZ() < ROOM.getZ() + 17;
    }

    private static boolean ensureRoom(ServerLevel level) {
        if (level.getBlockState(ROOM).is(ModBlocks.ABANDONED_JOJA_FIXTURE.get())) {
            com.stardew.craft.communitycenter.restore.AbandonedJojaInterior.update(level, ROOM);
            return true;
        }
        // All 2,142 cells are unvaried building dirt in the shipped r.0.-1 pregen.
        var base = ModBlocks.DIRT.get().defaultBlockState();
        for (var pos : BlockPos.betweenClosed(ROOM, ROOM.offset(17, 6, 16))) {
            var state = level.getBlockState(pos);
            if (state != base && state != com.stardew.craft.block.terrain.TerrainWorldUpgrade.varied(base, level.getSeed(), pos))
                return false;
        }
        return StructureLoader.loadAndPlaceWithResult(level,
                "data/stardewcraft/structures/interior/abandoned_joja.schem", ROOM);
    }

    public static boolean prepareView(ServerPlayer player) {
        if (!canEnter(player) || WillyRepairNight.beforeJojaStrike(player) || !ensureRoom(player.serverLevel())) return false;
        if (canReturn(player)) restoreIfReady(player);
        return true;
    }

    // Door previews also run for players still outside. Only an actual visit can recover a lost booking.
    static void restoreIfReady(ServerPlayer player) {
        var data = CommunityCenterSavedData.get();
        UUID id = player.getUUID();
        boolean done = data.isAreaComplete(id, 6);
        if (!done && (data.countFilledSlots(id, 36) == 0 || !data.isBundleComplete(id, 36))) return;
        var record = data.getAddonData(id, CCStoryFlags.CINEMA_RECORD);
        if (record != null && (record.getBoolean("Joja") || record.getBoolean("FarewellSent"))) return;

        UUID farm = CommunityCenterOwnership.key(id);
        var members = player.serverLevel().players().stream()
                .filter(other -> CommunityCenterOwnership.shares(other.getUUID(), farm)).toList();
        if (members.stream().anyMatch(AbandonedJojaMart::usingNote) || ServerCutsceneTracker.isActive(id)) return;
        if (!done) {
            data.markBundleAllSlotsComplete(id, 36);
            data.markAreaComplete(id, 6);
        }
        if (!CCStoryFlags.farmHasOrWillHave(player, CCStoryFlags.CC_MOVIE_THEATER)) {
            finishBundle(player);
            record = data.getAddonData(id, CCStoryFlags.CINEMA_RECORD);
        }
        if (record == null) return;
        var seen = EventSeenData.get(player.serverLevel());
        // Older saves only tracked the donor's event. Don't replay it to later visitors.
        boolean sent = record.hasUUID("Donor") && seen.hasSeen(record.getUUID("Donor"), FAREWELL);
        if (!sent) {
            var audience = members.stream().filter(AbandonedJojaMart::canReturn).toList();
            for (var viewer : audience) {
                if (ServerCutsceneTracker.isActive(viewer.getUUID()) || seen.hasSeen(viewer.getUUID(), FAREWELL)) continue;
                sent |= ServerCutsceneTracker.startEvent(viewer, FAREWELL);
            }
        }
        if (sent) {
            record.putBoolean("FarewellSent", true);
            data.putAddonData(id, CCStoryFlags.CINEMA_RECORD, record);
        }
    }

    private static boolean usingNote(ServerPlayer player) {
        return player.containerMenu instanceof BundleMenu menu && menu.getAreaId() == 6 && !menu.isReadOnly();
    }

    private static final java.util.Map<ServerPlayer, Boolean> hiddenNotes = new java.util.WeakHashMap<>();

    public static void chunkSent(net.neoforged.neoforge.event.level.ChunkWatchEvent.Sent event) {
        if (event.getPos().equals(new net.minecraft.world.level.ChunkPos(NOTE)))
            hiddenNotes.remove(event.getPlayer());
    }

    public static void updateBlocks(ServerPlayer player, boolean broken) {
        var level = player.serverLevel();
        Boolean hide = !broken || CommunityCenterSavedData.get().isAreaComplete(player.getUUID(), 6);
        if (hide.equals(hiddenNotes.put(player, hide))) return;
        player.connection.send(new ClientboundBlockUpdatePacket(NOTE, hide ? Blocks.AIR.defaultBlockState() : level.getBlockState(NOTE)));
    }

    public static boolean atNote(ServerPlayer player) {
        return canEnter(player) && NOTE.closerToCenterThan(player.position(), 6)
                && player.serverLevel().getBlockState(NOTE).is(ModBlocks.JUNIMO_NOTE.get());
    }

    public static boolean canOpenNote(ServerPlayer player) {
        if (!atNote(player) || CommunityCenterSavedData.get().isAreaComplete(player.getUUID(), 6)) return false;
        var farm = CommunityCenterOwnership.key(player.getUUID());
        return player.serverLevel().players().stream().noneMatch(other -> other != player
                && CommunityCenterOwnership.shares(other.getUUID(), farm)
                && usingNote(other));
    }

    public static void finishBundle(ServerPlayer player) {
        CCStoryFlags.scheduleMovieTheater(player, false);
        for (var member : player.serverLevel().players())
            if (CommunityCenterOwnership.shares(member.getUUID(), CommunityCenterOwnership.key(player.getUUID())))
                com.stardew.craft.communitycenter.network.BundleSyncPayload.sendFullSync(member);
    }
}
