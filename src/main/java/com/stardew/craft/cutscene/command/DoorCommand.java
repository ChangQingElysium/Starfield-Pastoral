package com.stardew.craft.cutscene.command;

import com.stardew.craft.cutscene.runtime.EventPlayer;

/**
 * door: opens or closes an existing server-side door block.
 * JSON: {"cmd":"door", "x":-19, "y":39, "z":32, "open":true}
 */
public class DoorCommand implements EventCommand {

    private final int x;
    private final int y;
    private final int z;
    private final boolean open;

    private final boolean local;
    private final String anchor;

    public DoorCommand(int x, int y, int z, boolean open) {
        this(x, y, z, open, false, null);
    }

    public DoorCommand(int x, int y, int z, boolean open, boolean local) {
        this(x, y, z, open, local, null);
    }

    public DoorCommand(int x, int y, int z, boolean open, boolean local, String anchor) {
        this.anchor = anchor;
        this.local = local;
        this.x = x;
        this.y = y;
        this.z = z;
        this.open = open;
    }

    @Override
    public void start(EventPlayer player) {
        if (local) {
            var origin = com.stardew.craft.cutscene.runtime.CutsceneAnchorRegistry.get(anchor);
            if (anchor != null && origin == null) return;
            var pos = new net.minecraft.core.BlockPos(x, y, z);
            if (origin != null) pos = pos.offset(net.minecraft.core.BlockPos.containing(origin));
            TemporaryBlockCommand.showDoor(pos, open);
            return;
        }
        player.sendServerAction("door", x + "," + y + "," + z + ":" + open);
    }

    @Override public void tick(EventPlayer player) {}
    @Override public boolean isComplete() { return true; }
    @Override public boolean isStateCommand() { return !local; }

    @Override
    public void onSkip(EventPlayer player) {
        start(player);
    }
}
