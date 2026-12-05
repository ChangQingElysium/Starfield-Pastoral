package com.stardew.craft.communitycenter.state;

import com.stardew.craft.communitycenter.cutscene.AreaRestoreCutscene;
import com.stardew.craft.communitycenter.junimo.StarPlacementAnimator;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;

import java.util.UUID;

/** Farm-owned presentation progress. Donation rewards and overnight orders are paid only at deposit. */
public final class RoomRestoration {
    public static final String KEY = "stardewcraft:room_restoration";

    private RoomRestoration() {}

    private static CompoundTag rooms(UUID owner) {
        var tag = CommunityCenterSavedData.get().getAddonData(owner, KEY);
        return tag == null ? new CompoundTag() : tag;
    }

    private static void save(UUID owner, CompoundTag rooms) {
        var data = CommunityCenterSavedData.get();
        if (rooms.isEmpty()) data.removeAddonData(owner, KEY);
        else data.putAddonData(owner, KEY, rooms);
    }

    public static void queue(UUID owner, int area, int color) {
        var rooms = rooms(owner);
        var room = new CompoundTag();
        room.putInt("Color", color);
        rooms.put(Integer.toString(area), room);
        save(owner, rooms);
    }

    public static void repaired(UUID owner, int area) {
        if (owner == null) return;
        var rooms = rooms(owner);
        String key = Integer.toString(area);
        if (!rooms.contains(key)) return;
        rooms.getCompound(key).putBoolean("Repaired", true);
        save(owner, rooms);
    }

    public static int color(UUID owner, int area) {
        return owner == null ? 0 : rooms(owner).getCompound(Integer.toString(area)).getInt("Color");
    }

    public static void placed(UUID owner, int area) {
        if (owner == null) return;
        var rooms = rooms(owner);
        rooms.remove(Integer.toString(area));
        save(owner, rooms);
    }

    public static int starCount(UUID owner) {
        if (owner == null) return 0;
        var data = CommunityCenterSavedData.get();
        var rooms = rooms(owner);
        int count = 0;
        for (int area = 0; area < 6; area++)
            if (data.isAreaComplete(owner, area) && !rooms.contains(Integer.toString(area))) count++;
        return count;
    }

    public static boolean needsRepair(UUID owner, int area) {
        if (owner == null) return false;
        var room = rooms(owner).getCompound(Integer.toString(area));
        return !room.isEmpty() && !room.getBoolean("Repaired");
    }

    public static boolean pending(UUID owner) {
        return owner != null && !rooms(owner).isEmpty();
    }

    public static boolean anyNeedsRepair(UUID owner) {
        if (owner == null) return false;
        var rooms = rooms(owner);
        return rooms.getAllKeys().stream().anyMatch(key -> !rooms.getCompound(key).getBoolean("Repaired"));
    }

    public static void resume(ServerLevel level, UUID owner, BlockPos origin) {
        var rooms = rooms(owner);
        if (rooms.isEmpty() || AreaRestoreCutscene.restoring(level, owner)) return;
        boolean repairing = false;
        for (int area = 0; area < 6; area++) {
            if (!needsRepair(owner, area)) continue;
            AreaRestoreCutscene.start(level, area, owner);
            repairing = true;
        }
        // The last star goes straight onto the plaque. Never replay a finished room to get it.
        var data = CommunityCenterSavedData.get();
        if (data.areAllAreasComplete(owner)) {
            if (!repairing) StarPlacementAnimator.finishCenter(level, origin, owner);
            return;
        }
        for (int area = 0; area < 6; area++) {
            if (rooms.getCompound(Integer.toString(area)).getBoolean("Repaired"))
                StarPlacementAnimator.spawnStarCarrier(level, area, origin, owner);
        }
    }
}
