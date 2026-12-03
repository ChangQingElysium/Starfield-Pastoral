package com.stardew.craft.cutscene.command;

import com.stardew.craft.block.decor.FrogTerrariumBlock;
import com.stardew.craft.cutscene.runtime.CutsceneAnchorRegistry;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.animal.frog.Frog;
import net.minecraft.world.phys.Vec3;

/** Lift the frog over the lip of the terrarium and land beside the farmer. */
public final class FrogTankEscapeCommand implements EventCommand {
    private Vec3 start, landing;
    private Frog frog;
    private int tick;

    @Override
    public void start(EventPlayer scene) {
        var level = Minecraft.getInstance().level;
        var tank = CutsceneAnchorRegistry.get("frog_tank");
        var farmer = scene.getActor("farmer");
        if (level == null || tank == null || farmer == null) return;
        var cell = BlockPos.containing(tank);
        var state = level.getBlockState(cell);
        if (!(state.getBlock() instanceof FrogTerrariumBlock)) return;
        TemporaryBlockCommand.showState(level, cell, state.setValue(FrogTerrariumBlock.DISPLAY, FrogTerrariumBlock.EMPTY));
        var facing = state.getValue(FrogTerrariumBlock.FACING);
        var belly = new Vec3((5.5 - 8) / 16, 7.0 / 16, (6.0 - 8) / 16);
        start = net.minecraft.world.phys.Vec3.atBottomCenterOf(cell).add(belly.yRot((float)Math.toRadians(180 - facing.toYRot())));
        var direction = farmer.position().subtract(start).multiply(1, 0, 1).normalize();
        landing = farmer.position().subtract(direction.scale(.46));
        float yaw = (float) Math.toDegrees(Math.atan2(-direction.x, direction.z));
        new SpawnEntityCommand("rescued_frog", "rescued_frog", start.x, start.y, start.z, 0, yaw, null).start(scene);
        frog = (Frog) scene.getActor("rescued_frog");
        if (frog != null) frog.setPose(net.minecraft.world.entity.Pose.LONG_JUMPING);
        tick = 0;
    }

    @Override public void tick(EventPlayer scene) {
        if (frog == null) return;
        double t = ++tick / 14.0;
        // Rise inside the glass before crossing its upper frame.
        var travel = start.lerp(landing, t * t);
        double height = net.minecraft.util.Mth.lerp(t, start.y, landing.y) + 6.4 * t * (1 - t);
        frog.setPos(travel.x, height, travel.z);
        if (tick == 14) frog.setPose(net.minecraft.world.entity.Pose.STANDING);
    }

    @Override public boolean isComplete() { return frog == null || tick >= 14; }
}
