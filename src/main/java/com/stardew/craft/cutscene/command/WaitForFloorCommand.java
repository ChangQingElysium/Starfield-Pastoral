package com.stardew.craft.cutscene.command;

import com.stardew.craft.cutscene.runtime.CutsceneAnchorRegistry;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

/** Keep the current fade over an interior while its floor is being streamed and meshed. */
final class WaitForFloorCommand implements EventCommand {
    private final String anchor;
    private BlockPos floor;
    private boolean visible;
    private int waiting;

    WaitForFloorCommand(String anchor) { this.anchor = anchor; }

    @Override public void start(EventPlayer player) {
        var feet = CutsceneAnchorRegistry.get(anchor);
        if (feet == null) throw new IllegalStateException("Missing floor anchor " + anchor);
        floor = BlockPos.containing(feet).below();
    }

    @Override public void tick(EventPlayer player) {
        var mc = Minecraft.getInstance();
        visible = mc.level != null && mc.level.hasChunkAt(floor) && !mc.level.isEmptyBlock(floor)
                && mc.levelRenderer.isSectionCompiled(floor);
        if (!visible && ++waiting >= 600) throw new IllegalStateException("Interior floor did not load at " + floor);
    }

    @Override public boolean isComplete() { return visible; }
}
