package com.stardew.craft.client.tool;

import com.stardew.craft.client.tool.MiningStroke.Frame;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;

/** Tick-based inertia shared by the held mining tools. */
final class ToolHandTravel {
    private final Spring turn = new Spring();
    private final Spring tilt = new Spring();
    private final Spring sideStep = new Spring();
    private final Spring stride = new Spring();
    private final Spring sprint = new Spring();
    private float pitch, yaw, step, oldStep;

    void reset(LocalPlayer player) {
        turn.clear();
        tilt.clear();
        sideStep.clear();
        stride.clear();
        sprint.clear();
        pitch = player == null ? 0 : player.getXRot();
        yaw = player == null ? 0 : player.getYRot();
        step = oldStep = 0;
    }

    void tick(LocalPlayer player) {
        float newYaw = player.getYRot();
        float newPitch = player.getXRot();
        var v = player.getDeltaMovement();
        float angle = newYaw * Mth.DEG_TO_RAD;
        float lateral = (float) (Mth.cos(angle) * v.x + Mth.sin(angle) * v.z);
        turn.step(Mth.clamp(Mth.wrapDegrees(newYaw - yaw) * -.65f, -11, 11));
        tilt.step(Mth.clamp((newPitch - pitch) * -.70f, -8, 8));
        sideStep.step(Mth.clamp(7 * lateral, -.85f, .85f));
        stride.step(Mth.clamp(player.walkAnimation.speed() / .44f, 0, 1.15f));
        sprint.step(player.isSprinting() && player.onGround() ? 1 : 0);
        oldStep = step;
        if (player.onGround()) step += .61f * Math.max(0, stride.current) + .18f * Math.max(0, sprint.current);
        yaw = newYaw;
        pitch = newPitch;
    }

    Frame carry(FarmToolKind kind, int side, float t) {
        float phase = Mth.lerp(t, oldStep, step);
        float speed = Math.max(0, stride.at(t));
        float run = Mth.clamp(sprint.at(t), 0, 1);
        float sway = Mth.sin(phase) * speed * (1 + .35f * run);
        float rise = (Mth.cos(phase * 2) * .5f - .2f) * speed;
        float lag = turn.at(t) * side;
        float lean = sideStep.at(t) * side;
        float nod = tilt.at(t);
        if (kind == FarmToolKind.PICKAXE) {
            return PickHandPose.carry(run, sway, rise, lag, lean, nod);
        }
        if (!kind.mines()) return FieldToolHandPose.carry(kind, run, sway, rise, lag, lean, nod);
        return AxeHandPose.frame(.021f*sway + .020f*lean + .0035f*lag + .038f*run,
                .019f*rise + .0038f*nod - .059f*run, .019f*sway + .045f*run,
                3.3f*rise + .56f*nod + 8*run,
                -2.3f*sway + lag*.75f, 3.5f*sway + 5*lean - 9*run,
                -1.5f*rise - .44f*nod - 4*run, .7f*sway - .29f*lag, -2.2f*sway - 2*lean);
    }

    private static final class Spring {
        private float previous, current, velocity;

        void clear() {
            previous = current = velocity = 0;
        }

        void step(float target) {
            previous = current;
            velocity = .52f * velocity + .28f * (target - current);
            current += velocity;
        }

        float at(float t) {
            return Mth.lerp(t, previous, current);
        }
    }
}
