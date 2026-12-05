package com.stardew.craft.client.animal;

import com.stardew.craft.horse.StableHorseVisual;
import com.stardew.craft.model.ModelAnimation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.phys.Vec3;

/** Advance once per client entity tick, independent of camera, rider order and frame rate. */
final class StableHorseMotion {
    static final float SCALE = 1.12f;
    private Vec3 last;
    private float yaw;
    private boolean mounted, airborne, grazing, chewing;
    private int tick, start;
    private String action = "idle";
    private double stride, previousStride, speed;

    private void play(String clip) {
        action = clip;
        start = tick;
    }

    void tick(Horse horse) {
        tick++;
        var pos = horse.position();
        boolean reset = last == null || pos.distanceToSqr(last) > 9;
        boolean riding = horse.isVehicle();
        boolean flying = !horse.onGround() && !horse.isInWater() && !horse.isPassenger();
        int chew = ((StableHorseVisual)horse).stardewcraft$horsePose();
        boolean eating = horse.isEating() && chew == 0;
        float turn = Mth.wrapDegrees(horse.yBodyRot - yaw);
        double distance = reset ? 0 : pos.subtract(last).horizontalDistance();
        last = pos;
        yaw = horse.yBodyRot;
        if (reset) {
            mounted = riding;
            airborne = flying;
            grazing = eating;
            chewing = false;
            speed = stride = 0;
            play("idle");
        }
        previousStride = stride;
        speed += (distance - speed) * .55;
        int age = tick - start;
        if (chew > 0) {
            if (!chewing) {
                play("carrot");
                start -= 30 - chew;
            }
        } else if (flying) {
            if (!airborne) play("takeoff");
            else if (!action.equals("takeoff") || age >= 5) {
                if (!action.equals("air")) play("air");
            }
        } else if (airborne) play("land");
        else if (action.equals("land") && age < 7) { /* finish hoof contact */ }
        else if (speed > .018 && !eating) {
            String gait = speed > .30 ? "gallop" : speed > .105 ? "trot" : "walk";
            if (!action.equals(gait)) play(gait);
            // Authored stance travel in model units per complete stride.
            double travel = switch (gait) {
                case "walk" -> 6.78 * 1.20;
                case "trot" -> 22.78 * .72;
                default -> 66.43 * .42;
            };
            stride += distance * 16 / (SCALE * travel);
        } else if (mounted != riding) play(riding ? "mount" : "dismount");
        else if (eating) {
            if (!grazing) play("lower");
            else if (!action.equals("lower") || age >= 13) {
                if (!action.equals("graze")) play("graze");
            }
        } else if (grazing) play("raise");
        else if (walking()) play("stop");
        else if (Math.abs(turn) > 6 && (action.equals("idle") || age >= 16)) play(turn < 0 ? "turn_left" : "turn_right");
        else if (action.equals("idle")) {
            if (age >= 100 + Math.floorMod(horse.getId(), 48))
                play(!riding && (tick / 100 % 2 == 0) ? "look_back" : "swish");
        } else if (age >= switch (action) {
            case "mount", "dismount", "turn_left", "turn_right" -> 16;
            case "stop", "raise" -> 13;
            case "look_back" -> 32;
            case "swish" -> 28;
            default -> 0;
        }) play("idle");
        mounted = riding;
        airborne = flying;
        grazing = eating;
        chewing = chew > 0;
    }

    private boolean walking() {
        return action.equals("walk") || action.equals("trot") || action.equals("gallop");
    }

    ModelAnimation sample(float partial) {
        double time = (tick - start + partial) / 20.0;
        if (walking()) {
            double period = action.equals("walk") ? 1.2 : action.equals("trot") ? .72 : .42;
            return ModelAnimation.loop(action).withTime(Mth.lerp(partial, previousStride, stride) * period);
        }
        if (action.equals("idle") || action.equals("graze")) return ModelAnimation.loop(action).withTime(time);
        return ModelAnimation.at(action, time);
    }
}
