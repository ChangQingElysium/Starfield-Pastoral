package com.stardew.craft.cutscene.command;

import com.stardew.craft.cutscene.runtime.EventPlayer;
import com.stardew.craft.interior.InteriorSubspaceManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * teleport_cc: requests server to teleport the real player into the Community Center interior.
 * Blocks until the player has actually arrived (position check) and chunks are loaded.
 * JSON: {"cmd":"teleport_cc"}
 */
public class TeleportCCCommand implements EventCommand {

    private static final int MAX_WAIT_TICKS = 20 * 30;

    private boolean sent;
    private int waitTicks;
    private boolean done;

    @Override
    public void start(EventPlayer player) {
        sent = false;
        waitTicks = 0;
        done = false;
    }

    @Override
    public void tick(EventPlayer player) {
        if (done) return;

        if (!sent) {
            player.markRealPlayerMovedByServer();
            player.sendServerAction("teleport_cc", "");
            sent = true;
            return;
        }

        waitTicks++;

        // Check if player has arrived in CC interior
        LocalPlayer localPlayer = Minecraft.getInstance().player;
        if (localPlayer != null && hasArrived(localPlayer.position(),
                com.stardew.craft.cutscene.runtime.CutsceneAnchorRegistry.get("cc_interior"),
                localPlayer.level()::hasChunk)) {
            done = true;
            return;
        }

        if (waitTicks > MAX_WAIT_TICKS) {
            throw new IllegalStateException("Community Center cutscene teleport did not receive a loaded destination");
        }
    }

    /** The town is also above Y=50. Require the server's actual per-player room, not height. */
    static boolean hasArrived(Vec3 position, Vec3 origin, java.util.function.BiPredicate<Integer, Integer> chunkLoaded) {
        if (origin == null) return false;
        var end = origin.add(InteriorSubspaceManager.CC_WIDTH, InteriorSubspaceManager.CC_HEIGHT,
                InteriorSubspaceManager.CC_LENGTH);
        if (!new AABB(origin, end).contains(position)) return false;
        // Actors and cameras cover the room, not just the player's entry chunk.
        var min = BlockPos.containing(origin);
        var max = BlockPos.containing(end).offset(-1, -1, -1);
        for (int x = min.getX() >> 4; x <= max.getX() >> 4; x++) {
            for (int z = min.getZ() >> 4; z <= max.getZ() >> 4; z++) {
                if (!chunkLoaded.test(x, z)) return false;
            }
        }
        return true;
    }

    @Override
    public boolean isComplete() {
        return done;
    }
}
