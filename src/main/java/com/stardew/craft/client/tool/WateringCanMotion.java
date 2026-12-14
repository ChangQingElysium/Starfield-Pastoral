package com.stardew.craft.client.tool;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.item.tool.FarmToolRelease;
import com.stardew.craft.item.tool.WateringCanItem;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

import static com.stardew.craft.client.tool.FarmToolMotion.smooth;
import static com.stardew.craft.client.tool.MiningStroke.Vec;
import static com.stardew.craft.client.tool.MiningStroke.ZERO;

/** Carry a little weight at the rear loop. The forearm reaches first, then the wrist tips the rose. */
public final class WateringCanMotion {
    record Pose(MiningStroke.Frame arm, float tip) {
        Pose toward(Pose other, float t) {
            return new Pose(arm.toward(other.arm, t), tip + (other.tip - tip) * t);
        }

        void orientCan(PoseStack pose, int side) {
            arm.orientHaft(pose, side);
            pose.mulPose(Axis.XP.rotationDegrees(16));
            pose.mulPose(Axis.YP.rotationDegrees(side > 0 ? -28 : -152));
            pose.mulPose(Axis.ZP.rotationDegrees(tip));
            pose.scale(.79f, .79f, .79f);
            // ItemRenderer centers at (8,8,8). Seat the center of the vertical rear grip in the palm.
            pose.translate(-7.5f / 16, 1.5f / 16, 0);
        }
    }

    static final Pose REST = new Pose(MiningStroke.REST, 0);
    // Gather the can against the hip, then brace the wrist against the weight of the water.
    private static final Pose SAG = pose(.032f, -.079f, .039f, -2, 1, -4, -9, 6, -7, 12);
    private static final Pose GATHER = pose(.067f, -.041f, .067f, 12, -4, -6, 2, -3, -3, -7);
    private static final Pose READY = pose(.041f, .052f, -.034f, 13, 3, 3, 5, -4, -5, -19);
    private static final Pose BRACE = pose(.073f, .041f, -.052f, 19, 2, 4, 8, -8, -4, -31);
    private static final Pose REACH = pose(-.119f, .089f, -.207f, 7, -2, 7, -3, -8, 2, -3);
    private static final Pose POUR = pose(-.159f, .126f, -.249f, -6, -7, 8, 3, -1, 4, 57);
    private static final Pose DRAIN = pose(-.149f, .117f, -.237f, -9, -6, 7, 6, -2, 5, 59);
    private static final Pose CATCH = pose(-.052f, .027f, -.112f, 3, -4, 3, 0, -2, 2, 7);
    private static final Pose DIP = pose(-.097f, -.095f, -.209f, -28, -4, 6, -3, -1, -3, 29);
    private static final Pose LIFT = pose(-.067f, .102f, -.123f, 9, -3, 4, 3, -3, 4, -4);

    private WateringCanMotion() {}

    public static boolean matches(ItemStack stack) {
        return stack.getItem() instanceof WateringCanItem;
    }

    private static Pose pose(float x, float y, float z, float pitch, float yaw, float roll,
                             float wristPitch, float wristYaw, float wristRoll, float tip) {
        var arm = new Vec(-27 - .8f * pitch, yaw * 1.3f, roll);
        var body = new Vec(yaw, -2 - roll, -.4f * tip);
        return new Pose(new MiningStroke.Frame(new Vec(x, y, z), new Vec(0, yaw, roll),
                new Vec(wristPitch, wristYaw, wristRoll), arm, body, pitch), tip);
    }

    static Pose sample(AbstractClientPlayer player, InteractionHand hand, ItemStack stack, float partial) {
        if (!player.getItemInHand(hand).is(stack.getItem())) return REST;
        var release = FarmToolRelease.current(player, hand, stack.getItem());
        if (player.isUsingItem() && player.getUsedItemHand() == hand) {
            int ticks = player.getTicksUsingItem();
            if (player.isLocalPlayer() || release == null || player.tickCount - ticks >= release.started()) {
                float age = ticks + partial;
                if (WateringCanItem.isRefilling(player.getUseItem())) return refill(age);
                int whole = WateringCanItem.effectiveChargeTicks(stack, ticks);
                float step = WateringCanItem.effectiveChargeTicks(stack, ticks + 1) - whole;
                return held(stack, whole + partial * step);
            }
        }
        return release == null ? REST : pour(held(stack, release.heldTicks()), release.progress(player, partial));
    }

    private static Pose held(ItemStack stack, float ticks) {
        var can = (WateringCanItem) stack.getItem();
        int interval = WateringCanItem.ticksPerChargeLevel(stack);
        int level = Math.min((int) ticks / interval, can.getEffectiveMaxChargeLevel(stack));
        var gathered = ready(ticks);
        if (level == 0) return gathered;
        float strength = level - 1 + smooth((ticks - level * interval) / 3);
        return gathered.toward(BRACE, strength / (strength + 1.1f));
    }

    static Pose ready(float ticks) {
        if (ticks < 2.8f) return REST.toward(SAG, smooth(ticks / 2.8f));
        if (ticks < 5.5f) return SAG.toward(GATHER, smooth((ticks - 2.8f) / 2.7f));
        return GATHER.toward(READY, smooth((ticks - 5.5f) / 4.5f));
    }

    static Pose refill(float ticks) {
        if (ticks < 2) return REST.toward(GATHER, smooth(ticks / 2));
        if (ticks < 7) return GATHER.toward(DIP, smooth((ticks - 2) / 5));
        if (ticks < 12) return DIP;
        if (ticks < 17) return DIP.toward(LIFT, smooth((ticks - 12) / 5));
        return LIFT.toward(REST, smooth((ticks - 17) / 3));
    }

    static Pose pour(Pose start, float t) {
        if (t < .23f) return start.toward(REACH, smooth(t / .23f));
        if (t < .46f) return REACH.toward(POUR, smooth((t - .23f) / .23f));
        if (t < .62f) return POUR.toward(DRAIN, smooth((t - .46f) / .16f));
        if (t < .84f) return DRAIN.toward(CATCH, smooth((t - .62f) / .22f));
        return CATCH.toward(REST, smooth((t - .84f) / .16f));
    }
}
