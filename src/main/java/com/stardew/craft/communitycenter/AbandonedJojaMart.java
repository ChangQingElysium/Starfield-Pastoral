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
    public static final DoorConnection DOOR = new DoorConnection(new Vec3(109, 66, -15.58),
            new Vec3(109, -40, -15.55), 1.85, -1, 1, 2);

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
        boolean done = CommunityCenterSavedData.get().isAreaComplete(player.getUUID(), 6);
        if (done && NOTE.closerToCenterThan(player.position(), 12) && player.containerMenu == player.inventoryMenu
                && !ServerCutsceneTracker.isActive(player.getUUID())) {
            var record = CommunityCenterSavedData.get().getAddonData(player.getUUID(), CCStoryFlags.CINEMA_RECORD);
            if (record != null && record.hasUUID("Donor") && record.getUUID("Donor").equals(player.getUUID())
                    && !EventSeenData.get(player.serverLevel()).hasSeen(player.getUUID(), FAREWELL))
                ServerCutsceneTracker.startEvent(player, FAREWELL);
        }
        return true;
    }

    private record View(boolean broken, boolean hideNote, java.util.List<net.minecraft.world.level.block.state.BlockState> doors) {}
    private static final java.util.Map<ServerPlayer, View> lastView = new java.util.WeakHashMap<>();

    public static void chunkSent(net.neoforged.neoforge.event.level.ChunkWatchEvent.Sent event) {
        if (event.getPos().equals(new net.minecraft.world.level.ChunkPos(NOTE)))
            lastView.remove(event.getPlayer());
    }

    public static void updateBlocks(ServerPlayer player, boolean broken) {
        var level = player.serverLevel();
        var door = new BlockPos(108,65,-17);
        var cells = java.util.List.of(door, door.above(), door.east(), door.east().above());
        var states = cells.stream().map(level::getBlockState).toList();
        boolean hideNote = !broken || CommunityCenterSavedData.get().isAreaComplete(player.getUUID(), 6);
        var view = new View(broken, hideNote, states);
        if (view.equals(lastView.put(player, view))) return;
        for (int i = 0; i < cells.size(); i++)
            player.connection.send(new ClientboundBlockUpdatePacket(cells.get(i),
                    broken ? Blocks.AIR.defaultBlockState() : states.get(i)));
        player.connection.send(new ClientboundBlockUpdatePacket(NOTE,
                hideNote ? Blocks.AIR.defaultBlockState() : level.getBlockState(NOTE)));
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
                && other.containerMenu instanceof BundleMenu menu && menu.getAreaId() == 6 && !menu.isReadOnly());
    }

    public static void finishBundle(ServerPlayer player) {
        CCStoryFlags.scheduleMovieTheater(player, false);
        for (var member : player.serverLevel().players())
            if (CommunityCenterOwnership.shares(member.getUUID(), CommunityCenterOwnership.key(player.getUUID())))
                com.stardew.craft.communitycenter.network.BundleSyncPayload.sendFullSync(member);
    }
}
