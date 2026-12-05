package com.stardew.craft.cutscene.command;

import com.stardew.craft.cutscene.runtime.EventPlayer;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/** Move the spectator under the fade. ServerCutsceneTracker keeps the original return point. */
public final class SceneLocationCommand implements EventCommand {
    private Vec3 feet;
    private final String action;
    private final String anchor;
    private final java.util.List<BlockPos> visibleBlocks;
    private int waiting;
    private boolean arrived;

    public SceneLocationCommand(double x, double y, double z, java.util.List<BlockPos> visibleBlocks) {
        action = "scene_location";
        anchor = null;
        feet = new Vec3(x, y, z);
        this.visibleBlocks = visibleBlocks.isEmpty() ? java.util.List.of(BlockPos.containing(feet).below()) : java.util.List.copyOf(visibleBlocks);
    }

    public SceneLocationCommand(String action, String anchor) {
        this.action = action;
        this.anchor = anchor;
        this.visibleBlocks = java.util.List.of();
    }

    @Override
    public void start(EventPlayer player) {
        waiting = 0;
        arrived = false;
        if ("scene_sam_show".equals(action)) {
            feet = Vec3.atBottomCenterOf(com.stardew.craft.cutscene.server.SamConcert.LANDING);
            player.enterSamShow();
            player.sendServerAction(action, "");
        } else if (anchor != null) {
            feet = com.stardew.craft.cutscene.runtime.CutsceneAnchorRegistry.get(anchor);
            if (feet == null) throw new IllegalStateException("Missing cutscene anchor " + anchor);
            player.sendServerAction(action, "");
        } else {
            player.sendServerAction(action, feet.x + "," + feet.y + "," + feet.z);
        }
    }

    @Override
    public void tick(EventPlayer player) {
        var mc = Minecraft.getInstance();
        if (mc.player != null && mc.level != null
                && (!"scene_farm_spawn".equals(action) || mc.level.dimension() == com.stardew.craft.core.ModDimensions.STARDEW_VALLEY)
                && (!"scene_sam_show".equals(action) || mc.level.dimension() == com.stardew.craft.cutscene.server.SamConcert.VENUE)
                && mc.player.position().distanceToSqr(feet) < 2) {
            var cell = BlockPos.containing(feet);
            arrived = visibleBlocks.isEmpty() ? mc.levelRenderer.isSectionCompiled(cell.below())
                    : visibleBlocks.stream().allMatch(mc.levelRenderer::isSectionCompiled);
            for (int x = (cell.getX() - 12) >> 4; x <= (cell.getX() + 12) >> 4; x++) {
                for (int z = (cell.getZ() - 12) >> 4; z <= (cell.getZ() + 12) >> 4; z++) {
                    arrived &= mc.level.hasChunk(x, z);
                }
            }
        }
        if (!arrived && ++waiting >= 600)
            throw new IllegalStateException("Cutscene location did not load at " + feet);
    }

    @Override public boolean isComplete() { return arrived; }
}
