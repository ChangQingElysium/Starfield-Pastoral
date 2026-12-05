package com.stardew.craft.communitycenter.junimo;

import com.stardew.craft.entity.junimo.JunimoEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

/** Unfinished rooms' Junimos retreat and fade when a farmer comes close. */
@SuppressWarnings("null")
public class FleeFromPlayerGoal extends Goal {

    private final JunimoEntity junimo;
    private final double fleeDistance;
    private final double fleeSpeed;

    public FleeFromPlayerGoal(JunimoEntity junimo, double fleeDistance, double fleeSpeed) {
        this.junimo = junimo;
        this.fleeDistance = fleeDistance;
        this.fleeSpeed = fleeSpeed;
        this.setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        Player nearest = junimo.level().getNearestPlayer(junimo.getX(), junimo.getY(), junimo.getZ(), fleeDistance, false);
        return nearest != null && !junimo.retreating();
    }

    @Override
    public boolean canContinueToUse() {
        return !junimo.isInvisible() && !junimo.getNavigation().isDone();
    }

    @Override
    public void start() {
        Player nearest = junimo.level().getNearestPlayer(junimo.getX(), junimo.getY(), junimo.getZ(), fleeDistance, false);
        if (nearest == null) return;

        // Move in opposite direction from player
        Vec3 junimoPos = junimo.position();
        Vec3 playerPos = nearest.position();
        Vec3 awayDir = junimoPos.subtract(playerPos).normalize();
        Vec3 fleeTarget = junimoPos.add(awayDir.scale(8.0));

        junimo.getNavigation().moveTo(fleeTarget.x, junimo.getY(), fleeTarget.z, fleeSpeed);
        junimo.retreat();
    }

    @Override
    public void stop() {
        junimo.getNavigation().stop();
    }
}
